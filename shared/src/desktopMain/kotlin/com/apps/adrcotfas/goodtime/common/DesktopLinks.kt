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
package com.apps.adrcotfas.goodtime.common

import goodtime_productivity.shared.generated.resources.Res
import goodtime_productivity.shared.generated.resources.contact_address
import goodtime_productivity.shared.generated.resources.feedback_title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import java.awt.Desktop
import java.net.URI

internal class DesktopLinks(
    private val scope: CoroutineScope,
) : UrlOpener, FeedbackHelper {
    override fun openUrl(url: String) {
        scope.launch {
            runCatching { Desktop.getDesktop().browse(URI(url)) }
                .onFailure { System.err.println("Could not open browser: ${it.message}") }
        }
    }

    override fun sendFeedback() {
        scope.launch {
            val address = getString(Res.string.contact_address)
            val subject = getString(Res.string.feedback_title)
            runCatching { Desktop.getDesktop().mail(URI("mailto", "$address?subject=$subject", null)) }
                .onFailure { System.err.println("Could not open mail client: ${it.message}") }
        }
    }
}
