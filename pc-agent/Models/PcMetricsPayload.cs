using System.Text.Json.Serialization;

namespace FramePad.PcAgent.Models;

public sealed record PcMetricsPayload(
    [property: JsonPropertyName("type")] string Type,
    [property: JsonPropertyName("timestamp")] long Timestamp,
    [property: JsonPropertyName("hostname")] string Hostname,
    [property: JsonPropertyName("cpu")] CpuMetrics Cpu,
    [property: JsonPropertyName("gpu")] GpuMetrics? Gpu,
    [property: JsonPropertyName("memory")] MemoryMetrics Memory,
    [property: JsonPropertyName("network")] NetworkMetrics Network,
    [property: JsonPropertyName("version")] string? Version = null,
    [property: JsonPropertyName("focusMode")] string? FocusMode = null
);

public sealed record CpuMetrics(
    [property: JsonPropertyName("name")] string Name,
    [property: JsonPropertyName("usagePercent")] double UsagePercent,
    [property: JsonPropertyName("tempCelsius")] double? TempCelsius,
    [property: JsonPropertyName("powerWatts")] double? PowerWatts
);

public sealed record GpuMetrics(
    [property: JsonPropertyName("name")] string Name,
    [property: JsonPropertyName("usagePercent")] double UsagePercent,
    [property: JsonPropertyName("tempCelsius")] double? TempCelsius,
    [property: JsonPropertyName("vramUsedGb")] double? VramUsedGb,
    [property: JsonPropertyName("vramTotalGb")] double? VramTotalGb
);

public sealed record MemoryMetrics(
    [property: JsonPropertyName("usedGb")] double UsedGb,
    [property: JsonPropertyName("totalGb")] double TotalGb,
    [property: JsonPropertyName("usagePercent")] double UsagePercent
);

public sealed record NetworkMetrics(
    [property: JsonPropertyName("uploadMbps")] double UploadMbps,
    [property: JsonPropertyName("downloadMbps")] double DownloadMbps
);

public sealed record UdpDiscoveryAnnouncement(
    [property: JsonPropertyName("service")] string Service,
    [property: JsonPropertyName("wsPort")] int WsPort,
    [property: JsonPropertyName("host")] string Host
);

public sealed record ClientCommand(
    [property: JsonPropertyName("cmd")] string? Cmd,
    [property: JsonPropertyName("value")] int? Value
);
