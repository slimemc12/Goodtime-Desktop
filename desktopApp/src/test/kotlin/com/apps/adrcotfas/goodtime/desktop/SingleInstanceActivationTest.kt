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

import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertTrue

class SingleInstanceActivationTest {
    @Test
    fun activationIsRetainedUntilListenerStarts() {
        val profile = Files.createTempDirectory("goodtime-activation-test")
        try {
            SingleInstanceActivation(profile).use { primary ->
                SingleInstanceActivation(profile).use { secondary -> secondary.signal() }
                val activated = CountDownLatch(1)
                primary.listen {
                    check(SwingUtilities.isEventDispatchThread())
                    activated.countDown()
                }
                assertTrue(activated.await(5, TimeUnit.SECONDS))
            }
        } finally {
            Files.delete(profile)
        }
    }

    @Test
    fun activationFromSecondHandleWakesExistingListener() {
        val profile = Files.createTempDirectory("goodtime-activation-test")
        try {
            SingleInstanceActivation(profile).use { primary ->
                val activated = CountDownLatch(1)
                primary.listen { activated.countDown() }
                SingleInstanceActivation(profile).use { it.signal() }
                assertTrue(activated.await(5, TimeUnit.SECONDS))
            }
        } finally {
            Files.delete(profile)
        }
    }
}
