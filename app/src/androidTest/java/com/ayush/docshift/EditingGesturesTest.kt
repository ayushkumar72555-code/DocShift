package com.ayush.docshift

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.ayush.docshift.ui.screen.ReorderDrag
import com.ayush.docshift.ui.screen.ReorderSlot
import com.ayush.docshift.ui.screen.SwipeRightToRemove
import com.ayush.docshift.ui.theme.DocShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class EditingGesturesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dragCanReverseAfterRowsSwap() {
        val drag = ReorderDrag()
        val first = ReorderSlot("first", Rect(0f, 0f, 100f, 60f))
        val second = ReorderSlot("second", Rect(0f, 60f, 100f, 120f))
        drag.start(first, Offset(50f, 30f))
        drag.dragBy(Offset(0f, 60f))
        assertEquals("second", drag.target(listOf(first, second)) { true })
        assertNull(drag.target(listOf(first, second)) { true })
        val swapped = listOf(first.copy(bounds = second.bounds), second.copy(bounds = first.bounds))
        assertNull(drag.target(swapped) { true })
        drag.dragBy(Offset(0f, -60f))
        assertEquals("second", drag.target(swapped) { true })
        drag.end()
        assertNull(drag.key)
    }

    @Test
    fun swipeRightRemovesOnlyTheEditingRow() {
        val source = listOf("Sample page")
        compose.setContent {
            var project by remember { mutableStateOf(source) }
            DocShiftTheme(darkMode = false) {
                project.forEach { page ->
                    SwipeRightToRemove(enabled = true, onRemove = { project = project - page }) {
                        Box(Modifier.fillMaxWidth().height(72.dp).testTag("gesture-row")) { Text(page) }
                    }
                }
            }
        }
        compose.onNodeWithTag("gesture-row").performTouchInput { swipeRight() }
        compose.onNodeWithText("Sample page").assertDoesNotExist()
        assertEquals(listOf("Sample page"), source)
    }
}
