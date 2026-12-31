package com.ayush.docshift

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ayush.docshift.ui.screen.Screen
import com.ayush.docshift.ui.screen.SharedFileKind
import com.ayush.docshift.ui.screen.sharedActions
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedContentTest {
    private val first = Uri.parse("content://test/first")
    private val second = Uri.parse("content://test/second")

    @Test fun imageShareOffersExactlyTheFourImageActions() {
        val intent = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, first)
        val viewModel = DocShiftViewModel()
        viewModel.handleNewIntent(intent)
        val state = viewModel.uiState.value
        assertEquals(Screen.SharedChooser, state.screen)
        assertEquals(SharedFileKind.Image, state.sharedKind)
        assertEquals(listOf(first), state.sharedUris)
        assertEquals(listOf(Screen.DocSafe, Screen.Compress, Screen.Resize, Screen.ImageToPdf),
            sharedActions(SharedFileKind.Image).map { it.screen })
        viewModel.selectSharedAction(Screen.DocSafe)
        assertEquals(Screen.DocSafe, viewModel.uiState.value.screen)
        assertEquals(listOf(first), viewModel.uiState.value.sharedUris)
    }

    @Test fun multiplePdfShareOffersAllPdfActionsAndRetainsBothFilesForMerge() {
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).setType("application/pdf")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(first, second))
        val viewModel = DocShiftViewModel()
        viewModel.handleNewIntent(intent)
        assertEquals(Screen.SharedChooser, viewModel.uiState.value.screen)
        assertEquals(SharedFileKind.Pdf, viewModel.uiState.value.sharedKind)
        assertEquals(listOf(Screen.DocSafe, Screen.PdfCompress, Screen.PdfResize, Screen.PdfToImage,
            Screen.PdfOrganize, Screen.PdfMerge), sharedActions(SharedFileKind.Pdf).map { it.screen })
        viewModel.selectSharedAction(Screen.PdfMerge)
        assertEquals(Screen.PdfMerge, viewModel.uiState.value.screen)
        assertEquals(listOf(first, second), viewModel.uiState.value.sharedUris)
        viewModel.handleNewIntent(intent)
        viewModel.selectSharedAction(Screen.PdfResize, second)
        assertEquals(listOf(second), viewModel.uiState.value.sharedUris)
    }

    @Test fun acceptsClipDataAndRejectsUnrelatedTypes() {
        val intent = Intent(Intent.ACTION_SEND).setType("application/pdf").apply {
            clipData = ClipData.newRawUri("PDF", first)
        }
        assertEquals(SharedContent(SharedFileKind.Pdf, listOf(first)), extractSharedContent(intent))
        intent.type = "text/plain"
        assertNull(extractSharedContent(intent))
    }
}
