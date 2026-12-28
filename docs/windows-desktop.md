# Goodtime Desktop on Windows

## Install and first launch

Run `Goodtime-Setup-x64.exe` and choose a dedicated installation folder
(default: `%LOCALAPPDATA%\Programs\Goodtime`). Setup installs the launcher,
application files and bundled runtime directly in that folder, displays
installation progress and can create a desktop shortcut. The Start menu
shortcut is always created.

Alternatively, extract `Goodtime-Windows-x64.zip` and run `Goodtime.exe`
inside the extracted `Goodtime` folder. Keep the complete folder together,
including its `app` and `runtime` directories.

Follow the first-run introduction and desktop tutorial. Use a mouse click
for a tap, press and hold for a long press, and drag for a swipe.

Quit Goodtime from the tray before upgrading or uninstalling. To change
an existing installation's location, uninstall it first. Saved timer
settings and session history under `%LOCALAPPDATA%\Goodtime` are separate
from the installation and are retained.

## Timer controls

Click the timer to start, pause or resume. The bottom-left controls include
the app menu, the compact timer toggle and the timer/stopwatch mode switch.

Switching between countdown and stopwatch stops the previous activity.
A standalone stopwatch records completed focus time in Statistics when
you reset it or switch away from stopwatch mode. Pauses do not count as
focus time; sessions use the same whole-minute rounding as countdowns.
To use the focus-to-break ratio and track focus/break
sessions in count-up mode, select a stopwatch profile in **Settings >
Timer profile** and enable its break budget. A break requires at least
one minute of credit.

While a countdown is active, drag from the timer toward an enabled action
and release.

| Gesture | Action |
| --- | --- |
| Drag up | Add a minute to a countdown |
| Drag left or right | Skip to the next session |
| Drag down | Stop and reset |
| Hold the time | Open settings |

In standalone stopwatch mode, drag up to pause/resume and down to reset.

## Notification area and window

Minimizing the window or switching apps keeps the timer running. Closing
the window hides Goodtime in the notification area by default. In
**Settings > App behaviour**, set **When closing the app** to **Quit app**
if you prefer to exit when closing the window. If the notification area
is unavailable, closing the window exits Goodtime.

Find the Goodtime icon in the Windows taskbar notification area or its
overflow menu. Right-click it for timer actions, the compact timer and
**Quit Goodtime**. Left-click the tray icon, or launch Goodtime again from
its desktop or Start menu shortcut, to reopen the existing instance.

Goodtime starts at 1280 by 720 on first launch, limited by the available
display area. It remembers window size, placement and fullscreen state.

Use the compact timer toggle beside the bottom-left menu button to open
or close the always-on-top timer.

| Shortcut while Goodtime has focus | Action |
| --- | --- |
| Ctrl+Space | Start, pause, resume or start the next session |
| Ctrl+Shift+M | Toggle the compact timer |
| F11 | Enter or leave fullscreen in the main window |
| Esc | Leave fullscreen or acknowledge a repeating sound |

Press F11 or turn on **Fullscreen** in **Settings > Display and appearance**
to fill the display without the title bar or taskbar. Leaving fullscreen
restores the previous window placement.

Enable **Immersive mode** to auto-hide the timer controls and pointer after
inactivity. Move the mouse over the timer screen to reveal them.
Display sleep follows Windows power settings.

## Notifications and launch at sign-in

In **Settings > Notifications**, independently enable Windows completion
notifications and completion sounds. Choose separate focus and break sounds
from the presets, or select a local WAV, AIFF or AU file. Goodtime plays
a one-time preview when choosing a sound and uses the Windows system sound
if a selected file becomes unavailable or cannot be played.

**Insistent notification** repeats only the sound. Use **Stop sound**
in the compact timer or tray menu, acknowledge the finished-session sheet,
or press Esc. Either auto-start setting disables repeating audio while
allowing a single completion sound.

In **Settings > App behaviour**, select whether **Start with Windows**
opens Goodtime in the tray, opens its main window or does not start it.
This setting is available when running the packaged executable. Disable
it before moving a portable app image to another folder.

## Session recovery and local data

Room and DataStore save the timer, labels, history and settings under
`%LOCALAPPDATA%\Goodtime`. Windows-specific preferences are stored per user.
On relaunch, Goodtime restores the timer and checks missed deadlines.
Completion alerts are delivered only for recent finishes while the app
is running.

For a quick check, start a countdown, pause it, add a minute and quit.
Relaunch Goodtime and confirm the countdown remains paused with the extra
minute. Resume it, minimize the window, and check Statistics after the
deadline for a single session at its scheduled finish time.
Automatic transitions are suppressed when a countdown is at least
30 minutes overdue.

## Building from source

From the repository root, with JDK 21 set as `JAVA_HOME`:

```powershell
.\gradlew.bat --version
.\gradlew.bat :desktopApp:run
.\gradlew.bat :shared:desktopTest :desktopApp:test
.\scripts\build-windows-release.ps1 -Version 1.0.0
```

See the [release guide](releasing.md) for distribution details.
