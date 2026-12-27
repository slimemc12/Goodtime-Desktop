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

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import java.awt.Window

internal class WindowsFullscreen(private val window: Window) {
    private data class WindowedState(val style: Int, val placement: WinUser.WINDOWPLACEMENT)

    private val user32 = User32.INSTANCE
    private var windowed: WindowedState? = null
    val active: Boolean get() = windowed != null

    fun setEnabled(enabled: Boolean) {
        if (enabled == active) return
        val handle = HWND(Native.getComponentPointer(window))
        if (enabled) enter(handle) else leave(handle)
    }

    private fun enter(handle: HWND) {
        val monitor = user32.MonitorFromWindow(handle, WinUser.MONITOR_DEFAULTTONEAREST)
        val info = WinUser.MONITORINFO()
        check(user32.GetMonitorInfo(monitor, info).booleanValue()) { "Could not get monitor bounds" }
        val placement = WinUser.WINDOWPLACEMENT()
        check(user32.GetWindowPlacement(handle, placement).booleanValue()) { "Could not save window placement" }

        val style = user32.GetWindowLong(handle, WinUser.GWL_STYLE)
        windowed = WindowedState(style, placement)
        if (placement.showCmd == WinUser.SW_SHOWMAXIMIZED) user32.ShowWindow(handle, WinUser.SW_RESTORE)

        val frame = WinUser.WS_CAPTION or WinUser.WS_THICKFRAME
        user32.SetWindowLong(handle, WinUser.GWL_STYLE, (style and frame.inv() and WinUser.WS_MAXIMIZE.inv()) or WinUser.WS_POPUP)
        val bounds = info.rcMonitor
        val positioned = user32.SetWindowPos(
            handle,
            null, // HWND_TOP
            bounds.left,
            bounds.top,
            bounds.right - bounds.left,
            bounds.bottom - bounds.top,
            WinUser.SWP_FRAMECHANGED or WinUser.SWP_NOOWNERZORDER,
        )
        if (!positioned) {
            leave(handle)
            error("Could not make the window fill the monitor")
        }
    }

    private fun leave(handle: HWND) {
        val saved = checkNotNull(windowed)
        // Restore the frame before letting Windows maximize it into the monitor's work area.
        val placementFlags = WinUser.WS_MAXIMIZE or WinUser.WS_MINIMIZE
        user32.SetWindowLong(handle, WinUser.GWL_STYLE, saved.style and placementFlags.inv())
        user32.SetWindowPos(
            handle, null, 0, 0, 0, 0,
            WinUser.SWP_FRAMECHANGED or WinUser.SWP_NOZORDER or WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE,
        )
        check(user32.SetWindowPlacement(handle, saved.placement).booleanValue()) { "Could not restore window placement" }
        window.validate()
        windowed = null
    }
}
