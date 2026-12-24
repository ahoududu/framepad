using System.Collections.Concurrent;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using FramePad.PcAgent.Models;

namespace FramePad.PcAgent.Network;

/// <summary>
/// Pure-TCP RFC 6455 WebSocket server so non-elevated Windows accounts do not need netsh URLACL reservations.
/// </summary>
public sealed class WebSocketMetricsServer : IDisposable
{
    private sealed class ClientSession : IDisposable
    {
        public TcpClient Tcp { get; }
        public NetworkStream Stream { get; }
        public SemaphoreSlim WriteLock { get; } = new(1, 1);

        public ClientSession(TcpClient tcp)
        {
            Tcp = tcp;
            Stream = tcp.GetStream();
        }

        public async Task SendAsync(byte[] frame, CancellationToken ct)
        {
            await WriteLock.WaitAsync(ct);
            try
            {
                await Stream.WriteAsync(frame, ct);
            }
            finally
            {
                WriteLock.Release();
            }
        }

        public void Dispose()
        {
            try { Tcp.Dispose(); } catch { }
            // Leave WriteLock intact for any in-flight SendAsync holder until GC rather than causing ObjectDisposedException mid-Release
        }
    }

    private const int MaxClients = 16;
    private readonly int _port;
    private readonly Func<ClientCommand, Task> _onCommand;
    private readonly string? _authToken;
    private readonly TcpListener _listener;
    private readonly ConcurrentDictionary<Guid, ClientSession> _clients = new();
    private int _activeConnections;
    private CancellationTokenSource? _cts;
    private volatile bool _started;

    public int ClientCount => _clients.Count;

    public WebSocketMetricsServer(int port, Func<ClientCommand, Task> onCommand, string? authToken = null)
    {
        _port = port;
        _onCommand = onCommand;
        _authToken = string.IsNullOrWhiteSpace(authToken) ? null : authToken.Trim();
        _listener = new TcpListener(IPAddress.Any, port);
    }

    public void Start()
    {
        if (_started) return;
        _started = true;
        _cts = new CancellationTokenSource();
        _listener.Start();
        _ = AcceptLoopAsync(_cts.Token);
    }

    public async Task BroadcastJsonAsync(string json, CancellationToken ct)
    {
        if (_clients.IsEmpty) return;

        var frame = BuildTextFrame(Encoding.UTF8.GetBytes(json));
        var tasks = _clients.Select(async kvp =>
        {
            var (id, session) = kvp;
            if (!session.Tcp.Connected)
            {
                RemoveClient(id);
                return;
            }
            using var sendCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
            sendCts.CancelAfter(2000);
            try
            {
                await session.SendAsync(frame, sendCts.Token);
            }
            catch
            {
                RemoveClient(id);
            }
        });
        await Task.WhenAll(tasks);
    }

    private async Task AcceptLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try
            {
                var tcp = await _listener.AcceptTcpClientAsync(ct);
                _ = HandleClientAsync(tcp, ct);
            }
            catch (OperationCanceledException)
            {
                break;
            }
            catch
            {
                if (ct.IsCancellationRequested) break;
                try { await Task.Delay(500, ct); } catch (OperationCanceledException) { break; }
            }
        }
    }

    private async Task HandleClientAsync(TcpClient tcp, CancellationToken ct)
    {
        var id = Guid.NewGuid();
        ClientSession? session = null;
        if (Interlocked.Increment(ref _activeConnections) > MaxClients * 2)
        {
            Interlocked.Decrement(ref _activeConnections);
            try { tcp.Dispose(); } catch { }
            return;
        }
        try
        {
            if (_clients.Count >= MaxClients)
            {
                tcp.Dispose();
                return;
            }
            tcp.NoDelay = true;
            var stream = tcp.GetStream();
            if (!await TryHandshakeAsync(stream, _authToken, ct))
            {
                tcp.Dispose();
                return;
            }

            session = new ClientSession(tcp);
            if (_clients.Count >= MaxClients)
            {
                session.Dispose();
                session = null;
                return;
            }
            _clients[id] = session;
            var buffer = new byte[4096];
            using var fragStream = new MemoryStream();
            var expectingContinuation = false;
            while (!ct.IsCancellationRequested && tcp.Connected)
            {
                var (fin, opcode, payload) = await ReadFrameAsync(stream, buffer, ct);
                if (opcode == 0x8 || opcode == -1) break; // Close or EOF
                if (opcode == 0x9) // Ping -> Pong (RFC 6455 control frame <= 125 bytes)
                {
                    if (!fin || payload.Length > 125) break;
                    await session.SendAsync(BuildControlFrame(0xA, payload), ct);
                    continue;
                }
                if (opcode == 0xA) continue; // Pong
                if (opcode == 0x1 || opcode == 0x0)
                {
                    if (opcode == 0x1 && expectingContinuation) break;
                    if (opcode == 0x0 && !expectingContinuation) break;
                    if (fragStream.Length + payload.Length > 65536) break;
                    if (payload.Length > 0) fragStream.Write(payload, 0, payload.Length);
                    if (!fin)
                    {
                        expectingContinuation = true;
                        continue;
                    }
                    expectingContinuation = false;
                    var completeBytes = fragStream.ToArray();
                    fragStream.SetLength(0);
                    if (completeBytes.Length > 0)
                    {
                        try
                        {
                            var cmd = JsonSerializer.Deserialize<ClientCommand>(Encoding.UTF8.GetString(completeBytes));
                            if (cmd is not null && !string.IsNullOrEmpty(cmd.Cmd) && AllowedCommands.Contains(cmd.Cmd)) await _onCommand(cmd);
                        }
                        catch
                        {
                            // Ignore malformed client messages
                        }
                    }
                }
            }
        }
        catch
        {
            // Client disconnected
        }
        finally
        {
            if (session is null)
            {
                try { tcp.Dispose(); } catch { }
            }
            else
            {
                RemoveClient(id);
            }
            Interlocked.Decrement(ref _activeConnections);
        }
    }

    private static readonly HashSet<string> AllowedCommands = new(StringComparer.Ordinal)
    {
        "media_play_pause", "media_next", "media_prev",
        "volume_mute", "volume_set", "lock_screen"
    };

    private static async Task<bool> TryHandshakeAsync(NetworkStream stream, string? requiredToken, CancellationToken ct)
    {
        using var hsCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        hsCts.CancelAfter(TimeSpan.FromSeconds(10));
        var hsCt = hsCts.Token;
        var reqBytes = new byte[4096];
        var total = 0;
        while (total < reqBytes.Length)
        {
            var n = await stream.ReadAsync(reqBytes.AsMemory(total, reqBytes.Length - total), hsCt);
            if (n <= 0) return false;
            total += n;
            var text = Encoding.ASCII.GetString(reqBytes, 0, total);
            if (text.Contains("\r\n\r\n", StringComparison.Ordinal))
            {
                var lines = text.Split("\r\n", StringSplitOptions.RemoveEmptyEntries);
                var reqLine = lines.FirstOrDefault() ?? string.Empty;
                if (!reqLine.StartsWith("GET ", StringComparison.OrdinalIgnoreCase)) return false;

                string? key = null;
                string? upgrade = null;
                string? authHeader = null;
                string? tokenHeader = null;
                string? originHeader = null;
                foreach (var line in lines.Skip(1))
                {
                    if (line.StartsWith("Sec-WebSocket-Key:", StringComparison.OrdinalIgnoreCase))
                        key = line["Sec-WebSocket-Key:".Length..].Trim();
                    else if (line.StartsWith("Upgrade:", StringComparison.OrdinalIgnoreCase))
                        upgrade = line["Upgrade:".Length..].Trim();
                    else if (line.StartsWith("Authorization:", StringComparison.OrdinalIgnoreCase))
                        authHeader = line["Authorization:".Length..].Trim();
                    else if (line.StartsWith("X-FramePad-Token:", StringComparison.OrdinalIgnoreCase))
                        tokenHeader = line["X-FramePad-Token:".Length..].Trim();
                    else if (line.StartsWith("Origin:", StringComparison.OrdinalIgnoreCase))
                        originHeader = line["Origin:".Length..].Trim();
                }

                // Block browser CSWSH (Cross-Site WebSocket Hijacking) unless explicitly tokenized
                if (!string.IsNullOrEmpty(originHeader) && string.IsNullOrEmpty(requiredToken))
                {
                    var forb = Encoding.ASCII.GetBytes("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
                    await stream.WriteAsync(forb, hsCt);
                    return false;
                }

                if (string.IsNullOrEmpty(upgrade) || !upgrade.Contains("websocket", StringComparison.OrdinalIgnoreCase))
                    return false;
                if (string.IsNullOrEmpty(key)) return false;
                try
                {
                    if (Convert.FromBase64String(key).Length != 16) return false;
                }
                catch
                {
                    return false;
                }

                if (!string.IsNullOrEmpty(requiredToken))
                {
                    var candidate = tokenHeader;
                    if (string.IsNullOrEmpty(candidate) && !string.IsNullOrEmpty(authHeader) && authHeader.StartsWith("Bearer ", StringComparison.OrdinalIgnoreCase))
                    {
                        candidate = authHeader["Bearer ".Length..].Trim();
                    }
                    if (string.IsNullOrEmpty(candidate))
                    {
                        var pathPart = reqLine.Split(' ').ElementAtOrDefault(1) ?? string.Empty;
                        var qPart = pathPart.Contains('?') ? pathPart.Split('?', 2)[1] : string.Empty;
                        foreach (var kv in qPart.Split('&', StringSplitOptions.RemoveEmptyEntries))
                        {
                            if (kv.StartsWith("token=", StringComparison.OrdinalIgnoreCase))
                            {
                                candidate = Uri.UnescapeDataString(kv[6..]);
                                break;
                            }
                        }
                    }
                    if (!FixedTimeTokenEquals(candidate, requiredToken))
                    {
                        var unauth = Encoding.ASCII.GetBytes("HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
                        await stream.WriteAsync(unauth, hsCt);
                        return false;
                    }
                }

                var accept = Convert.ToBase64String(
                    SHA1.HashData(Encoding.ASCII.GetBytes(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))
                );
                var resp = Encoding.ASCII.GetBytes(
                    "HTTP/1.1 101 Switching Protocols\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    $"Sec-WebSocket-Accept: {accept}\r\n\r\n"
                );
                await stream.WriteAsync(resp, hsCt);
                return true;
            }
        }
        return false;
    }

    private static bool FixedTimeTokenEquals(string? a, string? b)
    {
        if (string.IsNullOrEmpty(a) || string.IsNullOrEmpty(b)) return false;
        return CryptographicOperations.FixedTimeEquals(
            Encoding.UTF8.GetBytes(a),
            Encoding.UTF8.GetBytes(b)
        );
    }

    private static async Task<(bool fin, int opcode, byte[] payload)> ReadFrameAsync(NetworkStream stream, byte[] scratch, CancellationToken ct)
    {
        if (!await ReadExactAsync(stream, scratch, 2, ct)) return (true, -1, Array.Empty<byte>());
        var fin = (scratch[0] & 0x80) != 0;
        var opcode = scratch[0] & 0x0F;
        var masked = (scratch[1] & 0x80) != 0;
        if (!masked) return (true, -1, Array.Empty<byte>()); // RFC 6455 §5.1 requires client frames to be masked
        long len = scratch[1] & 0x7F;
        if (len == 126)
        {
            if (!await ReadExactAsync(stream, scratch, 2, ct)) return (true, -1, Array.Empty<byte>());
            len = (scratch[0] << 8) | scratch[1];
        }
        else if (len == 127)
        {
            if (!await ReadExactAsync(stream, scratch, 8, ct)) return (true, -1, Array.Empty<byte>());
            return (true, -1, Array.Empty<byte>()); // Control/command messages > 64KB rejected
        }

        var mask = new byte[4];
        if (masked && !await ReadExactAsync(stream, mask, 4, ct)) return (true, -1, Array.Empty<byte>());

        if (len > 65536) return (true, -1, Array.Empty<byte>());
        var payload = new byte[len];
        if (len > 0 && !await ReadExactAsync(stream, payload, (int)len, ct)) return (true, -1, Array.Empty<byte>());
        if (masked)
        {
            for (var i = 0; i < payload.Length; i++) payload[i] ^= mask[i % 4];
        }
        return (fin, opcode, payload);
    }

    private static async Task<bool> ReadExactAsync(NetworkStream stream, byte[] buf, int count, CancellationToken ct)
    {
        var offset = 0;
        while (offset < count)
        {
            var n = await stream.ReadAsync(buf.AsMemory(offset, count - offset), ct);
            if (n <= 0) return false;
            offset += n;
        }
        return true;
    }

    private static byte[] BuildTextFrame(byte[] payload) => BuildFrame(0x81, payload);

    private static byte[] BuildControlFrame(int opcode, byte[] payload) => BuildFrame((byte)(0x80 | (opcode & 0x0F)), payload);

    private static byte[] BuildFrame(byte headerByte, byte[] payload)
    {
        var len = payload.Length;
        byte[] frame;
        if (len < 126)
        {
            frame = new byte[2 + len];
            frame[0] = headerByte;
            frame[1] = (byte)len;
            Buffer.BlockCopy(payload, 0, frame, 2, len);
        }
        else if (len <= ushort.MaxValue)
        {
            frame = new byte[4 + len];
            frame[0] = headerByte;
            frame[1] = 126;
            frame[2] = (byte)(len >> 8);
            frame[3] = (byte)(len & 0xFF);
            Buffer.BlockCopy(payload, 0, frame, 4, len);
        }
        else
        {
            frame = new byte[10 + len];
            frame[0] = headerByte;
            frame[1] = 127;
            var len64 = (ulong)len;
            for (var i = 0; i < 8; i++) frame[2 + i] = (byte)((len64 >> (56 - i * 8)) & 0xFF);
            Buffer.BlockCopy(payload, 0, frame, 10, len);
        }
        return frame;
    }

    private void RemoveClient(Guid id)
    {
        if (_clients.TryRemove(id, out var c))
        {
            try { c.Dispose(); } catch { }
        }
    }

    public void Dispose()
    {
        _cts?.Cancel();
        _listener.Stop();
        foreach (var id in _clients.Keys) RemoveClient(id);
    }
}
