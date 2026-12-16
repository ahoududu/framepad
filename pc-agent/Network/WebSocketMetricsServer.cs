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
    private readonly int _port;
    private readonly Func<ClientCommand, Task> _onCommand;
    private readonly TcpListener _listener;
    private readonly ConcurrentDictionary<Guid, TcpClient> _clients = new();
    private CancellationTokenSource? _cts;

    public int ClientCount => _clients.Count;

    public WebSocketMetricsServer(int port, Func<ClientCommand, Task> onCommand)
    {
        _port = port;
        _onCommand = onCommand;
        _listener = new TcpListener(IPAddress.Any, port);
    }

    public void Start()
    {
        _cts = new CancellationTokenSource();
        _listener.Start();
        _ = AcceptLoopAsync(_cts.Token);
    }

    public async Task BroadcastJsonAsync(string json, CancellationToken ct)
    {
        if (_clients.IsEmpty) return;

        var frame = BuildTextFrame(Encoding.UTF8.GetBytes(json));
        foreach (var (id, client) in _clients)
        {
            if (!client.Connected)
            {
                RemoveClient(id);
                continue;
            }

            try
            {
                await client.GetStream().WriteAsync(frame, ct);
            }
            catch
            {
                RemoveClient(id);
            }
        }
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
                await Task.Delay(500, ct);
            }
        }
    }

    private async Task HandleClientAsync(TcpClient tcp, CancellationToken ct)
    {
        var id = Guid.NewGuid();
        try
        {
            tcp.NoDelay = true;
            var stream = tcp.GetStream();
            if (!await TryHandshakeAsync(stream, ct))
            {
                tcp.Dispose();
                return;
            }

            _clients[id] = tcp;
            var buffer = new byte[4096];
            while (!ct.IsCancellationRequested && tcp.Connected)
            {
                var (opcode, payload) = await ReadFrameAsync(stream, buffer, ct);
                if (opcode == 0x8 || opcode == -1) break; // Close or EOF
                if (opcode == 0x9) // Ping -> Pong
                {
                    await stream.WriteAsync(BuildControlFrame(0xA, payload), ct);
                    continue;
                }
                if (opcode == 0x1 && payload.Length > 0)
                {
                    try
                    {
                        var cmd = JsonSerializer.Deserialize<ClientCommand>(Encoding.UTF8.GetString(payload));
                        if (cmd is not null) await _onCommand(cmd);
                    }
                    catch
                    {
                        // Ignore malformed client messages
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
            RemoveClient(id);
        }
    }

    private static async Task<bool> TryHandshakeAsync(NetworkStream stream, CancellationToken ct)
    {
        var reqBytes = new byte[4096];
        var total = 0;
        while (total < reqBytes.Length)
        {
            var n = await stream.ReadAsync(reqBytes.AsMemory(total, reqBytes.Length - total), ct);
            if (n <= 0) return false;
            total += n;
            var text = Encoding.ASCII.GetString(reqBytes, 0, total);
            if (text.Contains("\r\n\r\n", StringComparison.Ordinal))
            {
                string? key = null;
                foreach (var line in text.Split("\r\n", StringSplitOptions.RemoveEmptyEntries))
                {
                    if (line.StartsWith("Sec-WebSocket-Key:", StringComparison.OrdinalIgnoreCase))
                    {
                        key = line["Sec-WebSocket-Key:".Length..].Trim();
                        break;
                    }
                }

                if (string.IsNullOrEmpty(key)) return false;

                var accept = Convert.ToBase64String(
                    SHA1.HashData(Encoding.ASCII.GetBytes(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))
                );
                var resp = Encoding.ASCII.GetBytes(
                    "HTTP/1.1 101 Switching Protocols\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    $"Sec-WebSocket-Accept: {accept}\r\n\r\n"
                );
                await stream.WriteAsync(resp, ct);
                return true;
            }
        }
        return false;
    }

    private static async Task<(int opcode, byte[] payload)> ReadFrameAsync(NetworkStream stream, byte[] scratch, CancellationToken ct)
    {
        if (!await ReadExactAsync(stream, scratch, 2, ct)) return (-1, Array.Empty<byte>());
        var opcode = scratch[0] & 0x0F;
        var masked = (scratch[1] & 0x80) != 0;
        long len = scratch[1] & 0x7F;
        if (len == 126)
        {
            if (!await ReadExactAsync(stream, scratch, 2, ct)) return (-1, Array.Empty<byte>());
            len = (scratch[0] << 8) | scratch[1];
        }
        else if (len == 127)
        {
            if (!await ReadExactAsync(stream, scratch, 8, ct)) return (-1, Array.Empty<byte>());
            return (-1, Array.Empty<byte>()); // Control/command messages > 64KB rejected
        }

        var mask = new byte[4];
        if (masked && !await ReadExactAsync(stream, mask, 4, ct)) return (-1, Array.Empty<byte>());

        if (len > 65536) return (-1, Array.Empty<byte>());
        var payload = new byte[len];
        if (len > 0 && !await ReadExactAsync(stream, payload, (int)len, ct)) return (-1, Array.Empty<byte>());
        if (masked)
        {
            for (var i = 0; i < payload.Length; i++) payload[i] ^= mask[i % 4];
        }
        return (opcode, payload);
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
        _cts?.Dispose();
    }
}
