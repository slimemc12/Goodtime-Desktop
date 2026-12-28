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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An elapsed-time measurement independent of focus sessions and break budgets. */
class Stopwatch(
    private val clock: TimeProvider,
    private val onStarted: () -> Unit = {},
    private val onReset: (elapsedMillis: Long) -> Unit = {},
) {
    private val state = MutableStateFlow(TimerState.RESET)
    val timerState = state.asStateFlow()

    private var startedAt = 0L
    private var accumulated = 0L

    fun elapsedMillis(): Long = accumulated + if (state.value == TimerState.RUNNING) {
        (clock.elapsedRealtime() - startedAt).coerceAtLeast(0)
    } else {
        0L
    }

    fun toggle() {
        if (state.value == TimerState.RUNNING) {
            accumulated = elapsedMillis()
            state.value = TimerState.PAUSED
        } else {
            if (state.value == TimerState.RESET) onStarted()
            startedAt = clock.elapsedRealtime()
            state.value = TimerState.RUNNING
        }
    }

    fun reset() {
        if (state.value != TimerState.RESET) {
            onReset(elapsedMillis())
        }
        accumulated = 0L
        state.value = TimerState.RESET
    }

    fun restore(elapsed: Long, running: Boolean) {
        accumulated = elapsed.coerceAtLeast(0)
        startedAt = clock.elapsedRealtime()
        state.value = if (running) TimerState.RUNNING else TimerState.PAUSED
    }
}
