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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import javax.sound.sampled.AudioSystem

internal const val SYSTEM_SOUND = "system"
internal const val CUSTOM_SOUND_PREFIX = "file:"

internal val completionPresets = linkedMapOf(
    SYSTEM_SOUND to "Windows system sound",
    "bubble_pop" to "Bubble pop",
    "digital_tone" to "Digital tone",
    "doorbell" to "Doorbell",
    "harp_chime" to "Harp chime",
    "marimba" to "Marimba",
    "positive_chime" to "Positive chime",
)

internal class CompletionAudio(private val scope: CoroutineScope) {
    private var playback: Job? = null

    fun play(sound: String, repeat: Boolean) {
        stop()
        playback = scope.launch {
            do {
                playOnce(sound)
                if (repeat) delay(2000)
            } while (repeat)
        }
    }

    fun stop() {
        playback?.cancel()
        playback = null
    }
}

private suspend fun playOnce(sound: String) = withContext(Dispatchers.IO) {
    if (sound == SYSTEM_SOUND) {
        playCompletionSound()
        return@withContext
    }
    try {
        val source = soundSource(sound)
        val clip = AudioSystem.getClip()
        try {
            AudioSystem.getAudioInputStream(source).use { clip.open(it) }
            clip.start()
            delay((clip.microsecondLength / 1000).coerceAtLeast(1))
        } finally {
            clip.close()
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        System.err.println("Could not play Goodtime sound: ${exception.message}")
        playCompletionSound()
    }
}

private fun soundSource(sound: String): URL =
    if (sound.startsWith(CUSTOM_SOUND_PREFIX)) {
        File(sound.removePrefix(CUSTOM_SOUND_PREFIX)).toURI().toURL()
    } else {
        requireNotNull(CompletionAudio::class.java.getResource("/completion-sounds/$sound.wav"))
    }
