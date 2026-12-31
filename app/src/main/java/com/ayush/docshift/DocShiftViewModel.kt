package com.ayush.docshift

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.ayush.docshift.ui.screen.SharedFileKind
import com.ayush.docshift.ui.screen.sharedActions
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayush.docshift.storage.FirstLaunchStore
import com.ayush.docshift.ui.screen.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DocShiftUiState(
    val screen: Screen? = null,
    val sharedUris: List<Uri> = emptyList(),
    val sharedKind: SharedFileKind? = null,
    val initialized: Boolean = false,
    val returnToScanner: Boolean = false,
    val showScanReview: Boolean = false
)

class DocShiftViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(DocShiftUiState())
    val uiState: StateFlow<DocShiftUiState> = _uiState.asStateFlow()

    fun initialize(context: Context, intent: Intent?) {
        if (_uiState.value.initialized) return

        val shared = extractSharedContent(intent)

        viewModelScope.launch {
            val firstLaunch = FirstLaunchStore.isFirstLaunch(context)
            _uiState.value = DocShiftUiState(
                screen = when {
                    firstLaunch -> Screen.Tutorial
                    shared != null -> Screen.SharedChooser
                    else -> Screen.Home
                },
                sharedUris = shared?.uris.orEmpty(),
                sharedKind = shared?.kind,
                initialized = true
            )
        }
    }

    fun handleNewIntent(intent: Intent?) {
        val shared = extractSharedContent(intent) ?: return
        _uiState.value = _uiState.value.copy(
            screen = Screen.SharedChooser,
            sharedUris = shared.uris,
            sharedKind = shared.kind,
            returnToScanner = false,
            showScanReview = false
        )
    }

    fun finishTutorial(context: Context) {
        viewModelScope.launch {
            FirstLaunchStore.setLaunched(context)
            val state = _uiState.value
            val nextScreen = if (state.sharedUris.isNotEmpty()) {
                Screen.SharedChooser
            } else {
                Screen.Home
            }
            _uiState.value = state.copy(screen = nextScreen)
        }
    }

    fun selectFromHome(screen: Screen) {
        _uiState.value = _uiState.value.copy(
            screen = screen,
            sharedUris = emptyList(),
            sharedKind = null,
            returnToScanner = false,
            showScanReview = false
        )
    }

    fun useScannedPdf(screen: Screen, uri: Uri) {
        _uiState.value = _uiState.value.copy(
            screen = screen,
            sharedUris = listOf(uri),
            sharedKind = null,
            returnToScanner = true
        )
    }

    fun selectSharedAction(screen: Screen, selectedUri: Uri? = null) {
        val state = _uiState.value
        val kind = state.sharedKind ?: return
        if (sharedActions(kind).none { it.screen == screen }) return
        val inputs = if (selectedUri != null && selectedUri in state.sharedUris) {
            listOf(selectedUri)
        } else state.sharedUris
        _uiState.value = state.copy(screen = screen, sharedUris = inputs)
    }

    fun goHome() {
        _uiState.value = _uiState.value.copy(
            screen = Screen.Home,
            sharedUris = emptyList(),
            sharedKind = null,
            returnToScanner = false
        )
    }

    fun goBack() {
        if (_uiState.value.returnToScanner) {
            _uiState.value = _uiState.value.copy(
                screen = Screen.ScanToPdf,
                sharedUris = emptyList(),
                sharedKind = null,
                returnToScanner = false,
                showScanReview = true
            )
            return
        }
        if (_uiState.value.screen != Screen.Home && _uiState.value.screen != Screen.Tutorial) {
            goHome()
        }
    }

}
