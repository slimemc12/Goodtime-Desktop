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

import kotlinx.coroutines.flow.MutableSharedFlow

internal class DesktopCompletionEvents(private val clock: TimeProvider) : EventListener {
    val finished = MutableSharedFlow<TimerType>(extraBufferCapacity = 1)

    override fun onEvent(event: Event) {
        if (event is Event.Finished && clock.elapsedRealtime() - event.runtimeState.endTime <= 5_000) {
            finished.tryEmit(event.type)
        }
    }
}
