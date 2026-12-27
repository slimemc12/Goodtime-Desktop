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

import com.apps.adrcotfas.goodtime.bl.TimerType
import java.awt.MouseInfo
import java.awt.Point
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.Image

internal class WindowsTray(
    image: Image,
    open: () -> Unit,
    showMenu: (Point) -> Unit,
) : AutoCloseable {
    private val tray = SystemTray.getSystemTray()
    private val icon = TrayIcon(
        image,
        "Goodtime",
    ).apply { isImageAutoSize = true }

    init {
        icon.addActionListener { open() }
        icon.addMouseListener(object : MouseAdapter() {
            override fun mouseReleased(event: MouseEvent) {
                if (event.isPopupTrigger || event.button == MouseEvent.BUTTON3) {
                    showMenu(MouseInfo.getPointerInfo()?.location ?: event.point)
                } else if (event.button == MouseEvent.BUTTON1) {
                    open()
                }
            }
        })
        tray.add(icon)
    }

    fun update(timer: TimerControls) {
        icon.toolTip = "Goodtime — ${timer.status}"
    }

    fun notifyCompletion(type: TimerType) {
        val message = if (type == TimerType.FOCUS) "Focus session complete" else "Break complete"
        icon.displayMessage("Goodtime", message, TrayIcon.MessageType.NONE)
    }

    override fun close() = tray.remove(icon)
}

internal fun playCompletionSound() {
    val toolkit = Toolkit.getDefaultToolkit()
    val sound = toolkit.getDesktopProperty("win.sound.exclamation") as? Runnable
    if (sound != null) sound.run() else toolkit.beep()
}
