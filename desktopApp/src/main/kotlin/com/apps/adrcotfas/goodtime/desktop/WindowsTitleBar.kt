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

import com.sun.jna.Function
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.ptr.IntByReference
import java.awt.Window

private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
private const val DWMWA_CAPTION_COLOR = 35
private const val DWMWA_TEXT_COLOR = 36
private const val BLACK = 0x000000
private const val WHITE = 0xffffff
private const val WCA_USE_DARK_MODE_COLORS = 26
private const val WM_NCACTIVATE = 0x0086

private val setWindowAttribute by lazy {
    NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute", Function.ALT_CONVENTION)
}

private val setWindowCompositionAttribute by lazy {
    runCatching { NativeLibrary.getInstance("user32").getFunction("SetWindowCompositionAttribute", Function.ALT_CONVENTION) }
        .getOrNull()
}

@Structure.FieldOrder("attribute", "value", "size")
internal class CaptionCompositionAttribute(value: Pointer) : Structure() {
    @JvmField val attribute = WCA_USE_DARK_MODE_COLORS
    @JvmField val value = value
    @JvmField val size = ULONG_PTR(Int.SIZE_BYTES.toLong())
}

internal fun applyTitleBarTheme(window: Window, darkTheme: Boolean) {
    val handle = HWND(Native.getComponentPointer(window))
    val dark = IntByReference(if (darkTheme) 1 else 0)
    setAttribute(handle, DWMWA_USE_IMMERSIVE_DARK_MODE, dark)
    val caption = IntByReference(if (darkTheme) BLACK else WHITE)
    if (setAttribute(handle, DWMWA_CAPTION_COLOR, caption) >= 0) {
        setAttribute(handle, DWMWA_TEXT_COLOR, IntByReference(if (darkTheme) WHITE else BLACK))
    } else {
        // Windows 10 uses a separate composition flag for native caption colors.
        setWindowCompositionAttribute?.invokeInt(arrayOf(handle, CaptionCompositionAttribute(dark.pointer)))
    }

    // Windows can cache the previous caption until its non-client activation changes.
    val user32 = User32.INSTANCE
    val active = if (user32.GetForegroundWindow() == handle) 1L else 0L
    user32.SendMessage(handle, WM_NCACTIVATE, WPARAM(1 - active), LPARAM(0))
    user32.SendMessage(handle, WM_NCACTIVATE, WPARAM(active), LPARAM(0))
}

private fun setAttribute(handle: HWND, attribute: Int, value: IntByReference): Int =
    setWindowAttribute.invokeInt(arrayOf(handle, attribute, value, Int.SIZE_BYTES))
