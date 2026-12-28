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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.apps.adrcotfas.goodtime.bl.FinishActionType
import com.apps.adrcotfas.goodtime.bl.Stopwatch
import com.apps.adrcotfas.goodtime.bl.TimeProvider
import com.apps.adrcotfas.goodtime.bl.TimeUtils.formatMilliseconds
import com.apps.adrcotfas.goodtime.bl.TimerManager
import com.apps.adrcotfas.goodtime.bl.TimerState
import com.apps.adrcotfas.goodtime.bl.TimerType
import com.apps.adrcotfas.goodtime.bl.getBaseTime
import com.apps.adrcotfas.goodtime.bl.isActive
import com.apps.adrcotfas.goodtime.bl.isRunning
import com.apps.adrcotfas.goodtime.data.model.TimerProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class TimerMode {
    COUNTDOWN,
    STOPWATCH,
    BREAK_BUDGET,
}

private fun TimerProfile.preferredMode(): TimerMode = when {
    isCountdown -> TimerMode.COUNTDOWN
    isBreakEnabled -> TimerMode.BREAK_BUDGET
    else -> TimerMode.STOPWATCH
}

internal class TimerControls(
    private val timer: TimerManager,
    private val clock: TimeProvider,
    scope: CoroutineScope,
) {
    val data get() = timer.timerData
    private val current get() = data.value
    private var stopwatchLabelName = current.getLabelName()
    val stopwatch = Stopwatch(
        clock = clock,
        onStarted = { stopwatchLabelName = current.getLabelName() },
        onReset = { elapsedMillis ->
            timer.saveStandaloneStopwatchSession(elapsedMillis, stopwatchLabelName)
        },
    )
    private var mode by mutableStateOf(TimerMode.COUNTDOWN)
    val stopwatchEnabled get() = mode != TimerMode.COUNTDOWN
    val usesBreakBudget get() = mode == TimerMode.BREAK_BUDGET
    val standaloneStopwatch get() = stopwatch.takeIf { mode == TimerMode.STOPWATCH }

    init {
        var selection = current.getLabelName() to current.label.savedProfile.preferredMode()
        if (selection.second != TimerMode.COUNTDOWN) {
            val runtime = current.runtime
            if (runtime.state.isActive) {
                val countUp = runtime.type == TimerType.FOCUS && runtime.endTime == 0L
                if (selection.second == TimerMode.BREAK_BUDGET && (countUp || runtime.type != TimerType.FOCUS)) {
                    mode = TimerMode.BREAK_BUDGET
                } else if (countUp) {
                    stopwatch.restore(current.getBaseTime(clock), runtime.state.isRunning)
                    timer.reset(FinishActionType.MANUAL_DO_NOTHING)
                    mode = TimerMode.STOPWATCH
                } else {
                    // A saved session with a deadline already has a countdown to finish.
                    timer.useCountdownForCurrentProfile(true)
                }
            } else {
                changeMode(selection.second)
            }
        }
        scope.launch {
            data.map { it.getLabelName() to it.label.savedProfile.preferredMode() }.distinctUntilChanged().collect {
                if (it != selection) {
                    selection = it
                    changeMode(it.second)
                }
            }
        }
    }

    val state: TimerState get() = standaloneStopwatch?.timerState?.value ?: current.runtime.state
    private fun displayMillis() = standaloneStopwatch?.elapsedMillis() ?: current.getBaseTime(clock).coerceAtLeast(0)

    val time: String get() = displayMillis().formatMilliseconds()

    fun nextDisplayTickMillis(): Long {
        val remaining = displayMillis()
        if (remaining == 0L) return 1000L
        val partialSecond = remaining % 1000L
        return if (mode != TimerMode.STOPWATCH && current.isCurrentSessionCountdown()) partialSecond + 1 else 1000L - partialSecond
    }
    val session: String get() = when (current.runtime.type) {
        TimerType.FOCUS -> if (stopwatchEnabled) "Stopwatch" else "Focus"
        TimerType.BREAK -> "Break"
        TimerType.LONG_BREAK -> "Long break"
    }
    val status: String get() = when (state) {
        TimerState.RESET -> "Ready · $time"
        TimerState.RUNNING -> "$session · $time"
        TimerState.PAUSED -> "Paused · $time"
        TimerState.FINISHED -> "$session complete"
    }
    val primaryAction: String get() = when (state) {
        TimerState.RESET -> if (stopwatchEnabled) "Start stopwatch" else "Start focus"
        TimerState.RUNNING -> "Pause"
        TimerState.PAUSED -> "Resume"
        TimerState.FINISHED -> "Next session"
    }
    val canToggle: Boolean
        get() = mode == TimerMode.STOPWATCH || current.isReady && (!state.isRunning || current.canPause())
    val canSkip: Boolean
        get() = mode != TimerMode.STOPWATCH && state.isActive && current.canSkip(clock.elapsedRealtime())
    val breakAction: String get() = if (current.runtime.type == TimerType.FOCUS) "Start break" else "End break"
    val canAddMinute: Boolean
        get() = !stopwatchEnabled && state.isActive && current.canAddMinute()
    val canReset: Boolean get() = state.isActive

    fun switchMode() {
        val next = when {
            stopwatchEnabled -> TimerMode.COUNTDOWN
            current.label.savedProfile.preferredMode() == TimerMode.BREAK_BUDGET -> TimerMode.BREAK_BUDGET
            else -> TimerMode.STOPWATCH
        }
        changeMode(next)
    }

    private fun changeMode(next: TimerMode) {
        if (next == mode) return
        if (mode == TimerMode.STOPWATCH) {
            stopwatch.reset()
        } else if (current.runtime.state == TimerState.FINISHED) {
            timer.reset(FinishActionType.MANUAL_DO_NOTHING)
        } else if (current.runtime.state.isActive) {
            timer.reset()
        }
        timer.useCountdownForCurrentProfile(next == TimerMode.COUNTDOWN)
        mode = next
    }

    fun toggle() {
        if (!canToggle) return
        if (mode == TimerMode.STOPWATCH) {
            stopwatch.toggle()
            return
        }
        when (current.runtime.state) {
            TimerState.RESET -> timer.start(TimerType.FOCUS)
            TimerState.FINISHED -> timer.next()
            else -> timer.toggle()
        }
    }

    fun skip() {
        if (canSkip) timer.skip()
    }

    fun addMinute() {
        if (canAddMinute) timer.addOneMinute()
    }

    fun reset() {
        if (mode == TimerMode.STOPWATCH) stopwatch.reset() else if (canReset) timer.reset()
    }
}
