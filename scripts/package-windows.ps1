param(
    [switch]$Offline,
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version = '1.0.0'
)

$ErrorActionPreference = 'Stop'

$repository = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $repository
try {
    if (!$env:JAVA_HOME) {
        throw 'Set JAVA_HOME to a JDK 21 installation before packaging Goodtime.'
    }
    $jpackage = Join-Path $env:JAVA_HOME 'bin/jpackage.exe'
    if (!(Test-Path -LiteralPath $jpackage -PathType Leaf)) {
        throw "The configured JDK does not provide jpackage.exe."
    }
    $gradleArguments = @(':desktopApp:stageWindowsApp')
    if ($Offline) { $gradleArguments += @('--offline', '--no-problems-report') }
    & .\gradlew.bat @gradleArguments
    if ($LASTEXITCODE -ne 0) { throw 'Gradle could not prepare the Windows application.' }

    $inputDirectory = Resolve-Path -LiteralPath 'desktopApp/build/windows/input'
    # The ICO stores the existing launcher artwork as a 256-pixel PNG.
    Add-Type -AssemblyName System.Drawing
    $source = [System.Drawing.Image]::FromFile((Resolve-Path -LiteralPath 'desktopApp/src/main/resources/ic_launcher-playstore.png').Path)
    $thumbnail = $source.GetThumbnailImage(256, 256, $null, [IntPtr]::Zero)
    $stream = [System.IO.MemoryStream]::new()
    $iconPath = Join-Path $repository 'desktopApp/build/windows/Goodtime.ico'
    try {
        $thumbnail.Save($stream, [System.Drawing.Imaging.ImageFormat]::Png)
        $png = $stream.ToArray()
        $writer = [System.IO.BinaryWriter]::new([System.IO.File]::Create($iconPath))
        try {
            $writer.Write([uint16]0)
            $writer.Write([uint16]1)
            $writer.Write([uint16]1)
            $writer.Write([uint32]0)
            $writer.Write([uint16]1)
            $writer.Write([uint16]32)
            $writer.Write([uint32]$png.Length)
            $writer.Write([uint32]22)
            $writer.Write($png)
        } finally {
            $writer.Dispose()
        }
    } finally {
        $stream.Dispose()
        $thumbnail.Dispose()
        $source.Dispose()
    }
    $outputDirectory = Join-Path $repository "desktopApp/build/windows/app-$(Get-Date -Format 'yyyyMMdd-HHmmss-fff')"
    # Goodtime's idle heap is small. Serial GC avoids the larger collector
    # overhead, and these free ratios return unused heap more readily.
    # Do not cap the maximum heap: long statistics histories may need it.
    $javaOptions = @(Get-Content -LiteralPath 'gradle/desktop-jvm-options.txt' | Where-Object { $_.Trim() })
    $javaOptionArguments = foreach ($option in $javaOptions) {
        '--java-options'
        $option
    }
    & $jpackage --type app-image --name Goodtime --app-version $Version --dest $outputDirectory --input $inputDirectory.Path --icon $iconPath `
        --jlink-options '--strip-debug --no-man-pages --no-header-files --generate-cds-archive' `
        --main-jar desktopApp.jar --main-class com.apps.adrcotfas.goodtime.desktop.MainKt `
        --add-modules java.desktop,java.sql,java.prefs,java.management,java.logging,jdk.unsupported @javaOptionArguments
    if ($LASTEXITCODE -ne 0) { throw 'jpackage could not create the Goodtime application image.' }
    $launcherConfig = Get-Content -LiteralPath (Join-Path $outputDirectory 'Goodtime/app/Goodtime.cfg')
    foreach ($option in $javaOptions) {
        if ("java-options=$option" -notin $launcherConfig) {
            throw "The packaged launcher is missing JVM option $option."
        }
    }
    & (Join-Path $outputDirectory 'Goodtime/runtime/bin/java.exe') @javaOptions -Xshare:on -version
    if ($LASTEXITCODE -ne 0) { throw 'The bundled Java runtime could not load its startup cache.' }

    Write-Output (Join-Path $outputDirectory 'Goodtime/Goodtime.exe')
} finally {
    Pop-Location
}
