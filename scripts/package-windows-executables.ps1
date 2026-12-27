param(
    [Parameter(Mandatory)]
    [string]$PortableZip,
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version = '1.0.0'
)

$ErrorActionPreference = 'Stop'
$zip = (Resolve-Path -LiteralPath $PortableZip).Path
$output = Split-Path -Parent $zip
$icon = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../desktopApp/build/windows/Goodtime.ico')).Path
$compiler = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$source = Join-Path $PSScriptRoot 'WindowsBundle.cs'
$uninstaller = Join-Path $output 'Goodtime-Uninstall.exe'
$installer = Join-Path $output 'Goodtime-Setup-x64.exe'
$versionSource = Join-Path $env:TEMP ('goodtime-version-' + [guid]::NewGuid().ToString('N') + '.cs')

@"
using System.Reflection;
[assembly: AssemblyTitle("Goodtime Desktop")]
[assembly: AssemblyProduct("Goodtime Desktop")]
[assembly: AssemblyVersion("$Version.0")]
[assembly: AssemblyFileVersion("$Version.0")]
[assembly: AssemblyInformationalVersion("$Version")]
"@ | Set-Content -LiteralPath $versionSource -Encoding UTF8

function Build-Bundle {
    param([string[]]$Options)
    & $compiler /nologo /target:winexe /platform:x64 /optimize+ "/win32icon:$icon" `
        /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll @Options $source $versionSource
    if ($LASTEXITCODE -ne 0) { throw 'Windows bundle compilation failed.' }
}

try {
    Build-Bundle -Options @('/define:UNINSTALL', "/out:$uninstaller")
    Build-Bundle -Options @("/out:$installer", "/resource:$zip,Goodtime.zip", "/resource:$uninstaller,Uninstall.exe")

    $assembly = [Reflection.Assembly]::LoadFile($installer)
    $payload = $assembly.GetManifestResourceStream('Goodtime.zip')
    $embeddedUninstaller = $assembly.GetManifestResourceStream('Uninstall.exe')
    try {
        if ($null -eq $payload -or $payload.Length -ne (Get-Item -LiteralPath $zip).Length) {
            throw "Missing or incomplete ZIP payload in $installer"
        }
        if ((Get-FileHash -InputStream $payload).Hash -ne (Get-FileHash -LiteralPath $zip).Hash) {
            throw "ZIP payload differs in $installer"
        }
        if ($null -eq $embeddedUninstaller -or
            (Get-FileHash -InputStream $embeddedUninstaller).Hash -ne (Get-FileHash -LiteralPath $uninstaller).Hash) {
            throw 'Missing or mismatched uninstaller in setup.'
        }
    } finally {
        if ($null -ne $payload) { $payload.Dispose() }
        if ($null -ne $embeddedUninstaller) { $embeddedUninstaller.Dispose() }
    }
    Write-Output $installer
} finally {
    Remove-Item -LiteralPath $versionSource -Force
}
