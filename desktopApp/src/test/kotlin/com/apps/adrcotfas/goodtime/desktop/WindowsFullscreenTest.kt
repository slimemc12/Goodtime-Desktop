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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinUser
import java.awt.Rectangle
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowsFullscreenTest {
    @Test
    fun fullscreenRestoresMaximizedWorkAreaAndNormalBounds() {
        SwingUtilities.invokeAndWait {
            val frame = ComposeWindow().apply {
                setContent { Box(Modifier.fillMaxSize()) }
                setBounds(80, 100, 480, 580)
                isVisible = true
            }
            try {
                val user32 = User32.INSTANCE
                val handle = HWND(Native.getComponentPointer(frame))
                fun windowInfo() = WinUser.WINDOWINFO().apply { assertTrue(user32.GetWindowInfo(handle, this)) }
                val floating = windowInfo().rcWindow.toRectangle()
                user32.ShowWindow(handle, WinUser.SW_MAXIMIZE)
                val maximized = windowInfo()
                assertTrue(maximized.dwStyle and WinUser.WS_MAXIMIZE != 0)
                frame.validate()
                val clientRootSize = frame.rootPane.size
                val clientRootLocation = frame.rootPane.locationOnScreen

                val fullscreen = WindowsFullscreen(frame)
                fullscreen.setEnabled(true)
                fullscreen.setEnabled(false)
                val restored = windowInfo()
                assertEquals(maximized.rcWindow.toRectangle(), restored.rcWindow.toRectangle())
                assertEquals(maximized.rcClient.toRectangle(), restored.rcClient.toRectangle())
                assertTrue(restored.dwStyle and WinUser.WS_MAXIMIZE != 0)
                frame.validate()
                assertEquals(clientRootLocation, frame.rootPane.locationOnScreen)
                assertEquals(clientRootSize, frame.rootPane.size)

                user32.ShowWindow(handle, WinUser.SW_RESTORE)
                assertEquals(floating, windowInfo().rcWindow.toRectangle())
            } finally {
                frame.dispose()
            }
        }
    }

    @Test
    fun fullscreenUsesTheMonitorClientAreaAndRestoresTheWindow() {
        SwingUtilities.invokeAndWait {
            val config = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
            val frame = JFrame(config)
            val display = config.bounds
            frame.bounds = Rectangle(display.x + 80, display.y + 80, 440, 600)
            frame.isVisible = true
            try {
                val user32 = User32.INSTANCE
                val handle = HWND(Native.getComponentPointer(frame))
                fun windowBounds() = RECT().apply { assertTrue(user32.GetWindowRect(handle, this)) }.toRectangle()
                val originalBounds = windowBounds()
                val originalStyle = user32.GetWindowLong(handle, WinUser.GWL_STYLE)
                applyTitleBarTheme(frame, darkTheme = true)
                applyTitleBarTheme(frame, darkTheme = false)
                assertEquals(originalStyle, user32.GetWindowLong(handle, WinUser.GWL_STYLE))
                assertEquals(originalBounds, windowBounds())
                val monitor = user32.MonitorFromWindow(handle, WinUser.MONITOR_DEFAULTTONEAREST)
                val info = WinUser.MONITORINFO()
                assertTrue(user32.GetMonitorInfo(monitor, info).booleanValue())
                val monitorBounds = info.rcMonitor.toRectangle()

                val fullscreen = WindowsFullscreen(frame)
                fullscreen.setEnabled(true)
                assertEquals(monitorBounds, windowBounds())
                val client = RECT().apply { assertTrue(user32.GetClientRect(handle, this)) }.toRectangle()
                assertEquals(monitorBounds.size, client.size)

                fullscreen.setEnabled(false)
                assertEquals(originalStyle, user32.GetWindowLong(handle, WinUser.GWL_STYLE))
                assertEquals(originalBounds, windowBounds())
            } finally {
                frame.dispose()
            }
        }
    }
}
