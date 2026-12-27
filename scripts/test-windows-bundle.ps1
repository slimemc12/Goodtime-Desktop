param(
    [Parameter(Mandatory)]
    [string]$SetupExe
)

$ErrorActionPreference = 'Stop'
$setup = (Resolve-Path -LiteralPath $SetupExe).Path
$compiler = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$dir = Join-Path $env:TEMP ('goodtime-bundle-test-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $dir | Out-Null
$source = Join-Path $dir 'BundleTest.cs'
$test = Join-Path $dir 'BundleTest.exe'

try {
    @"
using System;
using System.IO;
using System.Reflection;

class BundleTest
{
    static void Main(string[] args)
    {
        var assembly = Assembly.LoadFile(args[0]);
        var bundle = assembly.GetType("WindowsBundle");
        var flags = BindingFlags.Static | BindingFlags.NonPublic;
        string root = Path.Combine(args[1], "isolated custom folder");
        Directory.CreateDirectory(root);

        int updates = 0, last = -1;
        Action<int> progress = p =>
        {
            if (p < last) throw new Exception("Progress decreased.");
            last = p;
            updates++;
        };
        bundle.GetMethod("ExtractPayload", flags).Invoke(null, new object[] { assembly, root, progress });
        if (!File.Exists(Path.Combine(root, "Goodtime.exe"))
            || !Directory.Exists(Path.Combine(root, "app"))
            || !Directory.Exists(Path.Combine(root, "runtime"))
            || !File.Exists(Path.Combine(root, "COPYING.md"))
            || !File.Exists(Path.Combine(root, "Uninstall.exe"))
            || last != 90 || updates < 2) throw new Exception("Extraction/progress failed.");
        string version = assembly.GetName().Version.ToString(3);
        string[] launcherConfig = File.ReadAllLines(Path.Combine(root, "app", "Goodtime.cfg"));
        if (Array.IndexOf(launcherConfig, "java-options=-Djpackage.app-version=" + version) < 0
            || AssemblyName.GetAssemblyName(Path.Combine(root, "Uninstall.exe")).Version != assembly.GetName().Version)
            throw new Exception("Launcher, setup and uninstaller versions do not match.");

        // A user-created file must survive the manifest-based uninstall.
        File.WriteAllText(Path.Combine(root, "keep.txt"), "keep");
        bundle.GetMethod("RemoveInstalledFiles", flags).Invoke(null, new object[] { root });
        if (!File.Exists(Path.Combine(root, "keep.txt"))
            || File.Exists(Path.Combine(root, "Goodtime.exe"))
            || Directory.Exists(Path.Combine(root, "runtime"))) throw new Exception("Removal failed.");

        foreach (string invalid in new[] {
            Path.GetPathRoot(root),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Goodtime"),
            "C:relative"
        })
            Reject(bundle.GetMethod("ValidateRoot", flags), new object[] { invalid });
        Reject(bundle.GetMethod("SafeFile", flags), new object[] { root, "../outside" });

        Console.WriteLine("PASS: flat custom folder, " + updates
            + " progress updates, unrelated file preserved, unsafe paths rejected.");
    }

    static void Reject(MethodInfo method, object[] args)
    {
        try { method.Invoke(null, args); }
        catch (TargetInvocationException e) { if (e.InnerException is IOException) return; throw; }
        throw new Exception("Unsafe path accepted.");
    }
}
"@ | Set-Content -LiteralPath $source -Encoding UTF8
    & $compiler /nologo /target:exe /platform:x64 "/out:$test" $source
    if ($LASTEXITCODE -ne 0) { throw 'Bundle smoke test could not compile.' }
    & $test $setup $dir
    if ($LASTEXITCODE -ne 0) { throw 'Bundle smoke test failed.' }
} finally {
    # The test only creates and removes its own isolated temporary folder.
    $resolved = (Resolve-Path -LiteralPath $dir).Path
    $temp = (Resolve-Path -LiteralPath $env:TEMP).Path.TrimEnd('\') + '\'
    if ($resolved.StartsWith($temp, [StringComparison]::OrdinalIgnoreCase) -and
        (Split-Path -Leaf $resolved) -like 'goodtime-bundle-test-*') {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
