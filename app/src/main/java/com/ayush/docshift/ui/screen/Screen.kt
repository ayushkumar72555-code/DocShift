package com.ayush.docshift.ui.screen

sealed class Screen {
    object Home : Screen()
    object Tutorial : Screen()
    object GestureGuide : Screen()
    object DocSafe : Screen()
    object Compress : Screen()
    object Resize : Screen()
    object PdfCompress : Screen()
    object PdfResize : Screen()
    object ImageToPdf : Screen()
    object PdfToImage : Screen()
    object PdfOrganize : Screen()
    object PdfMerge : Screen()
    object ScanToPdf : Screen()
    object SharedChooser : Screen()
}
