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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.apps.adrcotfas.goodtime.ui.CompactPreferenceGroupTitle
import com.apps.adrcotfas.goodtime.ui.DropdownMenuListItem
import java.util.prefs.Preferences

internal class WindowsPreferences(private val store: Preferences) {
    var closeToTray: Boolean
        get() = store.getBoolean("closeToTray", true)
        set(value) = store.putBoolean("closeToTray", value)

    var completionNotifications: Boolean
        get() = store.getBoolean("completionNotifications", true)
        set(value) = store.putBoolean("completionNotifications", value)

    var completionSound: Boolean
        get() = store.getBoolean("completionSound", true)
        set(value) = store.putBoolean("completionSound", value)

    var focusSound: String
        get() = store.get("focusSound", SYSTEM_SOUND)
        set(value) = store.put("focusSound", value)

    var breakSound: String
        get() = store.get("breakSound", SYSTEM_SOUND)
        set(value) = store.put("breakSound", value)

    var insistentSound: Boolean
        get() = store.getBoolean("insistentSound", false)
        set(value) = store.putBoolean("insistentSound", value)

    var windowWidth: Int
        get() = store.getInt("windowWidth", 1280).coerceAtLeast(360)
        set(value) = store.putInt("windowWidth", value)

    var windowHeight: Int
        get() = store.getInt("windowHeight", 720).coerceAtLeast(560)
        set(value) = store.putInt("windowHeight", value)

    var windowMaximized: Boolean
        get() = store.getBoolean("windowMaximized", false)
        set(value) = store.putBoolean("windowMaximized", value)

    var windowFullscreen: Boolean
        get() = store.getBoolean("windowFullscreen", false)
        set(value) = store.putBoolean("windowFullscreen", value)
}

@Composable
internal fun WindowsSettings(preferences: WindowsPreferences, trayAvailable: Boolean) {
    var closeToTray by remember(preferences) { mutableStateOf(preferences.closeToTray) }
    var startup by remember { mutableStateOf(runCatching { WindowsStartup.mode() }.getOrDefault(StartupMode.DISABLED)) }
    var startupError by remember { mutableStateOf(false) }
    val closeOptions = listOf("Quit app", "Close to tray")

    CompactPreferenceGroupTitle(text = "App behaviour")
    DropdownMenuListItem(
        title = "When closing the app",
        subtitle = if (trayAvailable) null else "The Windows notification area is unavailable.",
        value = closeOptions[if (closeToTray && trayAvailable) 1 else 0],
        enabled = trayAvailable,
        dropdownMenuOptions = closeOptions,
        onDropdownMenuItemSelected = {
            preferences.closeToTray = it == 1
            closeToTray = preferences.closeToTray
        },
    )
    DropdownMenuListItem(
        title = "Start with Windows",
        subtitle = when {
            !WindowsStartup.available -> "Available when running the packaged Goodtime.exe."
            startupError -> "The Windows startup setting could not be saved."
            else -> null
        },
        value = startup.title,
        enabled = WindowsStartup.available,
        dropdownMenuOptions = StartupMode.entries.map { it.title },
        onDropdownMenuItemSelected = { index ->
            val choice = StartupMode.entries[index]
            startupError = runCatching { WindowsStartup.setMode(choice) }.isFailure
            if (!startupError) startup = choice
        },
    )
}
