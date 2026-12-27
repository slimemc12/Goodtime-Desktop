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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** One FIFO for timer snapshots, streaks, break budgets and session edits in the same IO scope. */
internal class TimerWrites : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<TimerWrites>

    private val mutex = Mutex()

    fun enqueue(
        scope: CoroutineScope,
        write: suspend () -> Unit,
    ) {
        // Queue in event order before returning to the caller. Do the work on the IO dispatcher.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            mutex.withLock {
                yield()
                write()
            }
        }
    }

    suspend fun flush() = mutex.withLock { Unit }
}

internal fun CoroutineScope.launchTimerWrite(write: suspend () -> Unit) {
    val queue = coroutineContext[TimerWrites]
    if (queue == null) {
        launch { write() }
    } else {
        queue.enqueue(this, write)
    }
}
