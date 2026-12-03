package com.ayush.docshift

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.ayush.docshift.ui.screen.CompressScreen
import com.ayush.docshift.ui.screen.DocSafeScreen
import com.ayush.docshift.ui.screen.HomeScreen
import com.ayush.docshift.ui.screen.ImageToPdfScreen
import com.ayush.docshift.ui.screen.PdfCompressScreen
import com.ayush.docshift.ui.screen.PdfToImageScreen
import com.ayush.docshift.ui.screen.ResizeScreen
import com.ayush.docshift.ui.screen.Screen
import com.ayush.docshift.ui.screen.SharedActionChooserScreen
import com.ayush.docshift.ui.screen.TutorialScreen
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ayush.docshift.ui.theme.DocShiftTheme
import com.ayush.docshift.ui.theme.GlassBackdrop

class MainActivity : ComponentActivity() {
    private val viewModel: DocShiftViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        viewModel.initialize(this, intent)

        val appearance = getSharedPreferences("docshift_appearance", MODE_PRIVATE)
        setContent {
            var darkMode by remember { mutableStateOf(appearance.getBoolean("dark_mode", true)) }
            SideEffect {
                val bars = if (darkMode) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }

            DocShiftTheme(darkMode = darkMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val uiState by viewModel.uiState.collectAsState()
                    val screen = uiState.screen

                    BackHandler(
                        enabled = screen != Screen.Home && screen != Screen.Tutorial
                    ) {
                        viewModel.goBack()
                    }

                    GlassBackdrop(darkMode) {
                        AnimatedContent(
                            targetState = screen,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val direction = if (targetState == Screen.Home) -1 else 1
                                val motion = tween<IntOffset>(280, easing = FastOutSlowInEasing)
                                (fadeIn(tween(240)) + slideInHorizontally(motion) { direction * it / 10 })
                                    .togetherWith(fadeOut(tween(170)) + slideOutHorizontally(motion) { -direction * it / 16 })
                            },
                            label = "Screen navigation"
                        ) { target ->
                            when (target) {
                                null -> Unit
                                Screen.SharedChooser -> SharedActionChooserScreen(
                                    imageUris = uiState.sharedUris,
                                    onCompress = { viewModel.selectSharedAction(Screen.Compress) },
                                    onResize = { viewModel.selectSharedAction(Screen.Resize) },
                                    onImageToPdf = { viewModel.selectSharedAction(Screen.ImageToPdf) },
                                    onBack = viewModel::goHome
                                )

                                Screen.Tutorial -> TutorialScreen(
                                    onFinish = { viewModel.finishTutorial(this@MainActivity) }
                                )

                                Screen.Home -> HomeScreen(
                                    darkMode = darkMode,
                                    onDarkModeChange = { enabled ->
                                        darkMode = enabled
                                        appearance.edit { putBoolean("dark_mode", enabled) }
                                    },
                                    onSelect = viewModel::selectFromHome
                                )

                                Screen.DocSafe -> {
                                    if (screen == Screen.DocSafe) {
                                        DocSafeScreen(context = this@MainActivity, onBack = viewModel::goHome)
                                    }
                                }

                                Screen.Compress -> CompressScreen(
                                    contentResolver = contentResolver,
                                    cacheDir = cacheDir,
                                    initialUris = uiState.sharedUris,
                                    onBack = viewModel::goHome
                                )

                                Screen.Resize -> ResizeScreen(
                                    contentResolver = contentResolver,
                                    cacheDir = cacheDir,
                                    initialUris = uiState.sharedUris,
                                    onBack = viewModel::goHome
                                )

                                Screen.PdfCompress -> PdfCompressScreen(
                                    cacheDir = cacheDir,
                                    initialPdf = uiState.sharedUris.firstOrNull(),
                                    onBack = viewModel::goHome
                                )

                                Screen.ImageToPdf -> ImageToPdfScreen(
                                    contentResolver = contentResolver,
                                    cacheDir = cacheDir,
                                    initialUris = uiState.sharedUris,
                                    onBack = viewModel::goHome
                                )

                                Screen.PdfToImage -> PdfToImageScreen(
                                    contentResolver = contentResolver,
                                    cacheDir = cacheDir,
                                    initialPdf = uiState.sharedUris.firstOrNull(),
                                    onBack = viewModel::goHome
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleNewIntent(intent)
    }
}
