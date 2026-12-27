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

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.apps.adrcotfas.goodtime.DesktopApp
import com.apps.adrcotfas.goodtime.bl.TimerState
import com.apps.adrcotfas.goodtime.bl.TimerManager
import java.nio.file.Files
import java.util.Locale

import java.util.prefs.AbstractPreferences
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesktopNavigationTest {
    @Test
    fun onboardingAndNavigation() {
        val locale = Locale.getDefault()
        val profile = Files.createTempDirectory("goodtime-ui")
        val previous = System.setProperty("goodtime.dataDir", profile.toString())
        val preferenceStore = InMemoryPreferences()
        val windowsPreferences = WindowsPreferences(preferenceStore)
        try {
            Locale.setDefault(Locale.US)
            runComposeUiTest {
                val fullscreen = mutableStateOf(false)
                val compact = mutableStateOf(false)
                val controls = mutableStateOf<TimerControls?>(null)
                var manager: TimerManager? = null
                var acknowledged = false
                val previews = mutableListOf<String>()
                setContent {
                    val timerScope = rememberCoroutineScope()
                    DesktopApp(
                        fullscreen = fullscreen.value,
                        onFullscreenChange = { fullscreen.value = it },
                        desktopSettings = { WindowsSettings(windowsPreferences, trayAvailable = true) },
                        desktopNotifications = { automatic ->
                            WindowsNotifications(
                                null,
                                windowsPreferences,
                                trayAvailable = true,
                                autoStarts = automatic,
                                stopSound = {},
                                previewSound = { previews.add(it) },
                            )
                        },
                        timerWindowControl = { CompactTimerButton(compact.value) { compact.value = it } },
                        onTimerReady = { timer, clock ->
                            manager = timer
                            controls.value = TimerControls(timer, clock, timerScope)
                        },
                        onSessionAcknowledged = { acknowledged = true },
                        stopwatch = controls.value?.standaloneStopwatch,
                    )
                }
                fun SemanticsNodeInteraction.activate() {
                    val action = fetchSemanticsNode().config[SemanticsActions.OnClick].action
                    runOnUiThread { check(action?.invoke() == true) }
                    mainClock.advanceTimeBy(1000)
                    waitForIdle()
                }
                fun clickIcon(name: String) {
                    waitUntil(name, timeoutMillis = 15000) {
                        onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1
                    }
                    onNodeWithContentDescription(name).activate()
                }
                repeat(3) { clickIcon("Finish") }
                waitUntil("tutorial", timeoutMillis = 15000) {
                    onAllNodesWithText("Click the timer", substring = true).fetchSemanticsNodes().isNotEmpty()
                }
                repeat(3) { clickIcon("Finish") }
                onNodeWithText("Press F11", substring = true).assertIsDisplayed()
                clickIcon("Finish")
                waitUntil("timer ready", timeoutMillis = 15000) {
                    onAllNodesWithContentDescription("Open app menu").fetchSemanticsNodes().isNotEmpty()
                }
                val menuBounds = onNodeWithContentDescription("Open app menu").fetchSemanticsNode().boundsInRoot
                val compactBounds = onNodeWithContentDescription("Show compact timer").fetchSemanticsNode().boundsInRoot
                check(menuBounds.center.x < compactBounds.center.x && menuBounds.center.y == compactBounds.center.y)
                clickIcon("Show compact timer")
                check(compact.value)
                clickIcon("Hide compact timer")
                check(!compact.value)
                onNodeWithText("25:00").activate()
                waitUntil("countdown started", timeoutMillis = 10000) {
                    onAllNodesWithText("24:", substring = true).fetchSemanticsNodes().isNotEmpty()
                }
                onNodeWithText("24:", substring = true).activate()
                val paused = onNodeWithText("24:", substring = true)
                paused.performMouseInput {
                    moveTo(center)
                    press()
                    moveBy(Offset(0f, -24f))
                    moveBy(Offset(0f, -80f))
                }
                mainClock.advanceTimeBy(100)
                paused.performMouseInput { release() }
                waitUntil("extended paused countdown", timeoutMillis = 5000) {
                    onAllNodesWithText("25:", substring = true).fetchSemanticsNodes().size == 1
                }
                onNodeWithText("25:", substring = true).activate()
                fun openPage(name: String) {
                    clickIcon("Open app menu")
                    onNodeWithText(name).activate()
                }
                openPage("Labels")
                waitUntil("Labels screen ready", timeoutMillis = 5000) {
                    onAllNodesWithText("Labels").fetchSemanticsNodes().size == 1
                }
                onNodeWithText("Labels").assertIsDisplayed()
                clickIcon("Navigate back")
                openPage("Settings")
                waitUntil("Settings screen ready", timeoutMillis = 5000) {
                    onAllNodesWithText("Timer profile").fetchSemanticsNodes().size == 1
                }
                onNodeWithText("Timer profile").assertIsDisplayed()
                fun clickSetting(title: String) {
                    val label = hasText(title)
                    onNode(hasClickAction() and (label or hasAnyDescendant(label))).activate()
                }
                onNodeWithText("Focus complete sound").performScrollTo()
                clickSetting("Focus complete sound")
                clickSetting("Marimba")
                check(windowsPreferences.focusSound == "marimba")
                check(previews == listOf("marimba"))
                clickSetting("Insistent notification")
                check(windowsPreferences.insistentSound)
                onNodeWithText("Auto start focus").performScrollTo()
                clickSetting("Auto start focus")
                waitUntil("Auto-start disables repeating", timeoutMillis = 5000) {
                    onAllNodesWithText("Unavailable while either auto-start option is enabled.").fetchSemanticsNodes().isNotEmpty()
                }
                val insistentLabel = hasText("Insistent notification")
                check(onAllNodes(hasClickAction() and (insistentLabel or hasAnyDescendant(insistentLabel))).fetchSemanticsNodes().isEmpty())
                clickSetting("Auto start focus")
                onNodeWithText("Completion sound").performScrollTo()
                clickSetting("Completion sound")
                check(!windowsPreferences.completionSound)
                clickSetting("Completion Windows notification")
                check(!windowsPreferences.completionNotifications)
                onNodeWithText("Start with Windows").performScrollTo().assertIsDisplayed()
                onNodeWithText("App behaviour").performScrollTo().assertIsDisplayed()
                onNodeWithText("When closing the app").performScrollTo()
                check(windowsPreferences.closeToTray)
                onNodeWithText("Close to tray").assertIsDisplayed()
                clickSetting("When closing the app")
                clickSetting("Quit app")
                check(!WindowsPreferences(preferenceStore).closeToTray)
                clickSetting("When closing the app")
                clickSetting("Close to tray")
                check(windowsPreferences.closeToTray)
                clickIcon("Navigate back")
                openPage("Statistics")
                waitUntil("statistics loaded", timeoutMillis = 15000) {
                    onAllNodesWithText("Timeline").fetchSemanticsNodes().size == 1
                }
                onNodeWithText("Timeline").assertIsDisplayed()
                onAllNodesWithText("Overview")[0].assertIsDisplayed()
                clickIcon("Navigate back")
                val appMenu = onNodeWithContentDescription("Open app menu")

                runOnUiThread { fullscreen.value = true }
                mainClock.advanceTimeBy(3500)
                appMenu.assertIsDisplayed()
                onRoot().performMouseInput { moveTo(center) }
                appMenu.assertIsDisplayed()
                runOnUiThread { fullscreen.value = false }
                mainClock.advanceTimeBy(1000)
                appMenu.assertIsDisplayed()

                openPage("Settings")
                onNodeWithText("Keep the screen on").assertDoesNotExist()
                val fullscreenLabel = hasText("Fullscreen")
                val fullscreenSetting = hasClickAction() and (fullscreenLabel or hasAnyDescendant(fullscreenLabel))
                waitUntil("Fullscreen control visible", timeoutMillis = 5000) {
                    onAllNodes(fullscreenSetting).fetchSemanticsNodes().size == 1
                }
                onNode(fullscreenSetting).activate()
                check(fullscreen.value)
                onNode(fullscreenSetting).activate()
                check(!fullscreen.value)
                val immersiveLabel = hasText("Immersive mode")
                val immersiveSetting = hasClickAction() and (immersiveLabel or hasAnyDescendant(immersiveLabel))
                waitUntil("Immersive mode available", timeoutMillis = 5000) {
                    onAllNodes(immersiveSetting).fetchSemanticsNodes().size == 1
                }
                onNode(immersiveSetting).activate()
                waitUntil("Immersive mode saved", timeoutMillis = 5000) {
                    onAllNodes(immersiveSetting and isOn()).fetchSemanticsNodes().isNotEmpty()
                }
                clickIcon("Navigate back")
                waitUntil("Immersive mode hides the timer bar", timeoutMillis = 5000) {
                    onAllNodesWithContentDescription("Open app menu").fetchSemanticsNodes().isEmpty()
                }
                for (useFullscreen in listOf(false, true)) {
                    runOnUiThread { fullscreen.value = useFullscreen }
                    appMenu.assertDoesNotExist()
                    onRoot().performMouseInput { moveBy(Offset(24f, 16f)) }
                    mainClock.advanceTimeBy(350)
                    appMenu.assertIsDisplayed()
                    mainClock.advanceTimeBy(3200)
                    appMenu.assertDoesNotExist()
                }
                runOnUiThread { fullscreen.value = false }
                mainClock.advanceTimeBy(350)
                appMenu.assertIsDisplayed()
                mainClock.advanceTimeBy(3200)
                appMenu.assertDoesNotExist()
                val activity = checkNotNull(controls.value)
                runOnUiThread { activity.switchMode() }
                check(activity.data.value.runtime.state == TimerState.RESET)
                onNodeWithText("00:00").activate()
                check(activity.stopwatch.timerState.value == TimerState.RUNNING)
                val stopwatchTime = onNodeWithText("00:", substring = true)
                fun dragStopwatch(direction: Float) {
                    stopwatchTime.performMouseInput {
                        moveTo(center)
                        press()
                        moveBy(Offset(0f, direction * 24f))
                        moveBy(Offset(0f, direction * 80f))
                    }
                    mainClock.advanceTimeBy(100)
                    stopwatchTime.performMouseInput { release() }
                    waitForIdle()
                }
                dragStopwatch(-1f)
                check(activity.stopwatch.timerState.value == TimerState.PAUSED)
                dragStopwatch(-1f)
                check(activity.stopwatch.timerState.value == TimerState.RUNNING)
                dragStopwatch(1f)
                check(activity.stopwatch.timerState.value == TimerState.RESET)
                onNodeWithText("00:00").activate()
                runOnUiThread { activity.switchMode() }
                check(activity.stopwatch.timerState.value == TimerState.RESET)
                onNodeWithText("25:00").assertIsDisplayed()
                runOnUiThread {
                    val timer = checkNotNull(manager)
                    timer.start()
                    timer.finish()
                }
                clickIcon("Dismiss completed session")
                check(acknowledged)
                check(activity.data.value.runtime.state == TimerState.RESET)

                onRoot().performMouseInput { moveTo(center + Offset(10f, 10f)) }
                openPage("Settings")
                clickSetting("Timer profile")
                waitUntil("Stopwatch profile option", timeoutMillis = 5000) {
                    onAllNodesWithText("Stopwatch (count-up)").fetchSemanticsNodes().size == 1
                }
                onNodeWithText("Stopwatch (count-up)").activate()
                onNodeWithText("Enable break budget").assertIsDisplayed()
                onNodeWithText("Save").activate()
                waitUntil("The profile selects the same stopwatch", timeoutMillis = 5000) { activity.stopwatchEnabled }
                check(activity.usesBreakBudget)
                repeat(2) { clickIcon("Navigate back") }
                onNodeWithText("00:00").activate()
                check(activity.data.value.runtime.state == TimerState.RUNNING)
                onNodeWithContentDescription("Break budget").assertIsDisplayed()
                dragStopwatch(-1f)
                check(activity.data.value.runtime.state == TimerState.PAUSED)
                check(!activity.canSkip)
                runOnUiThread { activity.switchMode() }
                onNodeWithText("25:00").assertIsDisplayed()
                check(!activity.data.value.label.savedProfile.isCountdown)
                check(activity.data.value.label.profile.isCountdown)
            }
        } finally {

            Locale.setDefault(locale)
            if (previous == null) System.clearProperty("goodtime.dataDir") else System.setProperty("goodtime.dataDir", previous)
            check(profile.toFile().deleteRecursively()) { "Could not clean up $profile" }
        }
    }
}

/** The navigation test must never write to the account's Windows registry. */
private class InMemoryPreferences(
    parent: AbstractPreferences? = null,
    name: String = "",
) : AbstractPreferences(parent, name) {
    private val values = mutableMapOf<String, String>()
    private val children = mutableMapOf<String, InMemoryPreferences>()

    override fun putSpi(key: String, value: String) { values[key] = value }
    override fun getSpi(key: String): String? = values[key]
    override fun removeSpi(key: String) { values.remove(key) }
    override fun removeNodeSpi() { values.clear(); children.clear() }
    override fun keysSpi(): Array<String> = values.keys.toTypedArray()
    override fun childrenNamesSpi(): Array<String> = children.keys.toTypedArray()
    override fun childSpi(name: String): AbstractPreferences = children.getOrPut(name) { InMemoryPreferences(this, name) }
    override fun syncSpi() {}
    override fun flushSpi() {}
}
