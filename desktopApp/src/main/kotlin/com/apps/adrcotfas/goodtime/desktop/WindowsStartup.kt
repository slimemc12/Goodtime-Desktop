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

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.nio.file.Path

internal enum class StartupMode(val title: String) {
    DISABLED("Don't start"),
    TRAY("Start minimized to tray"),
    OPEN("Start with window open"),
}

internal object WindowsStartup {
    private const val KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val NAME = "Goodtime"
    private val root = WinReg.HKEY_CURRENT_USER

    private val command = ProcessHandle.current().info().command().orElse(null)
        ?.takeIf { Path.of(it).fileName.toString().equals("Goodtime.exe", ignoreCase = true) }
        ?.let { "\"$it\"" }

    val available = command != null

    fun mode(): StartupMode {
        if (!available) return StartupMode.DISABLED
        if (!Advapi32Util.registryValueExists(root, KEY, NAME)) return StartupMode.DISABLED
        val registered = Advapi32Util.registryGetStringValue(root, KEY, NAME)
        return if (registered.endsWith(" --tray")) StartupMode.TRAY else StartupMode.OPEN
    }

    fun setMode(mode: StartupMode) {
        val launcher = checkNotNull(command)
        if (mode != StartupMode.DISABLED) {
            Advapi32Util.registryCreateKey(root, KEY)
            val value = if (mode == StartupMode.TRAY) "$launcher --tray" else launcher
            Advapi32Util.registrySetStringValue(root, KEY, NAME, value)
        } else if (Advapi32Util.registryValueExists(root, KEY, NAME)) {
            Advapi32Util.registryDeleteValue(root, KEY, NAME)
        }
    }
}
