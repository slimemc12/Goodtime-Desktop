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
package com.apps.adrcotfas.goodtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import com.apps.adrcotfas.goodtime.bl.DesktopCompletionEvents
import com.apps.adrcotfas.goodtime.bl.TimeProvider
import com.apps.adrcotfas.goodtime.bl.Stopwatch
import com.apps.adrcotfas.goodtime.bl.TimerManager
import com.apps.adrcotfas.goodtime.bl.TimerType
import com.apps.adrcotfas.goodtime.bl.TimerWrites
import com.apps.adrcotfas.goodtime.data.local.DatabaseHolder
import com.apps.adrcotfas.goodtime.data.settings.SettingsRepository
import com.apps.adrcotfas.goodtime.data.settings.select
import com.apps.adrcotfas.goodtime.di.IO_SCOPE
import com.apps.adrcotfas.goodtime.di.MAIN_SCOPE
import com.apps.adrcotfas.goodtime.di.coreModule
import com.apps.adrcotfas.goodtime.di.coroutineScopeModule
import com.apps.adrcotfas.goodtime.di.localDataModule
import com.apps.adrcotfas.goodtime.di.mainModule
import com.apps.adrcotfas.goodtime.di.platformModule
import com.apps.adrcotfas.goodtime.di.timerManagerModule
import com.apps.adrcotfas.goodtime.di.viewModelModule
import com.apps.adrcotfas.goodtime.main.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.qualifier.named

@Composable
fun DesktopApp(
    onTimerReady: (TimerManager, TimeProvider) -> Unit = { _, _ -> },
    onCompletion: (TimerType) -> Unit = {},
    fullscreen: Boolean = false,
    fullscreenApplied: Boolean = fullscreen,
    onFullscreenChange: ((Boolean) -> Unit)? = null,
    desktopSettings: (@Composable () -> Unit)? = null,
    desktopNotifications: (@Composable (Boolean) -> Unit)? = null,
    timerWindowControl: (@Composable () -> Unit)? = null,
    onThemeChanged: (Boolean) -> Unit = {},
    onAutoStartChanged: (Boolean) -> Unit = {},
    stopwatch: Stopwatch? = null,
    onSessionAcknowledged: () -> Unit = {},
) {
    val completionCallback by rememberUpdatedState(onCompletion)
    KoinApplication(
        application = {
            modules(
                coroutineScopeModule,
                coreModule(isDebug = false),
                localDataModule,
                timerManagerModule,
                mainModule,
                viewModelModule,
                platformModule,
            )
        },
    ) {
        val database = koinInject<DatabaseHolder>()
        val ioScope = koinInject<CoroutineScope>(named(IO_SCOPE))
        val timerScope = koinInject<CoroutineScope>(named(MAIN_SCOPE))
        val timer = koinInject<TimerManager>()
        val clock = koinInject<TimeProvider>()
        val completionEvents = koinInject<DesktopCompletionEvents>()
        LaunchedEffect(completionEvents) {
            completionEvents.finished.collect { completionCallback(it) }
        }
        var ready by remember(timer) { mutableStateOf(false) }
        DisposableEffect(database, ioScope, timerScope) {
            onDispose {
                timerScope.cancel()
                // Do not close SQLite between inserting a session and committing its snapshot.
                runBlocking {
                    val writes = checkNotNull(ioScope.coroutineContext[TimerWrites])
                    if (withTimeoutOrNull(5000) { writes.flush() } == null) {
                        System.err.println("Timer writes did not finish before shutdown")
                    }
                    val ioJob = checkNotNull(ioScope.coroutineContext[Job])
                    withTimeoutOrNull(2000) { ioJob.cancelAndJoin() }
                }
                database.current.close()
            }
        }
        val settings = koinInject<SettingsRepository>()
        LaunchedEffect(settings) {
            settings.select { it.autoStartFocus || it.autoStartBreak }.collect(onAutoStartChanged)
        }
        // Windows enables all local features at startup.
        LaunchedEffect(settings, timer) {
            if (!settings.settings.first().isPro) {
                settings.update { it.copy(isPro = true) }
            }
            timer.awaitReady()
            onTimerReady(timer, clock)
            timer.catchUpIfExpired()
            ready = true
        }
        val main = koinViewModel<MainViewModel>()
        val state by main.uiState.collectAsState()
        if (ready && !state.loading && state.isPro) {
            GoodtimeApp(
                mainViewModel = main,
                backgroundTimerScope = timerScope,
                desktopFullscreen = fullscreen,
                desktopFullscreenApplied = fullscreenApplied,
                onDesktopFullscreenChange = onFullscreenChange,
                desktopSettings = desktopSettings,
                desktopNotifications = desktopNotifications,
                timerWindowControl = timerWindowControl,
                stopwatch = stopwatch,
                onSessionAcknowledged = onSessionAcknowledged,
                onThemeChanged = onThemeChanged,
            )
        }
    }
}
