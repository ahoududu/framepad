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
    public string ServerMirrorUrl { get; set; } = "";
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
    bool HasNewerVersion,
    string Source = "github",
    string FallbackAssetUrl = "",
    string FallbackChecksumsUrl = ""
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

    private static bool IsAllowedDownloadUrl(string url)
    {
        if (!Uri.TryCreate(url, UriKind.Absolute, out var uri)) return false;
        if (string.Equals(uri.Scheme, "https", StringComparison.OrdinalIgnoreCase)) return true;
        if (!string.Equals(uri.Scheme, "http", StringComparison.OrdinalIgnoreCase)) return false;
        var host = uri.Host;
        if (string.Equals(host, "localhost", StringComparison.OrdinalIgnoreCase)) return true;
        if (System.Net.IPAddress.TryParse(host, out var ip))
        {
            if (System.Net.IPAddress.IsLoopback(ip)) return true;
            var b = ip.GetAddressBytes();
            if (b.Length == 4)
            {
                if (b[0] == 10) return true;
                if (b[0] == 192 && b[1] == 168) return true;
                if (b[0] == 172 && b[1] >= 16 && b[1] <= 31) return true;
            }
        }
        return false;
    }

    private static string ResolveMirrorLatestUrl(UpdaterSettings? settings)
    {
        var raw = (settings?.ServerMirrorUrl ?? "").Trim();
        if (string.IsNullOrEmpty(raw))
            raw = (Environment.GetEnvironmentVariable("FRAMEPAD_UPDATE_MIRROR") ?? "").Trim();
        if (string.IsNullOrEmpty(raw)) return "";
        raw = raw.TrimEnd('/');
        return raw.EndsWith("/updates/latest", StringComparison.OrdinalIgnoreCase)
            ? raw
            : $"{raw}/updates/latest";
    }

    private static PcAgentReleaseInfo ParseReleaseDto(string body, string source)
    {
        var dto = JsonSerializer.Deserialize<GitHubReleaseDto>(body, JsonOpts)
            ?? throw new InvalidOperationException("更新清单返回格式无效");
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
            HasNewerVersion: CompareSemVer(remoteVer, CurrentVersion) > 0,
            Source: source
        );
    }

    public static async Task<PcAgentReleaseInfo> CheckLatestReleaseAsync(CancellationToken ct = default)
    {
        var settings = LoadSettings();
        var mirrorUrl = ResolveMirrorLatestUrl(settings);
        PcAgentReleaseInfo? mirrorRel = null;
        if (!string.IsNullOrEmpty(mirrorUrl) && IsAllowedDownloadUrl(mirrorUrl))
        {
            try
            {
                using var fastCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
                fastCts.CancelAfter(TimeSpan.FromSeconds(5));
                using var mr = await Http.GetAsync(mirrorUrl, fastCts.Token);
                if (mr.IsSuccessStatusCode)
                {
                    mirrorRel = ParseReleaseDto(await mr.Content.ReadAsStringAsync(fastCts.Token), "server");
                }
            }
            catch { }
        }

        PcAgentReleaseInfo? ghRel = null;
        Exception? ghErr = null;
        try
        {
            using var resp = await Http.GetAsync(RepoLatestUrl, ct);
            resp.EnsureSuccessStatusCode();
            ghRel = ParseReleaseDto(await resp.Content.ReadAsStringAsync(ct), "github");
        }
        catch (Exception ex)
        {
            ghErr = ex;
        }

        if (mirrorRel != null && ghRel != null)
        {
            var cmp = CompareSemVer(mirrorRel.VersionName, ghRel.VersionName);
            if (cmp >= 0)
            {
                return mirrorRel with
                {
                    FallbackAssetUrl = cmp == 0 ? ghRel.AssetUrl : "",
                    FallbackChecksumsUrl = cmp == 0 ? ghRel.ChecksumsUrl : ""
                };
            }
            return ghRel;
        }
        if (mirrorRel != null) return mirrorRel;
        if (ghRel != null) return ghRel;
        throw ghErr ?? new InvalidOperationException("服务器镜像与 GitHub 均不可达");
    }

    private static async Task DownloadWithResumeAndRetryAsync(string url, string tmpPath, int maxRetries, CancellationToken ct)
    {
        Exception? lastErr = null;
        for (var attempt = 0; attempt < maxRetries; attempt++)
        {
            long existing = File.Exists(tmpPath) ? new FileInfo(tmpPath).Length : 0;
            try
            {
                using var req = new HttpRequestMessage(HttpMethod.Get, url);
                if (existing > 0)
                    req.Headers.Range = new RangeHeaderValue(existing, null);

                using var resp = await Http.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct);
                if (resp.StatusCode == System.Net.HttpStatusCode.RequestedRangeNotSatisfiable && existing > 0)
                {
                    var total = resp.Content.Headers.ContentRange?.Length;
                    if (total.HasValue && existing == total.Value) return;
                    try { File.Delete(tmpPath); } catch { }
                    throw new IOException("HTTP 416 Range 无效，将从头重下");
                }
                resp.EnsureSuccessStatusCode();
                var isPartial = resp.StatusCode == System.Net.HttpStatusCode.PartialContent && existing > 0;
                long expectedTotal = isPartial
                    ? (resp.Content.Headers.ContentRange?.Length ?? 0)
                    : (resp.Content.Headers.ContentLength ?? 0);

                await using (var input = await resp.Content.ReadAsStreamAsync(ct))
                await using (var output = new FileStream(
                    tmpPath,
                    isPartial ? FileMode.Append : FileMode.Create,
                    FileAccess.Write,
                    FileShare.None))
                {
                    var buf = new byte[32 * 1024];
                    int read;
                    while ((read = await input.ReadAsync(buf, ct)) > 0)
                    {
                        await output.WriteAsync(buf.AsMemory(0, read), ct);
                    }
                }
                var finalLen = new FileInfo(tmpPath).Length;
                if (expectedTotal > 0 && finalLen < expectedTotal)
                    throw new IOException($"下载提前结束 ({finalLen}/{expectedTotal} bytes)");
                return;
            }
            catch (OperationCanceledException) when (ct.IsCancellationRequested)
            {
                throw;
            }
            catch (Exception ex)
            {
                lastErr = ex;
                if (attempt + 1 < maxRetries)
                {
                    var delaySec = Math.Min(8.0, 1.2 * Math.Pow(2, attempt));
                    await Task.Delay(TimeSpan.FromSeconds(delaySec), ct);
                }
            }
        }
        throw lastErr ?? new IOException("下载失败（断点已保留）");
    }

    public static async Task DownloadVerifyAndLaunchUpdateAsync(
        PcAgentReleaseInfo release,
        string[] originalArgs,
        CancellationToken ct = default)
    {
        Directory.CreateDirectory(UpdatesDir);
        var pkgPath = Path.Combine(UpdatesDir, release.AssetName);
        var channels = new List<(string AssetUrl, string SumsUrl)> { (release.AssetUrl, release.ChecksumsUrl) };
        if (!string.IsNullOrWhiteSpace(release.FallbackAssetUrl) && !string.IsNullOrWhiteSpace(release.FallbackChecksumsUrl))
            channels.Add((release.FallbackAssetUrl, release.FallbackChecksumsUrl));

        string? usedSumsUrl = null;
        string? usedTmpPath = null;
        Exception? lastErr = null;
        for (var i = 0; i < channels.Count; i++)
        {
            var (assetUrl, sumsUrl) = channels[i];
            if (!IsAllowedDownloadUrl(assetUrl) || string.IsNullOrWhiteSpace(sumsUrl) || !IsAllowedDownloadUrl(sumsUrl))
            {
                lastErr = new InvalidOperationException("更新源地址不安全或缺少 SHA256SUMS.txt");
                continue;
            }
            var tmpPath = i == 0 ? pkgPath + ".tmp" : pkgPath + $".fb{i}.tmp";
            try
            {
                await DownloadWithResumeAndRetryAsync(assetUrl, tmpPath, i == 0 && channels.Count > 1 ? 3 : 5, ct);
                if (File.Exists(pkgPath)) File.Delete(pkgPath);
                File.Move(tmpPath, pkgPath);
                usedSumsUrl = sumsUrl;
                usedTmpPath = tmpPath;
                break;
            }
            catch (Exception ex)
            {
                lastErr = ex;
                // Keep tmpPath so next retry can resume via HTTP Range
            }
        }

        if (usedSumsUrl == null)
            throw lastErr ?? new InvalidOperationException("全部更新渠道均下载失败（断点已保留）");

        // Strict fail-closed SHA256 verification (try fallback checksums URL if primary fetch fails)
        string? sumsText = null;
        var sumCands = new List<string> { usedSumsUrl };
        if (!string.IsNullOrWhiteSpace(release.FallbackChecksumsUrl) && release.FallbackChecksumsUrl != usedSumsUrl && IsAllowedDownloadUrl(release.FallbackChecksumsUrl))
            sumCands.Add(release.FallbackChecksumsUrl);
        foreach (var su in sumCands)
        {
            try { sumsText = await Http.GetStringAsync(su, ct); break; }
            catch (Exception ex) { lastErr = ex; }
        }
        if (string.IsNullOrWhiteSpace(sumsText))
            throw lastErr ?? new InvalidOperationException("无法获取 SHA256SUMS.txt 校验清单");
        var expected = ParseExpectedSha256(sumsText, release.AssetName);
        if (string.IsNullOrEmpty(expected))
        {
            try { File.Delete(pkgPath); } catch { }
            if (usedTmpPath != null) try { File.Delete(usedTmpPath); } catch { }
            throw new InvalidOperationException($"SHA256SUMS.txt 中未找到 {release.AssetName} 的校验值");
        }
        var actual = ComputeSha256Hex(pkgPath);
        if (!string.Equals(actual, expected, StringComparison.OrdinalIgnoreCase))
        {
            try { File.Delete(pkgPath); } catch { }
            if (usedTmpPath != null) try { File.Delete(usedTmpPath); } catch { }
            throw new InvalidOperationException($"SHA256 校验失败（期望 {expected[..12]} / 实际 {actual[..12]}），已清理损坏文件");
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
