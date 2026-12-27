/**
 *     Goodtime Productivity
 *     Copyright (C) Adrian Cotfas
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.apps.adrcotfas.goodtime

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.apps.adrcotfas.goodtime.bl.TimerForegroundMonitor
import com.apps.adrcotfas.goodtime.bl.Stopwatch
import com.apps.adrcotfas.goodtime.data.settings.isDarkTheme
import com.apps.adrcotfas.goodtime.main.IMMERSIVE_FADE_OUT_MILLIS
import com.apps.adrcotfas.goodtime.main.MainDest
import com.apps.adrcotfas.goodtime.main.MainViewModel
import com.apps.adrcotfas.goodtime.main.OnboardingDest
import com.apps.adrcotfas.goodtime.main.route
import com.apps.adrcotfas.goodtime.ui.ApplicationTheme
import com.apps.adrcotfas.goodtime.ui.immersiveMousePointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Main composable for the Goodtime app.
 * Contains all navigation, theming, and core UI logic.
 */
@Composable
fun GoodtimeApp(
    mainViewModel: MainViewModel,
    backgroundTimerScope: CoroutineScope,
    desktopFullscreen: Boolean,
    desktopFullscreenApplied: Boolean = desktopFullscreen,
    onDesktopFullscreenChange: ((Boolean) -> Unit)? = null,
    desktopSettings: (@Composable () -> Unit)? = null,
    desktopNotifications: (@Composable (Boolean) -> Unit)? = null,
    timerWindowControl: (@Composable () -> Unit)? = null,
    stopwatch: Stopwatch? = null,
    onSessionAcknowledged: () -> Unit = {},
    onThemeChanged: (Boolean) -> Unit = {},
) {
    val coroutineScope = rememberCoroutineScope()
    val timerForegroundMonitor: TimerForegroundMonitor = koinInject()

    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

    val isDarkTheme = uiState.darkThemePreference.isDarkTheme(isSystemInDarkTheme())
    val isFinished = uiState.isFinished
    var isMainScreen by rememberSaveable { mutableStateOf(true) }

    // The saved setting controls the timer layout. Desktop window placement is independent.
    val fullscreenMode = isMainScreen && uiState.fullscreenMode
    var fullScreenJob by remember { mutableStateOf<Job?>(null) }

    val hideBottomBar = remember(fullscreenMode) { mutableStateOf(fullscreenMode) }
    var pointerHidden by remember { mutableStateOf(false) }
    var wasFullscreen by remember { mutableStateOf(desktopFullscreenApplied) }

    LaunchedEffect(fullscreenMode) {
        fullScreenJob?.cancel()
    }

    DisposableEffect(timerForegroundMonitor, backgroundTimerScope) {
        timerForegroundMonitor.onBringToForeground(backgroundTimerScope)
        onDispose { timerForegroundMonitor.onSendToBackground() }
    }

    val revealControls = {
        if (fullscreenMode) {
            fullScreenJob?.cancel()
            fullScreenJob =
                coroutineScope.launch {
                    hideBottomBar.value = false
                    delay(3000.milliseconds)
                    hideBottomBar.value = true
                }
        }
    }

    LaunchedEffect(desktopFullscreenApplied) {
        if (wasFullscreen && !desktopFullscreenApplied) revealControls()
        wasFullscreen = desktopFullscreenApplied
    }

    LaunchedEffect(fullscreenMode, hideBottomBar.value) {
        pointerHidden = false
        if (fullscreenMode && hideBottomBar.value) {
            delay(IMMERSIVE_FADE_OUT_MILLIS.milliseconds)
            pointerHidden = true
        }
    }

    val immersivePointerInput =
        if (fullscreenMode) {
            Modifier.pointerInput(hideBottomBar) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if ((event.type == PointerEventType.Move || event.type == PointerEventType.Enter) &&
                            event.changes.any { it.type == PointerType.Mouse }
                        ) {
                            revealControls()
                        }
                    }
                }
            }
        } else {
            Modifier
        }

    // Calculate start destination
    val startDestination =
        remember(uiState.showOnboarding) {
            if (uiState.showOnboarding) {
                OnboardingDest
            } else {
                MainDest
            }
        }

    ApplicationTheme(darkTheme = isDarkTheme, dynamicColor = uiState.isDynamicColor) {
        LaunchedEffect(isDarkTheme) { onThemeChanged(isDarkTheme) }
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }

        DisposableEffect(navController) {
            val listener =
                NavController.OnDestinationChangedListener { _, destination, _ ->
                    isMainScreen = destination.route == MainDest.route
                }
            navController.addOnDestinationChangedListener(listener)
            onDispose { navController.removeOnDestinationChangedListener(listener) }
        }

        // Handle finished session navigation
        LaunchedEffect(isFinished) {
            if (isFinished) {
                navController.currentDestination?.route?.let {
                    val shouldNavigate = it != MainDest.route
                    if (shouldNavigate) {
                        navController.navigate(MainDest) {
                            popUpTo(MainDest) {
                                inclusive = true
                            }
                        }
                    }
                }
            }
        }

        ObserveSnackbarEvents(snackbarHostState, coroutineScope)

        Scaffold(
            modifier = if (fullscreenMode) {
                immersivePointerInput.immersiveMousePointer(pointerHidden && hideBottomBar.value)
            } else {
                immersivePointerInput
            },
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                )
            },
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
            ) {
                goodtimeNavGraph(
                    desktopFullscreen = desktopFullscreen,
                    onDesktopFullscreenChange = onDesktopFullscreenChange,
                    desktopSettings = desktopSettings,
                    desktopNotifications = desktopNotifications,
                    timerWindowControl = timerWindowControl,
                    stopwatch = stopwatch,
                    onSessionAcknowledged = onSessionAcknowledged,
                    navController = navController,
                    mainViewModel = mainViewModel,
                    hideBottomBar = { hideBottomBar.value },
                )
            }
        }
    }
}
