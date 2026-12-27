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
package com.apps.adrcotfas.goodtime.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AvTimer
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.foundation.window.WindowDraggableArea
import com.apps.adrcotfas.goodtime.DesktopApp
import com.apps.adrcotfas.goodtime.bl.TimerState
import com.apps.adrcotfas.goodtime.bl.TimerType
import com.apps.adrcotfas.goodtime.bl.isRunning
import com.apps.adrcotfas.goodtime.ui.ApplicationTheme
import com.apps.adrcotfas.goodtime.main.LocalTimerAnimationsEnabled
import com.apps.adrcotfas.goodtime.ui.timerTextRobotoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.SystemTray
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.prefs.Preferences
import javax.imageio.ImageIO

fun main(args: Array<String>) {
    val local = System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home")
    val profile = System.getProperty("goodtime.dataDir")?.let { Path.of(it) } ?: Path.of(local, "Goodtime")
    Files.createDirectories(profile)
    SingleInstanceActivation(profile).use { activation ->
        FileChannel.open(profile.resolve("desktop.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            val lock = channel.tryLock()
            if (lock == null) {
                if ("--tray" !in args) activation.signal()
                return
            }
            lock.use {
                launchGoodtime(startInTray = "--tray" in args, activation = activation)
            }
        }
    }
}

private fun launchGoodtime(startInTray: Boolean, activation: SingleInstanceActivation) = application {
    val iconImage = remember {
        ImageIO.read(checkNotNull(WindowsTray::class.java.getResource("/ic_launcher-playstore.png")))
    }
    val appIcon = remember(iconImage) { BitmapPainter(iconImage.toComposeImageBitmap()) }
    val preferences = remember { WindowsPreferences(Preferences.userRoot().node("Goodtime/Desktop")) }
    val workArea = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    val state = rememberWindowState(
        placement = if (preferences.windowMaximized) WindowPlacement.Maximized else WindowPlacement.Floating,
        width = preferences.windowWidth.coerceAtMost(workArea.width).dp,
        height = preferences.windowHeight.coerceAtMost(workArea.height).dp,
    )
    var fullscreen by remember { mutableStateOf(preferences.windowFullscreen) }
    var fullscreenApplied by remember { mutableStateOf(false) }
    var showMain by remember { mutableStateOf(!startInTray) }
    var showCompact by remember { mutableStateOf(false) }
    var tray by remember { mutableStateOf<WindowsTray?>(null) }
    var trayMenuAnchor by remember { mutableStateOf<Point?>(null) }
    var openRequests by remember { mutableIntStateOf(0) }
    var darkTheme by remember { mutableStateOf(true) }
    var timer by remember { mutableStateOf<TimerControls?>(null) }
    var autoStarts by remember { mutableStateOf(true) }
    var ringing by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()
    val audio = remember(appScope) { CompletionAudio(appScope) }
    val stopSound = {
        audio.stop()
        ringing = false
    }
    fun rememberWindowedPlacement() {
        preferences.windowMaximized = state.placement == WindowPlacement.Maximized
        if (state.placement == WindowPlacement.Floating) {
            preferences.windowWidth = state.size.width.value.toInt()
            preferences.windowHeight = state.size.height.value.toInt()
        }
    }
    val saveWindow = {
        preferences.windowFullscreen = fullscreen
        if (!fullscreen && !fullscreenApplied) rememberWindowedPlacement()
    }
    val openMain: () -> Unit = {
        trayMenuAnchor = null
        showMain = true
        state.isMinimized = false
        openRequests++
    }
    DisposableEffect(activation) {
        activation.listen(openMain)
        onDispose { }
    }
    val toggleCompact = { showCompact = !showCompact }
    val shortcut = { event: KeyEvent ->
        when {
            event.key == Key.Escape && ringing -> {
                if (event.type == KeyEventType.KeyUp) stopSound()
                true
            }
            event.type != KeyEventType.KeyUp || !event.isCtrlPressed -> false
            event.key == Key.Spacebar && !event.isShiftPressed -> {
                timer?.toggle()
                true
            }
            event.key == Key.M && event.isShiftPressed -> {
                toggleCompact()
                true
            }
            else -> false
        }
    }

    DisposableEffect(Unit) {
        val registered =
            if (SystemTray.isSupported()) {
                runCatching {
                    WindowsTray(
                        image = iconImage,
                        open = openMain,
                        showMenu = { trayMenuAnchor = it },
                    )
                }.onFailure { System.err.println("Goodtime tray unavailable: ${it.message}") }.getOrNull()
            } else {
                null
            }
        tray = registered
        if (registered == null) showMain = true
        onDispose { registered?.close() }
    }

    val controls = timer
    val current = controls?.data?.collectAsState()?.value
    val stopwatchMode = controls?.stopwatchEnabled == true
    val standaloneStopwatch = controls?.standaloneStopwatch
    val stopwatchState = standaloneStopwatch?.timerState?.collectAsState()?.value
    val activeState = stopwatchState ?: current?.runtime?.state
    LaunchedEffect(current?.runtime?.state, autoStarts, standaloneStopwatch) {
        if (ringing && (standaloneStopwatch != null || autoStarts || current?.runtime?.state == TimerState.RUNNING)) {
            stopSound()
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { listOf(state.placement, state.size, fullscreen, fullscreenApplied) }.collectLatest {
            // Entering or leaving native fullscreen generates intermediate resize events.
            delay(300)
            saveWindow()
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(controls, current?.runtime, stopwatchMode, activeState, tray, showCompact) {
        while (controls != null && (tray != null || showCompact) && activeState?.isRunning == true) {
            delay(controls.nextDisplayTickMillis())
            tick++
        }
    }
    LaunchedEffect(tray, current, stopwatchMode, stopwatchState, tick) {
        if (controls != null) tray?.update(controls)
    }

    val closeMain = {
        saveWindow()
        if (tray != null && preferences.closeToTray) {
            showMain = false
        } else {
            exitApplication()
        }
    }
    Window(
        onCloseRequest = closeMain,
        visible = showMain,
        title = "Goodtime",
        icon = appIcon,
        state = state,
        onPreviewKeyEvent = { event ->
            when {
                event.key == Key.F11 -> {
                    if (event.type == KeyEventType.KeyUp) fullscreen = !fullscreen
                    true
                }
                event.key == Key.Escape && (fullscreen || fullscreenApplied) -> {
                    if (event.type == KeyEventType.KeyUp) {
                        fullscreen = false
                        if (ringing) stopSound()
                    }
                    true
                }
                else -> shortcut(event)
            }
        },
    ) {
        remember(window) { window.minimumSize = Dimension(360, 560) }
        var windowActive by remember(window) { mutableStateOf(window.isActive) }
        DisposableEffect(window) {
            val listener = object : WindowAdapter() {
                override fun windowActivated(event: WindowEvent) { windowActive = true }
                override fun windowDeactivated(event: WindowEvent) { windowActive = false }
            }
            window.addWindowListener(listener)
            onDispose { window.removeWindowListener(listener) }
        }
        LaunchedEffect(showMain, state.isMinimized, openRequests) {
            if (showMain && !state.isMinimized) {
                while (!window.isShowing) delay(16)
                window.toFront()
                window.requestFocus()
            }
        }
        val windowsFullscreen = remember(window) { WindowsFullscreen(window) }
        val updateTitleBar = {
            runCatching { applyTitleBarTheme(window, darkTheme) }.onFailure {
                System.err.println("Goodtime title bar: ${it.message}")
            }
        }
        LaunchedEffect(window, darkTheme, showMain, fullscreenApplied, state.placement, state.isMinimized) {
            if (showMain && !fullscreenApplied && !state.isMinimized) {
                while (!window.isShowing) delay(16)
                updateTitleBar()
            }
        }
        DisposableEffect(window, darkTheme, showMain, fullscreenApplied) {
            val listener = object : WindowAdapter() {
                override fun windowActivated(event: WindowEvent) {
                    if (showMain && !windowsFullscreen.active && window.isShowing) updateTitleBar()
                }
            }
            window.addWindowListener(listener)
            onDispose { window.removeWindowListener(listener) }
        }
        LaunchedEffect(windowsFullscreen, fullscreen, showMain) {
            if (showMain && fullscreen != windowsFullscreen.active) {
                while (!window.isShowing) delay(16)
                runCatching {
                    if (fullscreen) rememberWindowedPlacement()
                    windowsFullscreen.setEnabled(fullscreen)
                }.onFailure {
                    fullscreen = windowsFullscreen.active
                    System.err.println("Goodtime fullscreen: ${it.message}")
                }
                fullscreenApplied = windowsFullscreen.active
            }
        }
        CompositionLocalProvider(LocalTimerAnimationsEnabled provides (showMain && !state.isMinimized && windowActive)) {
            DesktopApp(
                fullscreen = fullscreen,
                fullscreenApplied = fullscreenApplied,
                onFullscreenChange = { fullscreen = it },
                onThemeChanged = { darkTheme = it },
                onAutoStartChanged = { autoStarts = it },
                onSessionAcknowledged = stopSound,
                desktopSettings = { WindowsSettings(preferences, trayAvailable = tray != null) },
                desktopNotifications = { automatic ->
                    WindowsNotifications(window, preferences, tray != null, automatic, stopSound) { sound ->
                        stopSound()
                        audio.play(sound, repeat = false)
                    }
                },
                stopwatch = standaloneStopwatch,
                timerWindowControl = {
                    Row {
                        CompactTimerButton(showCompact) { showCompact = it }
                        if (controls != null) {
                            IconButton(
                                onClick = {
                                    stopSound()
                                    controls.switchMode()
                                },
                            ) {
                                Icon(
                                    imageVector = if (stopwatchMode) Icons.Outlined.Timer else Icons.Outlined.AvTimer,
                                    contentDescription = if (stopwatchMode) "Switch to timer" else "Switch to stopwatch",
                                )
                            }
                        }
                    }
                },
                onTimerReady = { manager, clock -> timer = TimerControls(manager, clock, appScope) },
                onCompletion = completion@{ type ->
                    if (timer?.standaloneStopwatch != null) return@completion
                    if (preferences.completionNotifications) tray?.notifyCompletion(type)
                    if (preferences.completionSound) {
                        ringing = preferences.insistentSound && !autoStarts
                        val sound = if (type == TimerType.FOCUS) preferences.focusSound else preferences.breakSound
                        audio.play(sound, repeat = ringing)
                    }
                },
            )
        }
    }

    val anchor = trayMenuAnchor
    if (anchor != null) {
        val status = remember(current, stopwatchMode, stopwatchState, tick) { controls?.status ?: "Loading timer" }
        TrayMenu(
            anchor = anchor,
            darkTheme = darkTheme,
            timer = controls,
            status = status,
            open = openMain,
            compact = toggleCompact,
            stopSound = if (ringing) stopSound else null,
            close = { trayMenuAnchor = null },
            quit = {
                saveWindow()
                exitApplication()
            },
        )
    }

    if (showCompact && controls != null) {
        Window(
            onCloseRequest = { showCompact = false },
            title = "Goodtime timer",
            icon = appIcon,
            undecorated = true,
            alwaysOnTop = true,
            resizable = false,
            state = rememberWindowState(width = 280.dp, height = 188.dp),
            onPreviewKeyEvent = shortcut,
        ) {
            val time = remember(current, stopwatchMode, stopwatchState, tick) { controls.time }
            ApplicationTheme(darkTheme = darkTheme) {
                Surface(Modifier.fillMaxSize()) {
                    Column {
                        WindowDraggableArea {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(22.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { showCompact = false },
                                    modifier = Modifier.size(width = 36.dp, height = 22.dp),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close compact timer", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(controls.session, style = MaterialTheme.typography.labelLarge)
                            Text(time, style = timerTextRobotoStyle().copy(fontSize = 48.sp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = controls::toggle, enabled = controls.canToggle) {
                                    Text(controls.primaryAction)
                                }
                                if (ringing) {
                                    TextButton(onClick = stopSound) { Text("Stop sound") }
                                } else if (stopwatchMode) {
                                    if (controls.usesBreakBudget) {
                                        TextButton(onClick = controls::skip, enabled = controls.canSkip) {
                                            Text(controls.breakAction)
                                        }
                                    }
                                    TextButton(onClick = controls::reset, enabled = controls.canReset) { Text("Reset") }
                                } else {
                                    TextButton(onClick = controls::skip, enabled = controls.canSkip) { Text("Skip") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompactTimerButton(visible: Boolean, onVisibilityChange: (Boolean) -> Unit) {
    IconToggleButton(
        checked = visible,
        onCheckedChange = onVisibilityChange,
    ) {
        Icon(
            imageVector = Icons.Outlined.PictureInPictureAlt,
            contentDescription = if (visible) "Hide compact timer" else "Show compact timer",
            tint = if (visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
