# Goodtime Desktop

![Platform](https://img.shields.io/badge/platform-Windows%20x64-0078D4?logo=windows)
![Status](https://img.shields.io/badge/status-release-brightgreen)
![License](https://img.shields.io/badge/license-GPL--3.0--or--later-blue)

**Stay focused. Take meaningful breaks. Make time for what matters.**

A minimalist productivity timer and unofficial Windows desktop port of
[Goodtime](https://goodtime.tools/), built with Kotlin and Compose Desktop.
It brings the original project's distraction-free approach to focus sessions
and breaks to Windows.

## Download

[![Download for Windows](https://img.shields.io/badge/Download%20for%20Windows-0078D4?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/slimemc12/Goodtime-Desktop/releases/latest/download/Goodtime-Setup-x64.exe)
[![Found bugs?](https://img.shields.io/badge/Found%20bugs%3F-DA3633?style=for-the-badge&logo=github&logoColor=white)](https://github.com/slimemc12/Goodtime-Desktop/issues)

See [GitHub Releases](https://github.com/slimemc12/Goodtime-Desktop/releases)
for the Windows installer, ZIP and release notes.

## Features

- Pomodoro countdowns with customizable work, break and long-break profiles
- Stopwatch mode with focus time recorded in statistics, and an optional focus-to-break time budget
- Labels, session history, calendar heatmaps and productivity statistics
- Windows notification-area controls and an always-on-top compact timer
- Fullscreen and immersive modes
- Customizable completion sounds, Windows notifications and launch-at-sign-in
- Local data storage and recovery of interrupted timer sessions

## Installation

Goodtime Desktop targets Windows x64 and includes its own Java runtime.
You do not need to install Java separately.

Choose one of the distribution files from the Releases page:

| File | Description |
| --- | --- |
| `Goodtime-Setup-x64.exe` | Per-user installer with a customizable location, Start menu entry and optional desktop shortcut. |
| `Goodtime-Windows-x64.zip` | Extract the entire `Goodtime` folder, then run `Goodtime.exe` from inside it. |
| `SHA256SUMS.txt` | SHA-256 checksums for verifying the downloads. |

The default installation location is `%LOCALAPPDATA%\Programs\Goodtime`.
The ZIP is portable as an application image, but it uses the same local
user profile as the installed app.

The installer is not code-signed, so Windows may show an unknown-publisher
or SmartScreen warning. Verify the SHA-256 checksum against `SHA256SUMS.txt`
before running a download.

Quit Goodtime from the notification area before upgrading or uninstalling.
Settings and session history are stored separately under
`%LOCALAPPDATA%\Goodtime` (Windows-specific preferences are per user).

See the [Windows user guide](docs/windows-desktop.md) for timer controls,
notifications and keyboard shortcuts.

## Feedback & contributing

- [Report a bug or suggest a feature](https://github.com/slimemc12/Goodtime-Desktop/issues).
- Include your Windows version, Goodtime Desktop version and steps to reproduce the issue.
- Contributions and pull requests are welcome.

## Build from source

Install a JDK 21 and use PowerShell from the repository root with
`JAVA_HOME` set to the JDK installation.

```powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :shared:desktopTest :desktopApp:test
```

To build and test both Windows distribution files:

```powershell
.\scripts\build-windows-release.ps1 -Version 1.0.1
```

The script builds the app image, verifies the bundled runtime and installer,
and prints the release directory containing the installer, ZIP and checksums.
Use `-Offline` only when dependencies are already cached.

See [Releasing Goodtime Desktop](docs/releasing.md) for the CI workflow,
artifact verification and the release checklist.

## License and credits

Goodtime Desktop is an independently maintained, unofficial Windows port
of **Goodtime Productivity** by [Adrian Cotfas](https://github.com/adrcotfas)
and its contributors. Full credit for the original concept and design goes
to the upstream project. The original mobile applications remain in the
[upstream Goodtime repository](https://github.com/adrcotfas/goodtime).

The port is distributed under the GNU General Public License, version 3
or later, as described in the source headers and [COPYING.md](COPYING.md).
The bundled Java runtime and libraries retain their respective licenses.

## AI use disclosure

Goodtime Desktop was developed with the assistance of AI tools. This
disclosure applies to the desktop port, not the original Goodtime mobile app.
