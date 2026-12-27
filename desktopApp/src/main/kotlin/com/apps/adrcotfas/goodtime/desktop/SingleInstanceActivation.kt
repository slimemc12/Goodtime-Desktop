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

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Locale
import javax.swing.SwingUtilities

/** A session-local, auto-reset event shared by launches using the same data directory. */
internal class SingleInstanceActivation(profile: Path) : AutoCloseable {
    private val kernel = Kernel32.INSTANCE
    private val name = MessageDigest.getInstance("SHA-256")
        .digest(profile.toRealPath().toString().lowercase(Locale.ROOT).toByteArray())
        .joinToString("") { "%02x".format(it) }
    private val event = checkNotNull(kernel.CreateEvent(null, false, false, "Local\\Goodtime-activate-$name"))

    @Volatile
    private var closed = false
    private var listener: Thread? = null

    fun signal() {
        check(kernel.SetEvent(event)) { "Could not activate Goodtime" }
    }

    fun listen(onActivate: () -> Unit) {
        check(listener == null)
        listener = Thread({
            while (!closed && kernel.WaitForSingleObject(event, WinBase.INFINITE) == WinBase.WAIT_OBJECT_0) {
                if (!closed) SwingUtilities.invokeLater { if (!closed) onActivate() }
            }
        }, "Goodtime activation listener").apply {
            isDaemon = true
            start()
        }
    }

    override fun close() {
        closed = true
        listener?.let {
            kernel.SetEvent(event)
            it.join()
        }
        kernel.CloseHandle(event)
    }
}
