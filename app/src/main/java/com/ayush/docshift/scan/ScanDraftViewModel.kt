package com.ayush.docshift.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import java.io.File

internal class ScanDraftViewModel : ViewModel() {
    var pages by mutableStateOf<List<ScannedPage>>(emptyList())
        private set
    var result by mutableStateOf<File?>(null)

    fun add(page: ScannedPage) = update(pages + page)

    fun update(selection: List<ScannedPage>) {
        pages = selection
        result = null
    }

    fun replace(page: ScannedPage) = update(pages.map { if (it.file == page.file) page else it })

    fun retake(old: File, page: ScannedPage) {
        if (pages.none { it.file == old }) {
            add(page)
            return
        }
        update(pages.map { if (it.file == old) page else it })
        old.delete()
    }

    fun remove(page: ScannedPage) {
        update(pages.filterNot { it.file == page.file })
        page.file.delete()
    }

    fun clear() {
        pages.forEach { it.file.delete() }
        update(emptyList())
    }

    override fun onCleared() = clear()
}
