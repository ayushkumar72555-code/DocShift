package com.ayush.docshift

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ayush.docshift.scan.ScanDocument
import com.ayush.docshift.scan.ScanDraftViewModel
import com.ayush.docshift.scan.ScanFilter
import com.ayush.docshift.ui.screen.ScanCamera
import com.ayush.docshift.ui.screen.ScanCameraControls
import com.ayush.docshift.ui.screen.ScanToPdfScreen
import com.ayush.docshift.ui.theme.DocShiftTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class ScanCameraTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun previewBoundsStayFixedWhenCameraAndTorchBecomeReady() {
        val ready = mutableStateOf(false)
        val status = mutableStateOf("Starting camera…")
        compose.setContent {
            DocShiftTheme(darkMode = true) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(1f).testTag("preview"))
                    ScanCameraControls(
                        status = status.value,
                        automatic = true,
                        onAutomaticChange = {},
                        torchOn = ready.value,
                        onTorchChange = {},
                        captureEnabled = ready.value,
                        torchEnabled = ready.value,
                        automaticEnabled = true,
                        onCapture = {}
                    )
                }
            }
        }
        val preview = compose.onNodeWithTag("preview")
        val originalBounds = preview.fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            ready.value = true
            status.value = "Place a light page against a darker background."
        }
        assertEquals(originalBounds, preview.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { status.value = "Page ready." }
        assertEquals(originalBounds, preview.fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun capturesAPhotoFromTheRearCamera() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA))
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.CAMERA)
        val photo = AtomicReference<File?>()
        val owner = compose.activity
        compose.setContent {
            DocShiftTheme(darkMode = true) {
                ScanCamera(owner, onClose = {}, onCaptured = photo::set)
            }
        }

        try {
            val capture = hasText("Capture page") and isEnabled()
            compose.waitUntil(20_000) {
                photo.get() != null || compose.onAllNodes(capture).fetchSemanticsNodes().isNotEmpty()
            }
            if (photo.get() == null) compose.onNode(capture).performClick()
            compose.waitUntil(20_000) { photo.get() != null }
            val bitmap = ScanDocument.decode(requireNotNull(photo.get()), 320)
            try {
                assertTrue(bitmap.width > 0 && bitmap.height > 0)
            } finally {
                bitmap.recycle()
            }
        } finally {
            photo.get()?.delete()
        }
    }

    @Test
    fun opensCameraOnEntryAndAppliesScanEdits() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA))
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.CAMERA)
        val owner = compose.activity
        val draft = ScanDraftViewModel()
        compose.setContent {
            DocShiftTheme(darkMode = true) {
                ScanToPdfScreen(owner, draft, openCameraOnEntry = true, onBack = {}, onUsePdf = { _, _ -> })
            }
        }
        try {
            val capture = hasText("Capture page") and isEnabled()
            compose.waitUntil(25_000) {
                draft.pages.isNotEmpty() || compose.onAllNodes(capture).fetchSemanticsNodes().isNotEmpty()
            }
            if (draft.pages.isEmpty()) compose.onNode(capture).performClick()
            compose.waitUntil(25_000) { draft.pages.isNotEmpty() }
            compose.onNodeWithText("Edit", substring = false).performClick()
            compose.onNodeWithText("Grayscale", substring = false).performClick()
            compose.onNodeWithText("Apply", substring = false).performClick()
            compose.runOnIdle { assertEquals(ScanFilter.Grayscale, draft.pages.single().filter) }
        } finally {
            compose.runOnIdle { draft.clear() }
        }
    }
}
