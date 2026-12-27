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

import com.apps.adrcotfas.goodtime.data.local.DatabaseHolder
import com.apps.adrcotfas.goodtime.data.local.LocalDataRepository
import com.apps.adrcotfas.goodtime.data.model.Label
import com.apps.adrcotfas.goodtime.data.model.TimerProfile
import com.apps.adrcotfas.goodtime.di.IO_SCOPE
import com.apps.adrcotfas.goodtime.di.coreModule
import com.apps.adrcotfas.goodtime.di.coroutineScopeModule
import com.apps.adrcotfas.goodtime.di.localDataModule
import com.apps.adrcotfas.goodtime.di.platformModule
import com.apps.adrcotfas.goodtime.di.timerManagerModule
import com.apps.adrcotfas.goodtime.fakes.FakeTimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopTimerRecoveryTest {
    private val clock = FakeTimeProvider()
    private val minute = 60_000L

    private suspend fun launch(
        profile: Path,
        checkState: suspend (TimerManager, LocalDataRepository) -> Unit,
    ) {
        val overrides =
            module {
                single<Path> { profile }
                single<TimeProvider> { clock }
            }
        val app =
            koinApplication {
                modules(coroutineScopeModule, coreModule(false), localDataModule, platformModule, timerManagerModule, overrides)
            }
        val io = app.koin.get<CoroutineScope>(named(IO_SCOPE))
        val db = app.koin.get<DatabaseHolder>()
        try {
            val timer = app.koin.get<TimerManager>()
            timer.awaitReady()
            timer.catchUpIfExpired()
            io.coroutineContext[TimerWrites]!!.flush()
            checkState(timer, app.koin.get())
            io.coroutineContext[TimerWrites]!!.flush()
        } finally {
            io.coroutineContext[Job]!!.cancelAndJoin()
            db.current.close()
            app.close()
        }
    }

    @Test
    fun flowRestoresEarnedCreditAndRespectsABudgetReset() = runBlocking {
        val profile = Files.createTempDirectory("goodtime-flow")
        try {
            withTimeout(30_000) {
                clock.elapsedRealtime = 60 * minute
                launch(profile) { timer, repo ->
                    val flow = TimerProfile(isCountdown = false, workBreakRatio = 3)
                    repo.updateDefaultLabel(Label.defaultLabel().copy(timerProfile = flow))
                    timer.timerData.first { !it.label.isCountdown }
                    timer.start()
                    clock.elapsedRealtime += 12 * minute
                    assertEquals(4L, timer.timerData.value.getBreakBudget(clock.elapsedRealtime).inWholeMinutes)
                    timer.resetBreakBudget()
                }
                clock.elapsedRealtime += 6 * minute
                launch(profile) { timer, _ ->
                    assertEquals(TimerState.RUNNING, timer.timerData.value.runtime.state)
                    assertEquals(18 * minute, timer.timerData.value.getBaseTime(clock))
                    assertEquals(2L, timer.timerData.value.getBreakBudget(clock.elapsedRealtime).inWholeMinutes)
                    timer.skip()
                    assertEquals(TimerType.BREAK, timer.timerData.value.runtime.type)
                    assertEquals(2 * minute, timer.timerData.value.getBaseTime(clock))
                }
                clock.elapsedRealtime += 3 * minute
                launch(profile) { timer, repo ->
                    assertEquals(TimerState.FINISHED, timer.timerData.value.runtime.state)
                    val sessions = repo.selectAllSessions().first()
                    assertEquals(18L, sessions.single { it.isWork }.duration)
                    assertEquals(2L, sessions.single { !it.isWork }.duration)
                }
            }
        } finally {
            assertTrue(profile.toFile().deleteRecursively())
        }
    }

    @Test
    fun pausedExtensionAndOverdueCompletionSurviveRelaunch() = runBlocking {
        val profile = Files.createTempDirectory("goodtime-recovery")
        try {
            withTimeout(30_000) {
                clock.elapsedRealtime = 60 * minute
                launch(profile) { timer, _ ->
                    timer.start()
                    clock.elapsedRealtime += 2 * minute
                    timer.toggle()
                    timer.addOneMinute()
                }
                clock.elapsedRealtime += 40 * minute
                launch(profile) { timer, _ ->
                    val paused = timer.timerData.value
                    assertEquals(TimerState.PAUSED, paused.runtime.state)
                    assertEquals(24 * minute, paused.getBaseTime(clock))
                    timer.toggle()
                    assertEquals(40 * minute, timer.timerData.value.runtime.timeSpentPaused)
                }
                val deadline = clock.now() + 24 * minute
                clock.elapsedRealtime += 70 * minute
                launch(profile) { timer, _ ->
                    assertEquals(TimerState.FINISHED, timer.timerData.value.runtime.state)
                    assertFalse(timer.catchUpIfExpired())
                    timer.updateFinishedSession(updateDuration = false, notes = "Recovered")
                }
                launch(profile) { timer, repo ->
                    assertEquals(TimerState.FINISHED, timer.timerData.value.runtime.state)
                    assertEquals(26L, timer.timerData.value.completedMinutes)
                    val session = repo.selectAllSessions().first().single()
                    assertEquals(deadline, session.timestamp)
                    assertEquals(26L, session.duration)
                    assertEquals(40L, session.interruptions)
                    assertEquals("Recovered", session.notes)
                    timer.reset(FinishActionType.MANUAL_DO_NOTHING)
                }
                launch(profile) { timer, repo ->
                    assertEquals(TimerState.RESET, timer.timerData.value.runtime.state)
                    assertEquals(1, repo.selectAllSessions().first().size)
                }
            }
        } finally {
            assertTrue(profile.toFile().deleteRecursively())
        }
    }
}
