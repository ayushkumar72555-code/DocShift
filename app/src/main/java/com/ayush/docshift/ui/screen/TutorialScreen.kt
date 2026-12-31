package com.ayush.docshift.ui.screen

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun TutorialScreen(gesturesOnly: Boolean = false, onFinish: () -> Unit) {
    val gestures = listOf(
        TutorialPage("Reorder pages and files", "Hold a row, then drag it into place in Organize PDF, Merge PDFs, or Image to PDF.", GestureDemo.Reorder),
        TutorialPage("Swipe right to remove", "Swipe a page or file right to remove it from the project. Tap Undo to put it back.", GestureDemo.Remove),
        TutorialPage("Arrange Home", "Hold a tile and drag it to a new spot. DocShift remembers your layout.", GestureDemo.Home)
    )
    val pages = if (gesturesOnly) gestures else listOf(
        TutorialPage("Welcome to DocShift", "Work with images and PDFs on your device."),
        TutorialPage("Work with images", "Reduce file size, resize images, or turn them into a PDF."),
        TutorialPage("Work with PDFs", "Merge documents, reorder pages, or extract pages as PDFs or images.")
    ) + gestures
    var page by rememberSaveable(gesturesOnly) { mutableIntStateOf(0) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Crossfade(page, animationSpec = tween(200), label = "Tutorial page") { step ->
                SectionCard {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val lesson = pages[step]
                        Text(lesson.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(lesson.detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        lesson.demo?.let { GesturePreview(it) }
                        Text("${step + 1} / ${pages.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page > 0) OutlinedButton(onClick = { page-- }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium) { Text("Back") }
            Button(onClick = { if (page == pages.lastIndex) onFinish() else page++ }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                Text(if (page != pages.lastIndex) "Next" else if (gesturesOnly) "Done" else "Get started")
            }
        }
    }
}

private data class TutorialPage(val title: String, val detail: String, val demo: GestureDemo? = null)
internal enum class GestureDemo { Reorder, Remove, Home }

@Composable
internal fun GesturePreview(demo: GestureDemo) {
    var replay by remember(demo) { mutableIntStateOf(0) }
    val motion = remember(demo) { Animatable(0f) }
    LaunchedEffect(demo, replay) {
        motion.snapTo(0f)
        delay(360)
        motion.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
    }
    val horizontal = demo != GestureDemo.Reorder
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(if (horizontal) 76.dp else 112.dp)
            .clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center
    ) {
        val distance = if (horizontal) maxWidth / 3 else 42.dp
        if (demo != GestureDemo.Remove) {
            Surface(
                modifier = Modifier.offset(
                    x = if (horizontal) distance / 2 else 0.dp,
                    y = if (horizontal) 0.dp else distance / 2
                ).graphicsLayer {
                    translationX = if (horizontal) -distance.toPx() * motion.value else 0f
                    translationY = if (horizontal) 0f else -distance.toPx() * motion.value
                }.size(width = if (horizontal) 44.dp else 100.dp, height = 36.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {}
        }
        Surface(
            modifier = Modifier.offset(
                x = if (demo == GestureDemo.Home) -distance / 2 else 0.dp,
                y = if (horizontal) 0.dp else -distance / 2
            ).graphicsLayer {
                translationX = if (horizontal) distance.toPx() * motion.value else 0f
                translationY = if (horizontal) 0f else distance.toPx() * motion.value
                alpha = if (demo == GestureDemo.Remove) 1f - motion.value * 0.9f else 1f
            }.size(width = if (demo == GestureDemo.Home) 44.dp else 100.dp, height = 36.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (demo == GestureDemo.Remove) Icons.Default.SwipeRight else Icons.Default.DragHandle, null)
            }
        }
    }
    TextButton(onClick = { replay++ }) { Text("Replay gesture") }
}
