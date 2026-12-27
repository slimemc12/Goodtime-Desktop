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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.apps.adrcotfas.goodtime.ui.ApplicationTheme
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.Toolkit
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

private const val MENU_WIDTH = 276
private const val MENU_HEIGHT = 376

@Composable
internal fun TrayMenu(
    anchor: Point,
    darkTheme: Boolean,
    timer: TimerControls?,
    status: String,
    open: () -> Unit,
    compact: () -> Unit,
    stopSound: (() -> Unit)?,
    close: () -> Unit,
    quit: () -> Unit,
) {
    val position = trayMenuPosition(anchor)
    Window(
        onCloseRequest = close,
        title = "Goodtime tray menu",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
        state = rememberWindowState(position = position, width = MENU_WIDTH.dp, height = MENU_HEIGHT.dp),
        onPreviewKeyEvent = {
            if (it.key == Key.Escape) {
                close()
                true
            } else {
                false
            }
        },
    ) {
        DisposableEffect(window) {
            val listener = object : WindowAdapter() {
                override fun windowLostFocus(event: WindowEvent) = close()
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        LaunchedEffect(window) {
            window.toFront()
            window.requestFocus()
        }
        ApplicationTheme(darkTheme = darkTheme) {
            OutlinedCard(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("Goodtime", style = MaterialTheme.typography.titleMedium)
                        Text(status, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                    HorizontalDivider()
                    TrayAction("Open Goodtime") { close(); open() }
                    TrayAction("Toggle compact timer") { close(); compact() }
                    val primary = if (stopSound != null) "Stop sound" else timer?.primaryAction ?: "Start focus"
                    TrayAction(primary, stopSound != null || timer?.canToggle == true, primary = true) {
                        close()
                        if (stopSound != null) stopSound() else timer?.toggle()
                    }
                    if (timer?.usesBreakBudget == true) {
                        TrayAction(timer.breakAction, timer.canSkip) { close(); timer.skip() }
                    } else if (timer?.stopwatchEnabled != true) {
                        TrayAction("Skip session", timer?.canSkip == true) { close(); timer?.skip() }
                        TrayAction("Add one minute", timer?.canAddMinute == true) { close(); timer?.addMinute() }
                    }
                    TrayAction(if (timer?.stopwatchEnabled == true) "Reset stopwatch" else "Reset timer", timer?.canReset == true) {
                        close()
                        timer?.reset()
                    }
                    HorizontalDivider()
                    TrayAction("Quit Goodtime") { close(); quit() }
                }
            }
        }
    }
}

@Composable
private fun TrayAction(label: String, enabled: Boolean = true, primary: Boolean = false, action: () -> Unit) {
    TextButton(
        onClick = action,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(40.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            containerColor = if (primary && enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

private fun trayMenuPosition(anchor: Point): WindowPosition {
    val graphics = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val config = graphics.screenDevices.map { it.defaultConfiguration }.firstOrNull { it.bounds.contains(anchor) }
        ?: graphics.defaultScreenDevice.defaultConfiguration
    val bounds = config.bounds
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(config)
    val left = bounds.x + insets.left
    val top = bounds.y + insets.top
    val right = bounds.x + bounds.width - insets.right
    val bottom = bounds.y + bounds.height - insets.bottom
    val x = (anchor.x - MENU_WIDTH).coerceIn(left, (right - MENU_WIDTH).coerceAtLeast(left))
    val y = (anchor.y - MENU_HEIGHT - 8).coerceIn(top, (bottom - MENU_HEIGHT).coerceAtLeast(top))
    return WindowPosition(x.dp, y.dp)
}
