# SPDX-License-Identifier: GPL-3.0-or-later
param(
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version = '1.0.0',
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
try {
    # Test the actual release JVM settings before staging any application files.
    $gradleArguments = @(':shared:desktopTest', ':desktopApp:test')
    if ($Offline) { $gradleArguments += @('--offline', '--no-problems-report') }
    & .\gradlew.bat @gradleArguments | ForEach-Object { Write-Host $_ }
    if ($LASTEXITCODE -ne 0) { throw 'Release tests failed.' }

    $launcher = $null
    & .\scripts\package-windows.ps1 -Version $Version -Offline:$Offline |
        ForEach-Object { Write-Host $_; $launcher = $_ }
    if (!$launcher -or !(Test-Path -LiteralPath $launcher -PathType Leaf)) {
        throw 'Packaged application launcher is missing.'
    }

    $appDir = Split-Path -Parent $launcher
    $releaseDir = Split-Path -Parent $appDir
    Copy-Item -LiteralPath 'COPYING.md' -Destination $appDir
    $zip = Join-Path $releaseDir 'Goodtime-Windows-x64.zip'
    & tar.exe -a -cf $zip -C $releaseDir Goodtime
    if ($LASTEXITCODE -ne 0) { throw 'ZIP creation failed.' }

    $setup = & .\scripts\package-windows-executables.ps1 -PortableZip $zip -Version $Version
    & .\scripts\test-windows-bundle.ps1 -SetupExe $setup | ForEach-Object { Write-Host $_ }

    $checksums = foreach ($artifact in @($zip, $setup)) {
        $hash = Get-FileHash -LiteralPath $artifact -Algorithm SHA256
        "$($hash.Hash.ToLowerInvariant())  $(Split-Path -Leaf $artifact)"
    }
    $checksums | Set-Content -LiteralPath (Join-Path $releaseDir 'SHA256SUMS.txt') -Encoding ascii

    Write-Host "Goodtime Desktop $Version release ready:"
    $checksums | ForEach-Object { Write-Host $_ }
    Write-Output $releaseDir
} finally {
    Pop-Location
}
