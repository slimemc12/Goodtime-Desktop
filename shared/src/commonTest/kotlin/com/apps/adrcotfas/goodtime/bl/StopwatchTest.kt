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
package com.apps.adrcotfas.goodtime.bl

import com.apps.adrcotfas.goodtime.fakes.FakeTimeProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class StopwatchTest {
    @Test
    fun pauseExcludesIdleTimeAndResetClearsRunningTime() {
        val clock = FakeTimeProvider()
        val stopwatch = Stopwatch(clock)

        stopwatch.toggle()
        clock.elapsedRealtime = 2300
        assertEquals(2300L, stopwatch.elapsedMillis())

        stopwatch.toggle()
        clock.elapsedRealtime = 9000
        assertEquals(TimerState.PAUSED, stopwatch.timerState.value)
        assertEquals(2300L, stopwatch.elapsedMillis())

        stopwatch.toggle()
        clock.elapsedRealtime = 11_000
        assertEquals(4300L, stopwatch.elapsedMillis())

        stopwatch.reset()
        assertEquals(TimerState.RESET, stopwatch.timerState.value)
        assertEquals(0L, stopwatch.elapsedMillis())
    }

    @Test
    fun resetReportsOnlyActiveElapsedTimeOnce() {
        val clock = FakeTimeProvider()
        val savedDurations = mutableListOf<Long>()
        val stopwatch = Stopwatch(clock, onReset = savedDurations::add)

        stopwatch.toggle()
        clock.elapsedRealtime = 70_000
        stopwatch.toggle() // pause
        clock.elapsedRealtime = 500_000 // paused time must not count
        stopwatch.toggle() // resume
        clock.elapsedRealtime = 1_100_000
        stopwatch.reset()
        stopwatch.reset()

        assertEquals(listOf(670_000L), savedDurations)
    }
}
