package com.ayush.docshift.ui.screen

import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.TorchState
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.ayush.docshift.scan.PageDetector
import com.ayush.docshift.scan.StablePageGate
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun ScanCamera(
    owner: LifecycleOwner,
    onClose: () -> Unit,
    onCaptured: (File) -> Unit
) {
    val context = LocalContext.current
    val main = remember(context) { ContextCompat.getMainExecutor(context) }
    val scope = rememberCoroutineScope()
    val controller = remember(context) { LifecycleCameraController(context) }
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var active by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var automatic by remember { mutableStateOf(true) }
    var capturing by remember { mutableStateOf(false) }
    var outline by remember { mutableStateOf<List<Offset>?>(null) }
    val pageInFrame by remember { derivedStateOf { outline != null } }
    var steady by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var torchChanging by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val captured by rememberUpdatedState(onCaptured)
    val analyzer = remember(main) {
        PageOutlineAnalyzer { points, stable ->
            main.execute {
                if (!active || capturing) return@execute
                val visible = points?.takeIf { polygon ->
                    polygon.all { it.x in 2f..(view.width - 2f) && it.y in 2f..(view.height - 2f) }
                }
                outline = visible
                steady = stable && visible != null && !torchChanging
            }
        }
    }

    DisposableEffect(owner, controller, view) {
        active = true
        val worker = Executors.newSingleThreadExecutor()
        val observer = Observer<PreviewView.StreamState> { ready = it == PreviewView.StreamState.STREAMING }
        val torchObserver = Observer<Int> { torchOn = it == TorchState.ON }
        view.previewStreamState.observe(owner, observer)
        controller.torchState.observe(owner, torchObserver)
        try {
            controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            controller.setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
            controller.imageCaptureMode = ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            controller.setImageAnalysisAnalyzer(worker, analyzer)
            view.controller = controller
            controller.bindToLifecycle(owner)
            val initialization = controller.initializationFuture
            initialization.addListener({
                if (active) {
                    val available = runCatching {
                        initialization.get()
                        controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    }.getOrDefault(false)
                    if (!available) error = "The rear camera is unavailable."
                }
            }, main)
        } catch (_: Exception) {
            error = "Could not open the rear camera. Check camera permission and availability."
        }

        onDispose {
            active = false
            view.previewStreamState.removeObserver(observer)
            controller.torchState.removeObserver(torchObserver)
            controller.clearImageAnalysisAnalyzer()
            view.controller = null
            controller.unbind()
            worker.shutdown()
        }
    }

    fun changeTorch(on: Boolean) {
        if (!active || !ready || capturing || torchChanging) return
        val control = controller.cameraControl ?: return
        torchChanging = true
        steady = false
        val request = control.enableTorch(on)
        request.addListener({
            if (active) {
                runCatching { request.get() }.onFailure { error = "The camera couldn’t change the flashlight." }
                scope.launch {
                    // Wait for the new exposure before the auto-capture stability check starts again.
                    delay(400)
                    analyzer.resetStability()
                    steady = false
                    torchChanging = false
                }
            }
        }, main)
    }

    fun capture() {
        if (!active || !ready || capturing || torchChanging) return
        capturing = true
        error = null
        val file = File(context.cacheDir, "scan_page_${UUID.randomUUID()}.jpg")
        try {
            controller.takePicture(
                ImageCapture.OutputFileOptions.Builder(file).build(),
                main,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        if (active) captured(file) else file.delete()
                    }

                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        if (!active) return
                        automatic = false
                        capturing = false
                        error = "Capture failed. Try taking the photo again."
                    }
                }
            )
        } catch (_: RuntimeException) {
            file.delete()
            automatic = false
            capturing = false
            error = "The camera isn’t ready. Try again."
        }
    }

    LaunchedEffect(ready, automatic, steady, torchChanging) {
        if (ready && automatic && steady && !torchChanging) capture()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        DocShiftHeader("Scan page", onBack = onClose)
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                outline?.let { points ->
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                        close()
                    }
                    drawPath(path, Color(0xFF65BCFF).copy(alpha = 0.15f))
                    drawPath(path, if (steady) Color(0xFF9CEBFF) else Color(0xFF65BCFF), style = Stroke(2.dp.toPx()))
                }
            }
            if (!ready && error == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
        val status = when {
            error != null -> error!!
            !ready -> "Starting camera…"
            capturing -> "Taking photo…"
            torchChanging -> "Adjusting flashlight…"
            !pageInFrame -> "Place a light page against a darker background."
            steady -> "Page ready."
            else -> "Hold steady."
        }
        ScanCameraControls(
            status = status,
            automatic = automatic,
            onAutomaticChange = { automatic = it },
            torchOn = torchOn,
            onTorchChange = ::changeTorch,
            captureEnabled = ready && !capturing && !torchChanging,
            torchEnabled = ready && !capturing && !torchChanging && controller.cameraInfo?.hasFlashUnit() == true,
            automaticEnabled = !capturing,
            onCapture = ::capture
        )
    }
}

@Composable
internal fun ScanCameraControls(
    status: String,
    automatic: Boolean,
    onAutomaticChange: (Boolean) -> Unit,
    torchOn: Boolean,
    onTorchChange: (Boolean) -> Unit,
    captureEnabled: Boolean,
    torchEnabled: Boolean,
    automaticEnabled: Boolean,
    onCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Changing the control height changes PreviewView's viewport and rebinds the camera.
    // Keep the same rows and line count while the stream, torch, and detector change state.
    Column(
        modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            status,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-capture", Modifier.weight(1f))
            Switch(checked = automatic, onCheckedChange = onAutomaticChange, enabled = automaticEnabled)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Flashlight", Modifier.weight(1f))
            Switch(
                checked = torchOn,
                onCheckedChange = onTorchChange,
                enabled = torchEnabled,
                modifier = Modifier.semantics { contentDescription = "Flashlight" }
            )
        }
        PrimaryAction("Capture page", captureEnabled, onClick = onCapture)
    }
}

private class PageOutlineAnalyzer(
    private val onDetection: (List<Offset>?, Boolean) -> Unit
) : ImageAnalysis.Analyzer {
    @Volatile private var sensorToView: Matrix? = null
    @Volatile private var resetRequested = false
    private val gate = StablePageGate()
    private var lastFrame = 0L

    fun resetStability() {
        resetRequested = true
    }

    override fun getTargetCoordinateSystem(): Int = ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED

    override fun updateTransform(matrix: Matrix?) {
        sensorToView = matrix?.let(::Matrix)
    }

    override fun analyze(image: ImageProxy) {
        image.use { frame ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrame < 100) return
            lastFrame = now
            if (resetRequested) {
                resetRequested = false
                gate.update(null, now)
            }
            val crop = frame.cropRect
            if (crop.width() <= 0 || crop.height() <= 0) return
            val scale = 144f / maxOf(crop.width(), crop.height())
            val w = (crop.width() * scale).roundToInt().coerceAtLeast(1)
            val h = (crop.height() * scale).roundToInt().coerceAtLeast(1)
            val plane = frame.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val start = buffer.position()
            val luma = IntArray(w * h)
            for (y in 0 until h) {
                val row = start + (crop.top + y * crop.height() / h) * plane.rowStride
                for (x in 0 until w) {
                    val index = row + (crop.left + x * crop.width() / w) * plane.pixelStride
                    if (index !in start until buffer.limit()) return
                    luma[y * w + x] = buffer.get(index).toInt() and 255
                }
            }

            val page = PageDetector.detect(luma, w, h)
            val transform = sensorToView
            val bufferToSensor = Matrix()
            if (page == null || transform == null || !frame.imageInfo.sensorToBufferTransformMatrix.invert(bufferToSensor)) {
                gate.update(null, now)
                onDetection(null, false)
                return
            }
            val coordinates = page.corners.flatMap {
                listOf(crop.left + it.x * crop.width(), crop.top + it.y * crop.height())
            }.toFloatArray()
            bufferToSensor.mapPoints(coordinates)
            transform.mapPoints(coordinates)
            onDetection(List(4) { i -> Offset(coordinates[i * 2], coordinates[i * 2 + 1]) }, gate.update(page, now))
        }
    }
}
