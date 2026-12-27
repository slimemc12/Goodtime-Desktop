# Releasing Goodtime Desktop

## Build and verify

Use Windows x64, PowerShell and a JDK 21. Build from the exact source
revision intended for distribution. Choose a numeric major.minor.patch
version (the local build default is 1.0.0).

```powershell
.\scripts\build-windows-release.ps1 -Version 1.0.0
```

This runs the shared and desktop test suites with the same JVM options as
the packaged launcher, stages the runtime, builds the installer and ZIP,
checks their version numbers, verifies the embedded installer payload and
uninstaller by hash, runs an isolated extraction/removal smoke test and
writes `SHA256SUMS.txt`.

Keep the three public distribution files:

- `Goodtime-Setup-x64.exe`
- `Goodtime-Windows-x64.zip`
- `SHA256SUMS.txt`

The separate `Goodtime-Uninstall.exe` and the unpacked app image are build
intermediates. Do not distribute the inner `Goodtime.exe` by itself.

The source tree, wrapper and build scripts must be available for the same
version as the binaries. Keep the upstream credit and GPL license in the
source repository and release ZIP.

## GitHub

The Windows CI workflow runs on pushes to main/master, pull requests,
numeric version tags such as `v1.0.0`, and manual dispatches. It tests and
packages the application and uploads the three distribution files as a
workflow artifact. It does not publish a GitHub Release automatically.

Before publishing, confirm the Git remote belongs to your own desktop
port repository, rather than the upstream mobile repository. Once the
intended source revision is committed and tagged, attach the verified
distribution files to the release for that tag.

## Pre-publication checklist

- [ ] Confirm the release version, repository ownership and matching source tag.
- [ ] All shared and desktop tests pass.
- [ ] Installer/ZIP/uninstaller version and payload checks pass.
- [ ] Confirm the SHA-256 hashes of the release downloads.
- [ ] In a disposable Windows account or VM, install to the default and a
  custom folder; confirm Start menu and optional desktop shortcuts.
- [ ] Launch, upgrade and uninstall a test installation. Confirm that
  settings, labels and session history survive, and startup registration is
  updated or removed as appropriate.
- [ ] Check the timer, tray relaunch, compact timer, completion notification,
  fullscreen and layout at representative Windows versions and display scales.
- [ ] Determine whether code signing is available. Without signing,
  Windows may show an unknown-publisher or reputation warning.
- [ ] Confirm corresponding source and license notices are included.
- [ ] Publish only the verified distribution files for the matching tag.

The local bundle smoke test does not write to the real user's registry,
shortcuts or application data and does not substitute for the full
install/upgrade/uninstall check in a disposable account or VM.
