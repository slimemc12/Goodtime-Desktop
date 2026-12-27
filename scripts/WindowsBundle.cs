// SPDX-License-Identifier: GPL-3.0-or-later
using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Windows.Forms;
using Microsoft.Win32;

static class WindowsBundle
{
    static readonly string Local = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
    static readonly string DefaultRoot = Path.Combine(Local, "Programs", "Goodtime");
    static readonly string UserData = Path.Combine(Local, "Goodtime");
    static readonly string StartShortcut = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "Goodtime.lnk");
    static readonly string DesktopShortcut = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Goodtime.lnk");
    const string Registration = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\Goodtime";
    const string Startup = @"Software\Microsoft\Windows\CurrentVersion\Run";
    const string Manifest = ".goodtime-install-files";

    [STAThread]
    static void Main(string[] args)
    {
        Application.EnableVisualStyles();
        Application.SetCompatibleTextRenderingDefault(false);
        try
        {
#if UNINSTALL
            if (args.Length == 3 && args[0] == "--remove")
            {
                string root = ValidateRoot(args[2]);
                try
                {
                    using (var original = Process.GetProcessById(int.Parse(args[1]))) original.WaitForExit();
                }
                catch (ArgumentException) { }
                EnsureAppClosed();
                string launcher = Path.Combine(root, "Goodtime.exe");
                RemoveInstalledFiles(root);
                if (SamePath(RegisteredRoot(), root))
                {
                    RemoveShortcut(StartShortcut, launcher);
                    RemoveShortcut(DesktopShortcut, launcher);
                    UpdateStartup(launcher, null);
                    Registry.CurrentUser.DeleteSubKeyTree(Registration, false);
                }
                MessageBox.Show("Goodtime was removed. Your settings and session history are still saved.", "Goodtime");
                return;
            }
            string installRoot = ValidateRoot(Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location));
            if (!File.Exists(Path.Combine(installRoot, Manifest))) throw new IOException("Goodtime installation manifest is missing.");
            if (MessageBox.Show("Remove Goodtime from this account?", "Goodtime", MessageBoxButtons.YesNo) != DialogResult.Yes) return;
            EnsureAppClosed();
            string copy = Path.Combine(Path.GetTempPath(), "GoodtimeUninstall-" + Guid.NewGuid().ToString("N") + ".exe");
            File.Copy(Assembly.GetExecutingAssembly().Location, copy);
            Process.Start(copy, "--remove " + Process.GetCurrentProcess().Id + " \"" + installRoot + "\"");
#else
            using (var form = new SetupForm())
            {
                if (form.ShowDialog() == DialogResult.OK)
                {
                    string launcher = Path.Combine(form.InstallRoot, "Goodtime.exe");
                    Process.Start(new ProcessStartInfo(launcher) { WorkingDirectory = form.InstallRoot });
                }
            }
#endif
        }
        catch (Exception e)
        {
            MessageBox.Show(e.Message, "Goodtime", MessageBoxButtons.OK, MessageBoxIcon.Error);
            Environment.ExitCode = 1;
        }
    }

    static bool SamePath(string a, string b)
    {
        return !String.IsNullOrEmpty(a) && !String.IsNullOrEmpty(b)
            && String.Equals(Path.GetFullPath(a).TrimEnd('\\'), Path.GetFullPath(b).TrimEnd('\\'), StringComparison.OrdinalIgnoreCase);
    }

    static bool IsInside(string root, string path)
    {
        return Path.GetFullPath(path).StartsWith(Path.GetFullPath(root).TrimEnd('\\') + "\\", StringComparison.OrdinalIgnoreCase);
    }

    static string ValidateRoot(string path)
    {
        if (String.IsNullOrWhiteSpace(path) || path.Length < 3 || path[1] != ':' || (path[2] != '\\' && path[2] != '/'))
            throw new IOException("Choose a full local installation folder.");
        string full = Path.GetFullPath(path);
        if (SamePath(full, Path.GetPathRoot(full))) throw new IOException("Choose a dedicated folder, not a drive root.");
        string root = full.TrimEnd('\\');
        if (SamePath(root, UserData)
            || IsInside(root, UserData) || IsInside(UserData, root))
            throw new IOException("Choose a dedicated installation folder, separate from Goodtime's saved data.");
        for (var dir = new DirectoryInfo(root); dir != null; dir = dir.Parent)
            if (dir.Exists && (dir.Attributes & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Choose a folder without symbolic links or junctions.");
        return root;
    }

    static string SafeFile(string root, string relative)
    {
        if (String.IsNullOrWhiteSpace(relative) || Path.IsPathRooted(relative) || relative.Contains(":"))
            throw new IOException("Invalid installation file path.");
        string file = Path.GetFullPath(Path.Combine(root, relative));
        if (!IsInside(root, file)) throw new IOException("Installation file is outside the selected folder.");
        for (string current = file; !SamePath(current, root); current = Path.GetDirectoryName(current))
            if ((File.Exists(current) || Directory.Exists(current)) && (File.GetAttributes(current) & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Installation file points to a symbolic link or junction.");
        return file;
    }

    static string RegisteredRoot()
    {
        using (var key = Registry.CurrentUser.OpenSubKey(Registration))
            return key == null ? null : key.GetValue("InstallLocation") as string;
    }

    static string RegisteredLauncher()
    {
        using (var key = Registry.CurrentUser.OpenSubKey(Registration))
            return key == null ? null : key.GetValue("DisplayIcon") as string;
    }

    static void EnsureAppClosed()
    {
        var processes = Process.GetProcessesByName("Goodtime");
        try
        {
            if (processes.Length != 0)
                throw new IOException("Goodtime is running. Choose Quit Goodtime from the notification area before continuing.");
        }
        finally { foreach (var process in processes) process.Dispose(); }
    }

    static void CreateShortcut(string location, string launcher)
    {
        dynamic shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
        dynamic shortcut = shell.CreateShortcut(location);
        shortcut.TargetPath = launcher;
        shortcut.WorkingDirectory = Path.GetDirectoryName(launcher);
        shortcut.Save();
    }

    static void RemoveShortcut(string location, string launcher)
    {
        if (!File.Exists(location)) return;
        dynamic shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
        dynamic shortcut = shell.CreateShortcut(location);
        if (SamePath((string)shortcut.TargetPath, launcher)) File.Delete(location);
    }

    static void UpdateStartup(string oldLauncher, string newLauncher)
    {
        if (String.IsNullOrEmpty(oldLauncher)) return;
        using (var key = Registry.CurrentUser.OpenSubKey(Startup, true))
        {
            if (key == null) return;
            string value = key.GetValue("Goodtime") as string;
            string command = "\"" + oldLauncher + "\"";
            if (!String.Equals(value, command, StringComparison.OrdinalIgnoreCase)
                && !String.Equals(value, command + " --tray", StringComparison.OrdinalIgnoreCase)) return;
            if (newLauncher == null) key.DeleteValue("Goodtime", false);
            else key.SetValue("Goodtime", "\"" + newLauncher + "\"" + (value.EndsWith(" --tray") ? " --tray" : ""));
        }
    }

    static void RemoveInstalledFiles(string root)
    {
        string manifest = SafeFile(root, Manifest);
        if (!File.Exists(manifest)) throw new IOException("Goodtime installation manifest is missing.");
        var files = File.ReadAllLines(manifest).Select(relative => SafeFile(root, relative)).ToArray();
        foreach (string file in files)
        {
            if (File.Exists(file))
            {
                File.SetAttributes(file, FileAttributes.Normal);
                File.Delete(file);
            }
        }
        File.Delete(manifest);
        // Delete only empty directories, never user files in a custom destination.
        foreach (string file in files.OrderByDescending(f => f.Length))
            for (string dir = Path.GetDirectoryName(file); IsInside(root, dir); dir = Path.GetDirectoryName(dir))
                if (Directory.Exists(dir) && !Directory.EnumerateFileSystemEntries(dir).Any()) Directory.Delete(dir);
        if (!Directory.EnumerateFileSystemEntries(root).Any()) Directory.Delete(root);
    }

#if !UNINSTALL
    static void ExtractPayload(Assembly assembly, string staging, Action<int> progress)
    {
        using (var stream = assembly.GetManifestResourceStream("Goodtime.zip"))
        using (var zip = new ZipArchive(stream, ZipArchiveMode.Read))
        {
            long total = zip.Entries.Sum(entry => entry.Length), copied = 0;
            int last = -1;
            var buffer = new byte[128 * 1024];
            var files = new System.Collections.Generic.List<string>();
            foreach (var entry in zip.Entries)
            {
                string name = entry.FullName.Replace('\\', '/');
                if (!name.StartsWith("Goodtime/", StringComparison.Ordinal))
                    throw new IOException("Unexpected ZIP layout.");
                string relative = name.Substring("Goodtime/".Length);
                if (relative.Length == 0) continue;
                string target = SafeFile(staging, relative);
                if (name.EndsWith("/")) { Directory.CreateDirectory(target); continue; }
                Directory.CreateDirectory(Path.GetDirectoryName(target));
                using (var input = entry.Open())
                using (var output = new FileStream(target, FileMode.CreateNew))
                {
                    int count;
                    while ((count = input.Read(buffer, 0, buffer.Length)) > 0)
                    {
                        output.Write(buffer, 0, count);
                        copied += count;
                        int pct = total == 0 ? 90 : (int)(copied * 90 / total);
                        if (pct != last) { progress(pct); last = pct; }
                    }
                }
                files.Add(relative);
            }
            using (var input = assembly.GetManifestResourceStream("Uninstall.exe"))
            using (var output = File.Create(Path.Combine(staging, "Uninstall.exe"))) input.CopyTo(output);
            files.Add("Uninstall.exe");
            File.WriteAllLines(Path.Combine(staging, Manifest), files);
            if (!File.Exists(Path.Combine(staging, "Goodtime.exe"))
                || !Directory.Exists(Path.Combine(staging, "app"))
                || !Directory.Exists(Path.Combine(staging, "runtime"))) throw new IOException("Incomplete application package.");
        }
    }

    static string Install(string root, bool desktop, Action<int> progress)
    {
        root = ValidateRoot(root);
        EnsureAppClosed();
        string previousRoot = RegisteredRoot(), previousLauncher = RegisteredLauncher();
        if (!String.IsNullOrEmpty(previousRoot) && Directory.Exists(previousRoot) && !SamePath(previousRoot, root))
            throw new IOException("Uninstall the existing Goodtime installation before changing its location. Your saved data will be retained.");
        bool existing = Directory.Exists(root) && Directory.EnumerateFileSystemEntries(root).Any();
        bool flat = existing && File.Exists(Path.Combine(root, Manifest)) && File.Exists(Path.Combine(root, "Goodtime.exe"));
        bool legacy = existing && SamePath(previousRoot, root) && !String.IsNullOrEmpty(previousLauncher)
            && IsInside(root, previousLauncher) && File.Exists(previousLauncher);
        if (existing && !flat && !legacy) throw new IOException("Choose a new or empty folder, or the existing Goodtime installation.");

        string parent = Path.GetDirectoryName(root);
        Directory.CreateDirectory(parent);
        string staging = Path.Combine(parent, ".Goodtime-stage-" + Guid.NewGuid().ToString("N"));
        string backup = Path.Combine(parent, "Goodtime-previous-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(staging);
        bool moved = false;
        try
        {
            ExtractPayload(Assembly.GetExecutingAssembly(), staging, progress);
            EnsureAppClosed();
            if (Directory.Exists(root)) { Directory.Move(root, backup); moved = true; }
            try { Directory.Move(staging, root); }
            catch { if (moved) Directory.Move(backup, root); throw; }
            progress(94);
            string launcher = Path.Combine(root, "Goodtime.exe");
            CreateShortcut(StartShortcut, launcher);
            if (desktop) CreateShortcut(DesktopShortcut, launcher);
            else if (!String.IsNullOrEmpty(previousLauncher)) RemoveShortcut(DesktopShortcut, previousLauncher);
            UpdateStartup(previousLauncher, launcher);
            using (var key = Registry.CurrentUser.CreateSubKey(Registration))
            {
                key.SetValue("DisplayName", "Goodtime");
                key.SetValue("DisplayVersion", Assembly.GetExecutingAssembly().GetName().Version.ToString(3));
                key.SetValue("DisplayIcon", launcher);
                key.SetValue("InstallLocation", root);
                key.SetValue("UninstallString", "\"" + Path.Combine(root, "Uninstall.exe") + "\"");
                key.SetValue("NoModify", 1);
                key.SetValue("NoRepair", 1);
            }
            if (moved)
            {
                // Keep legacy installations intact; for new-format upgrades remove only manifest-owned files.
                try
                {
                    if (flat) RemoveInstalledFiles(backup);
                    else if (!existing) Directory.Delete(backup);
                    else if (legacy)
                    {
                        foreach (string directory in Directory.GetDirectories(backup))
                        {
                            Guid id;
                            string oldUninstaller = Path.Combine(directory, "Uninstall.exe");
                            if (Guid.TryParseExact(Path.GetFileName(directory), "N", out id) && File.Exists(oldUninstaller)
                                && (File.GetAttributes(directory) & FileAttributes.ReparsePoint) == 0)
                                File.Move(oldUninstaller, oldUninstaller + ".disabled");
                        }
                    }
                }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
            progress(100);
            return Directory.Exists(backup) ? "Previous files were retained at:\r\n" + backup : null;
        }
        finally
        {
            // staging was created by this setup next to the verified destination.
            if (Directory.Exists(staging)) Directory.Delete(staging, true);
        }
    }

    sealed class SetupForm : Form
    {
        readonly TextBox location = new TextBox();
        readonly CheckBox desktop = new CheckBox { Text = "Create a desktop shortcut", Checked = true, AutoSize = true };
        readonly ProgressBar progress = new ProgressBar { Minimum = 0, Maximum = 100 };
        readonly Label status = new Label { AutoSize = true, Text = "Choose where to install Goodtime." };
        readonly Button browse = new Button { Text = "Browse..." };
        readonly Button install = new Button { Text = "Install" };
        readonly Button cancel = new Button { Text = "Cancel" };
        bool busy;
        public string InstallRoot { get; private set; }

        public SetupForm()
        {
            Text = "Goodtime Setup";
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            MinimizeBox = false;
            AutoScaleMode = AutoScaleMode.Font;
            ClientSize = new System.Drawing.Size(500, 200);
            location.Text = RegisteredRoot() ?? DefaultRoot;
            status.SetBounds(16, 16, 468, 24);
            location.SetBounds(16, 48, 372, 25);
            browse.SetBounds(396, 47, 88, 28);
            desktop.SetBounds(16, 84, 468, 24);
            progress.SetBounds(16, 116, 468, 20);
            install.SetBounds(298, 157, 88, 28);
            cancel.SetBounds(396, 157, 88, 28);
            Controls.AddRange(new Control[] { status, location, browse, desktop, progress, install, cancel });
            AcceptButton = install;
            CancelButton = cancel;
            cancel.DialogResult = DialogResult.Cancel;
            browse.Click += delegate
            {
                using (var picker = new FolderBrowserDialog { Description = "Choose the Goodtime installation folder", SelectedPath = location.Text })
                    if (picker.ShowDialog(this) == DialogResult.OK) location.Text = picker.SelectedPath;
            };
            install.Click += delegate { BeginInstall(); };
            FormClosing += delegate(object sender, FormClosingEventArgs e) { if (busy) e.Cancel = true; };
        }

        void BeginInstall()
        {
            try { InstallRoot = ValidateRoot(location.Text); }
            catch (Exception e) { MessageBox.Show(this, e.Message, Text); return; }
            bool createDesktop = desktop.Checked;
            busy = true;
            location.Enabled = browse.Enabled = desktop.Enabled = install.Enabled = cancel.Enabled = false;
            status.Text = "Installing Goodtime...";
            progress.Value = 0;
            var worker = new BackgroundWorker { WorkerReportsProgress = true };
            worker.DoWork += delegate(object sender, DoWorkEventArgs e)
            {
                e.Result = Install(InstallRoot, createDesktop, p => worker.ReportProgress(p));
            };
            worker.ProgressChanged += delegate(object sender, ProgressChangedEventArgs e) { progress.Value = e.ProgressPercentage; };
            worker.RunWorkerCompleted += delegate(object sender, RunWorkerCompletedEventArgs e)
            {
                busy = false;
                worker.Dispose();
                if (e.Error != null)
                {
                    status.Text = "Installation could not finish.";
                    location.Enabled = browse.Enabled = desktop.Enabled = install.Enabled = cancel.Enabled = true;
                    MessageBox.Show(this, e.Error.Message, Text, MessageBoxButtons.OK, MessageBoxIcon.Error);
                    return;
                }
                progress.Value = 100;
                status.Text = "Installation complete.";
                string note = e.Result as string;
                MessageBox.Show(this, "Goodtime is installed." + (note == null ? "" : "\r\n\r\n" + note), Text);
                DialogResult = DialogResult.OK;
                Close();
            };
            worker.RunWorkerAsync();
        }
    }
#endif
}
