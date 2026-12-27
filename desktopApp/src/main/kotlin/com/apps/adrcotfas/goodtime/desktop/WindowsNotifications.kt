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
import com.apps.adrcotfas.goodtime.ui.CheckboxListItem
import com.apps.adrcotfas.goodtime.ui.CompactPreferenceGroupTitle
import com.apps.adrcotfas.goodtime.ui.DropdownMenuListItem
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.sound.sampled.AudioSystem

@Composable
internal fun WindowsNotifications(
    owner: Frame?,
    preferences: WindowsPreferences,
    trayAvailable: Boolean,
    autoStarts: Boolean,
    stopSound: () -> Unit,
    previewSound: (String) -> Unit = {},
) {
    var notifications by remember(preferences) { mutableStateOf(preferences.completionNotifications) }
    var sound by remember(preferences) { mutableStateOf(preferences.completionSound) }
    var focusSound by remember(preferences) { mutableStateOf(preferences.focusSound) }
    var breakSound by remember(preferences) { mutableStateOf(preferences.breakSound) }
    var insistent by remember(preferences) { mutableStateOf(preferences.insistentSound) }

    CompactPreferenceGroupTitle(text = "Notifications")
    CheckboxListItem(
        title = "Completion Windows notification",
        subtitle = if (trayAvailable) null else "The Windows notification area is unavailable.",
        checked = notifications,
        enabled = trayAvailable,
    ) {
        preferences.completionNotifications = it
        notifications = it
    }
    CheckboxListItem(title = "Completion sound", checked = sound) {
        preferences.completionSound = it
        sound = it
        if (!it) stopSound()
    }
    SoundPicker("Focus complete sound", owner, focusSound, sound, previewSound) {
        preferences.focusSound = it
        focusSound = it
    }
    SoundPicker("Break complete sound", owner, breakSound, sound, previewSound) {
        preferences.breakSound = it
        breakSound = it
    }
    CheckboxListItem(
        title = "Insistent notification",
        subtitle = if (autoStarts) "Unavailable while either auto-start option is enabled." else "Repeat the completion sound until dismissed.",
        checked = insistent && sound && !autoStarts,
        enabled = sound && !autoStarts,
    ) {
        preferences.insistentSound = it
        insistent = it
        if (!it) stopSound()
    }
}

@Composable
private fun SoundPicker(
    title: String,
    owner: Frame?,
    selected: String,
    enabled: Boolean,
    previewSound: (String) -> Unit,
    onSelect: (String) -> Unit,
) {
    var error by remember { mutableStateOf(false) }
    val customLabel = if (selected.startsWith(CUSTOM_SOUND_PREFIX)) File(selected.removePrefix(CUSTOM_SOUND_PREFIX)).name else null
    val choices = completionPresets.values.toList() + listOfNotNull(customLabel) + "Choose audio file…"
    DropdownMenuListItem(
        title = title,
        subtitle = if (error) "Choose a supported WAV, AIFF, or AU file." else null,
        value = completionPresets[selected] ?: customLabel ?: completionPresets.getValue(SYSTEM_SOUND),
        enabled = enabled,
        dropdownMenuOptions = choices,
        onDropdownMenuItemSelected = { index ->
            error = false
            when {
                index < completionPresets.size -> {
                    val preset = completionPresets.keys.elementAt(index)
                    onSelect(preset)
                    previewSound(preset)
                }
                index == choices.lastIndex -> {
                    val dialog = FileDialog(owner, title, FileDialog.LOAD)
                    val file = try {
                        dialog.isVisible = true
                        dialog.files.firstOrNull()
                    } finally {
                        dialog.dispose()
                    }
                    if (file != null) {
                        error = runCatching { AudioSystem.getAudioFileFormat(file) }.isFailure
                        if (!error) {
                            val customSound = CUSTOM_SOUND_PREFIX + file.absolutePath
                            onSelect(customSound)
                            previewSound(customSound)
                        }
                    }
                }
                customLabel != null -> previewSound(selected)
            }
        },
    )
}
