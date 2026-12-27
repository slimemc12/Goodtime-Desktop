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

import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CompletionSoundTest {
    @Test
    fun allBundledPresetsAreReadableAsAudio() {
        for (preset in completionPresets.keys - SYSTEM_SOUND) {
            val asset = assertNotNull(javaClass.getResource("/completion-sounds/$preset.wav"))
            AudioSystem.getAudioInputStream(asset).use { stream ->
                assertTrue(stream.frameLength > 0, preset)
            }
        }
    }
}
