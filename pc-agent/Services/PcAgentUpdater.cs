using System.Diagnostics;
using System.IO.Compression;
using System.Net.Http.Headers;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace FramePad.PcAgent.Services;

public sealed class UpdaterSettings
{
    public bool AutoCheck { get; set; } = true;
    public bool AutoApply { get; set; } = false;
    public int CheckIntervalHours { get; set; } = 12;
}

public sealed record PcAgentReleaseInfo(
    string TagName,
    string VersionName,
    string ReleaseNotes,
    string AssetName,
    string AssetUrl,
    long AssetSizeBytes,
    string ChecksumsUrl,
    bool IsZip,
    bool HasNewerVersion
);

internal sealed class GitHubReleaseDto
{
    [JsonPropertyName("tag_name")]
    public string TagName { get; set; } = "";
    [JsonPropertyName("body")]
    public string Body { get; set; } = "";
    [JsonPropertyName("assets")]
    public List<GitHubAssetDto> Assets { get; set; } = new();
}

internal sealed class GitHubAssetDto
{
    [JsonPropertyName("name")]
    public string Name { get; set; } = "";
    [JsonPropertyName("size")]
    public long Size { get; set; }
    [JsonPropertyName("browser_download_url")]
    public string DownloadUrl { get; set; } = "";
}

public static class PcAgentUpdater
{
    private const string RepoLatestUrl = "https://api.github.com/repos/ahoududu/framepad/releases/latest";
    private static readonly HttpClient Http = CreateHttpClient();
    private static readonly JsonSerializerOptions JsonOpts = new() { PropertyNameCaseInsensitive = true, WriteIndented = true };

    public static string CurrentVersion
    {
        get
        {
            var asm = Assembly.GetExecutingAssembly();
            var info = asm.GetCustomAttribute<AssemblyInformationalVersionAttribute>()?.InformationalVersion;
            if (!string.IsNullOrWhiteSpace(info))
            {
                return info.Split('+')[0].Trim().TrimStart('v', 'V');
            }
            var v = asm.GetName().Version;
            return v != null ? $"{v.Major}.{v.Minor}.{v.Build}" : "0.5.10";
        }
    }

    private static string StateDir => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "FramePad");

    private static string SettingsPath => Path.Combine(StateDir, "updater.json");
    private static string UpdatesDir => Path.Combine(StateDir, "updates");

    private static HttpClient CreateHttpClient()
    {
        var c = new HttpClient { Timeout = TimeSpan.FromSeconds(45) };
        c.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("FramePad-PcAgent", CurrentVersion));
        c.DefaultRequestHeaders.Accept.Add(new MediaTypeWithQualityHeaderValue("application/vnd.github+json"));
        return c;
    }

    public static UpdaterSettings LoadSettings()
    {
        try
        {
            if (File.Exists(SettingsPath))
            {
                var loaded = JsonSerializer.Deserialize<UpdaterSettings>(File.ReadAllText(SettingsPath, Encoding.UTF8), JsonOpts);
                if (loaded != null)
                {
                    loaded.CheckIntervalHours = Math.Clamp(loaded.CheckIntervalHours, 1, 168);
                    return loaded;
                }
            }
        }
        catch { }
        return new UpdaterSettings();
    }

    public static void SaveSettings(UpdaterSettings settings)
    {
        try
        {
            Directory.CreateDirectory(StateDir);
            settings.CheckIntervalHours = Math.Clamp(settings.CheckIntervalHours, 1, 168);
            File.WriteAllText(SettingsPath, JsonSerializer.Serialize(settings, JsonOpts), Encoding.UTF8);
        }
        catch { }
    }

    public static int CompareSemVer(string a, string b)
    {
        static int[] Parse(string s)
        {
            var clean = (s ?? "").Trim().TrimStart('v', 'V').Split('-', 2)[0];
            var parts = clean.Split('.', StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length == 0) return [0];
            return parts.Select(p =>
            {
                var digits = new string(p.TakeWhile(char.IsDigit).ToArray());
                return int.TryParse(digits, out var n) ? n : 0;
            }).ToArray();
        }

        var pa = Parse(a);
        var pb = Parse(b);
        var len = Math.Max(pa.Length, pb.Length);
        for (var i = 0; i < len; i++)
        {
            var va = i < pa.Length ? pa[i] : 0;
            var vb = i < pb.Length ? pb[i] : 0;
            if (va != vb) return va > vb ? 1 : -1;
        }
        return 0;
    }

    public static async Task<PcAgentReleaseInfo> CheckLatestReleaseAsync(CancellationToken ct = default)
    {
        using var resp = await Http.GetAsync(RepoLatestUrl, ct);
        resp.EnsureSuccessStatusCode();
        var body = await resp.Content.ReadAsStringAsync(ct);
        var dto = JsonSerializer.Deserialize<GitHubReleaseDto>(body, JsonOpts)
            ?? throw new InvalidOperationException("GitHub API 返回格式无效");

        var remoteVer = dto.TagName.Trim().TrimStart('v', 'V');
        var zipAsset = dto.Assets.FirstOrDefault(a =>
            a.Name.Contains("pc-agent-win-x64", StringComparison.OrdinalIgnoreCase) &&
            a.Name.EndsWith(".zip", StringComparison.OrdinalIgnoreCase));
        var setupAsset = dto.Assets.FirstOrDefault(a =>
            a.Name.Contains("pc-agent-win-x64", StringComparison.OrdinalIgnoreCase) &&
            a.Name.EndsWith(".exe", StringComparison.OrdinalIgnoreCase));
        var chosen = zipAsset ?? setupAsset
            ?? throw new InvalidOperationException("当前 Release 未包含 pc-agent-win-x64 更新包");
        var sumAsset = dto.Assets.FirstOrDefault(a =>
            a.Name.Contains("sha256sums", StringComparison.OrdinalIgnoreCase));

        return new PcAgentReleaseInfo(
            TagName: dto.TagName,
            VersionName: remoteVer,
            ReleaseNotes: dto.Body ?? "",
            AssetName: chosen.Name,
            AssetUrl: chosen.DownloadUrl,
            AssetSizeBytes: chosen.Size,
            ChecksumsUrl: sumAsset?.DownloadUrl ?? "",
            IsZip: zipAsset != null,
            HasNewerVersion: CompareSemVer(remoteVer, CurrentVersion) > 0
        );
    }

    public static async Task DownloadVerifyAndLaunchUpdateAsync(
        PcAgentReleaseInfo release,
        string[] originalArgs,
        CancellationToken ct = default)
    {
        if (!release.AssetUrl.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException("拒绝非 HTTPS 下载地址");
        if (string.IsNullOrWhiteSpace(release.ChecksumsUrl) || !release.ChecksumsUrl.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException("Release 缺少 SHA256SUMS.txt，出于安全考虑拒绝自动更新");

        Directory.CreateDirectory(UpdatesDir);
        var pkgPath = Path.Combine(UpdatesDir, release.AssetName);
        var tmpPath = pkgPath + ".tmp";

        try
        {
            using (var resp = await Http.GetAsync(release.AssetUrl, HttpCompletionOption.ResponseHeadersRead, ct))
            {
                resp.EnsureSuccessStatusCode();
                await using var input = await resp.Content.ReadAsStreamAsync(ct);
                await using var output = new FileStream(tmpPath, FileMode.Create, FileAccess.Write, FileShare.None);
                await input.CopyToAsync(output, ct);
            }
            if (File.Exists(pkgPath)) File.Delete(pkgPath);
            File.Move(tmpPath, pkgPath);
        }
        catch
        {
            try { if (File.Exists(tmpPath)) File.Delete(tmpPath); } catch { }
            throw;
        }

        // Strict fail-closed SHA256 verification
        var sumsText = await Http.GetStringAsync(release.ChecksumsUrl, ct);
        var expected = ParseExpectedSha256(sumsText, release.AssetName);
        if (string.IsNullOrEmpty(expected))
        {
            try { File.Delete(pkgPath); } catch { }
            throw new InvalidOperationException($"SHA256SUMS.txt 中未找到 {release.AssetName} 的校验值");
        }
        var actual = ComputeSha256Hex(pkgPath);
        if (!string.Equals(actual, expected, StringComparison.OrdinalIgnoreCase))
        {
            try { File.Delete(pkgPath); } catch { }
            throw new InvalidOperationException($"SHA256 校验失败（期望 {expected[..12]} / 实际 {actual[..12]}）");
        }

        if (release.IsZip)
        {
            LaunchSelfSwapFromZip(pkgPath, originalArgs);
        }
        else
        {
            // Fallback: silent Inno Setup upgrade
            var psi = new ProcessStartInfo
            {
                FileName = pkgPath,
                Arguments = "/SILENT /CLOSEAPPLICATIONS /RESTARTAPPLICATIONS",
                UseShellExecute = true,
            };
            Process.Start(psi);
        }
    }

    private static void LaunchSelfSwapFromZip(string zipPath, string[] originalArgs)
    {
        var currentExe = Environment.ProcessPath
            ?? throw new InvalidOperationException("无法确定当前 EXE 路径");
        var extractDir = Path.Combine(UpdatesDir, "staging");
        if (Directory.Exists(extractDir)) Directory.Delete(extractDir, recursive: true);
        Directory.CreateDirectory(extractDir);

        string? newExePath = null;
        using (var archive = ZipFile.OpenRead(zipPath))
        {
            var entry = archive.Entries.FirstOrDefault(e =>
                e.Name.Equals("FramePad.PcAgent.exe", StringComparison.OrdinalIgnoreCase));
            if (entry == null)
                throw new InvalidOperationException("压缩包中未找到 FramePad.PcAgent.exe");
            newExePath = Path.Combine(extractDir, "FramePad.PcAgent.exe");
            entry.ExtractToFile(newExePath, overwrite: true);
        }

        // Basic PE header sanity check ("MZ")
        using (var fs = File.OpenRead(newExePath))
        {
            var magic = new byte[2];
            if (fs.Read(magic, 0, 2) != 2 || magic[0] != 0x4D || magic[1] != 0x5A)
                throw new InvalidOperationException("新可执行文件无效（MZ 头部校验失败）");
        }

        var pid = Environment.ProcessId;
        var argsJoined = string.Join(" ", originalArgs.Select(a => $"\"{a.Replace("\"", "\\\"")}\""));
        var scriptPath = Path.Combine(UpdatesDir, "apply-update.ps1");
        var escapedCurrent = currentExe.Replace("'", "''");
        var escapedNew = newExePath.Replace("'", "''");
        var escapedZip = zipPath.Replace("'", "''");
        var escapedDir = extractDir.Replace("'", "''");
        var escapedArgs = argsJoined.Replace("'", "''");

        var script = $$"""
            $ErrorActionPreference = 'Stop'
            $target = '{{escapedCurrent}}'
            $source = '{{escapedNew}}'
            $bak = "$target.bak"
            for ($i = 0; $i -lt 30; $i++) {
              if (-not (Get-Process -Id {{pid}} -ErrorAction SilentlyContinue)) { break }
              Start-Sleep -Milliseconds 500
            }
            try {
              if (Test-Path $target) { Copy-Item -Path $target -Destination $bak -Force }
              Copy-Item -Path $source -Destination $target -Force
            } catch {
              if (Test-Path $bak) { Copy-Item -Path $bak -Destination $target -Force -ErrorAction SilentlyContinue }
              throw
            }
            $argStr = '{{escapedArgs}}'
            if ([string]::IsNullOrWhiteSpace($argStr)) {
              Start-Process -FilePath $target
            } else {
              Start-Process -FilePath $target -ArgumentList $argStr
            }
            Start-Sleep -Seconds 1
            Remove-Item -Path '{{escapedZip}}' -Force -ErrorAction SilentlyContinue
            Remove-Item -Path '{{escapedDir}}' -Recurse -Force -ErrorAction SilentlyContinue
            Remove-Item -Path $MyInvocation.MyCommand.Path -Force -ErrorAction SilentlyContinue
            """;
        File.WriteAllText(scriptPath, script, Encoding.UTF8);

        var needsElevation = !CanWriteToDirectory(Path.GetDirectoryName(currentExe)!);
        var psi = new ProcessStartInfo
        {
            FileName = "powershell.exe",
            Arguments = $"-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File \"{scriptPath}\"",
            UseShellExecute = needsElevation,
            CreateNoWindow = !needsElevation,
            WindowStyle = ProcessWindowStyle.Hidden,
        };
        if (needsElevation) psi.Verb = "runas";
        Process.Start(psi);
    }

    private static bool CanWriteToDirectory(string dir)
    {
        try
        {
            var probe = Path.Combine(dir, $".fp_write_test_{Guid.NewGuid():N}");
            File.WriteAllText(probe, "");
            File.Delete(probe);
            return true;
        }
        catch { return false; }
    }

    private static string ParseExpectedSha256(string checksumsText, string assetName)
    {
        foreach (var line in checksumsText.Split('\n'))
        {
            var parts = line.Trim().Split([' ', '\t'], StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length < 2) continue;
            var digest = parts[0].Trim().ToLowerInvariant();
            var fname = Path.GetFileName(parts[^1].Trim().TrimStart('*').Replace("./", ""));
            if (fname.Equals(assetName, StringComparison.OrdinalIgnoreCase) &&
                digest.Length == 64 &&
                digest.All(Uri.IsHexDigit))
            {
                return digest;
            }
        }
        return "";
    }

    private static string ComputeSha256Hex(string filePath)
    {
        using var sha = SHA256.Create();
        using var fs = File.OpenRead(filePath);
        var hash = sha.ComputeHash(fs);
        return Convert.ToHexString(hash).ToLowerInvariant();
    }
}
