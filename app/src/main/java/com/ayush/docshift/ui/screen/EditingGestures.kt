package com.ayush.docshift.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ayush.docshift.ui.theme.DocShiftCornerRadius
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class ReorderSlot(val key: Any, val bounds: Rect)

internal fun LazyListState.reorderSlots(width: Float): List<ReorderSlot> =
    layoutInfo.visibleItemsInfo.map { item ->
        val top = (item.offset - layoutInfo.viewportStartOffset).toFloat()
        ReorderSlot(item.key, Rect(0f, top, width, top + item.size))
    }

internal fun LazyGridState.reorderSlots(): List<ReorderSlot> =
    layoutInfo.visibleItemsInfo.map { item ->
        val left = item.offset.x.toFloat()
        val top = (item.offset.y - layoutInfo.viewportStartOffset).toFloat()
        ReorderSlot(item.key, Rect(left, top, left + item.size.width, top + item.size.height))
    }

internal fun LazyListState.reorderPosition(key: Any): Offset? {
    val layout = layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    return Offset(0f, (item.offset - layout.viewportStartOffset).toFloat())
}

internal fun LazyGridState.reorderPosition(key: Any): Offset? {
    val layout = layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    return Offset(item.offset.x.toFloat(), (item.offset.y - layout.viewportStartOffset).toFloat())
}

internal class ReorderDrag {
    var key by mutableStateOf<Any?>(null)
        private set
    private var finger by mutableStateOf(Offset.Zero)
    private var grabOffset by mutableStateOf(Offset.Zero)
    private var lastTarget: Any? = null
    private var settlingKey by mutableStateOf<Any?>(null)
    private var releasePosition = Offset.Zero
    private val release = Animatable(0f)
    private var settleJob: Job? = null

    fun start(slot: ReorderSlot, finger: Offset) {
        settleJob?.cancel()
        settlingKey = null
        this.finger = finger
        grabOffset = finger - slot.bounds.topLeft
        lastTarget = null
        key = slot.key
    }

    fun dragBy(delta: Offset) {
        finger += delta
    }

    fun end() {
        key = null
        lastTarget = null
    }

    fun settle(scope: CoroutineScope, position: Offset?) {
        val item = key ?: return
        if (position != null) {
            releasePosition = finger - grabOffset
            settlingKey = item
            settleJob?.cancel()
            settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                release.snapTo(1f)
                release.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 500f))
                settlingKey = null
            }
        }
        end()
    }

    fun isLifted(item: Any): Boolean = key == item || settlingKey == item

    fun lift(item: Any): Float = if (key == item) 1f else release.value

    fun offset(position: Offset?): Offset = when {
        position == null -> Offset.Zero
        key == null -> (releasePosition - position) * release.value
        else -> finger - grabOffset - position
    }

    fun target(slots: List<ReorderSlot>, isItem: (Any) -> Boolean): Any? {
        val target = slots.firstOrNull { isItem(it.key) && finger in it.bounds }?.key
        if (target == key) {
            lastTarget = null
            return null
        }
        if (target == null || target == lastTarget) return null
        lastTarget = target
        return target
    }

    fun scrollDelta(height: Float, edge: Float, speed: Float): Float = when {
        finger.y < edge -> -speed * ((edge - finger.y) / edge).coerceIn(0f, 1f)
        finger.y > height - edge -> speed * ((finger.y - height + edge) / edge).coerceIn(0f, 1f)
        else -> 0f
    }
}

@Composable
internal fun Modifier.reorderOnHold(
    drag: ReorderDrag,
    enabled: Boolean,
    slots: (Float) -> List<ReorderSlot>,
    position: (Any) -> Offset?,
    isItem: (Any) -> Boolean,
    scrollState: ScrollableState,
    onMove: (Any, Any) -> Unit,
    onEnd: () -> Unit = {}
): Modifier {
    val currentSlots by rememberUpdatedState(slots)
    val currentIsItem by rememberUpdatedState(isItem)
    val currentPosition by rememberUpdatedState(position)
    val currentMove by rememberUpdatedState(onMove)
    val currentEnd by rememberUpdatedState(onEnd)
    val scope = rememberCoroutineScope()
    return if (!enabled) this else pointerInput(drag, scrollState, scope) {
        var frameJob: Job? = null
        var pointerMoved = false
        fun stop() {
            frameJob?.cancel()
            frameJob = null
            val item = drag.key ?: return
            if (pointerMoved) moveTarget(drag, currentSlots(size.width.toFloat()), currentIsItem, currentMove)
            drag.settle(scope, currentPosition(item))
            currentEnd()
        }
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    val slot = currentSlots(size.width.toFloat())
                        .firstOrNull { currentIsItem(it.key) && point in it.bounds }
                        ?: return@detectDragGesturesAfterLongPress
                    drag.start(slot, point)
                    pointerMoved = false
                    val edge = 56.dp.toPx().coerceAtMost(size.height / 3f)
                    val speed = 900.dp.toPx()
                    frameJob = scope.launch {
                        scrollState.scroll(MutatePriority.UserInput) {
                            var previousFrame = 0L
                            while (drag.key != null) {
                                val frame = withFrameNanos { it }
                                val elapsed = if (previousFrame == 0L) 1f / 60f else ((frame - previousFrame) / 1e9f).coerceIn(0f, 0.033f)
                                previousFrame = frame
                                val delta = if (edge > 0f) drag.scrollDelta(size.height.toFloat(), edge, speed * elapsed) else 0f
                                val scrolled = delta != 0f && scrollBy(delta) != 0f
                                if (pointerMoved || scrolled) {
                                    pointerMoved = false
                                    moveTarget(drag, currentSlots(size.width.toFloat()), currentIsItem, currentMove)
                                }
                            }
                        }
                    }
                },
                onDrag = { change, delta ->
                    if (drag.key != null) {
                        change.consume()
                        drag.dragBy(delta)
                        pointerMoved = true
                    }
                },
                onDragEnd = ::stop,
                onDragCancel = ::stop
            )
        } finally {
            stop()
        }
    }
}

private fun moveTarget(drag: ReorderDrag, slots: List<ReorderSlot>, isItem: (Any) -> Boolean, onMove: (Any, Any) -> Unit) {
    val source = drag.key ?: return
    drag.target(slots, isItem)?.let { onMove(source, it) }
}

private val dragShape = RoundedCornerShape(DocShiftCornerRadius)

internal fun Modifier.draggedItem(drag: ReorderDrag, item: Any, position: () -> Offset?, horizontal: Boolean = false): Modifier =
    zIndex(1f).graphicsLayer {
        val offset = drag.offset(position())
        val lift = drag.lift(item)
        translationX = if (horizontal) offset.x else 0f
        translationY = offset.y
        scaleX = 1f + 0.02f * lift
        scaleY = scaleX
        shape = dragShape
        shadowElevation = 4.dp.toPx() * lift
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeRightToRemove(enabled: Boolean, onRemove: () -> Unit, content: @Composable () -> Unit) {
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dismiss = if (ltr) SwipeToDismissBoxValue.StartToEnd else SwipeToDismissBoxValue.EndToStart
    val density = LocalDensity.current
    val state = remember(density) {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, density, positionalThreshold = { it * 0.45f })
    }
    val remove by rememberUpdatedState(onRemove)
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == dismiss) {
            if (enabled) remove() else state.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = state,
        gesturesEnabled = enabled,
        enableDismissFromStartToEnd = ltr,
        enableDismissFromEndToStart = !ltr,
        modifier = Modifier.clip(MaterialTheme.shapes.large),
        backgroundContent = {
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 20.dp),
                    contentAlignment = if (ltr) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    ) { content() }
}

internal class RemovalUndo(private val scope: CoroutineScope) {
    val host = SnackbarHostState()
    private var pending: Job? = null

    fun discard() {
        pending?.cancel()
        pending = null
    }

    fun offer(message: String, restore: () -> Unit) {
        discard()
        pending = scope.launch {
            if (host.showSnackbar(message, actionLabel = "Undo", withDismissAction = true) == SnackbarResult.ActionPerformed) {
                restore()
            }
        }
    }
}

@Composable
internal fun rememberRemovalUndo(): RemovalUndo {
    val scope = rememberCoroutineScope()
    return remember(scope) { RemovalUndo(scope) }
}
