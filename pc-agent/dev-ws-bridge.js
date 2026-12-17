// Zero-dependency Node.js development telemetry bridge matching FramePad.PcAgent's :19800 WebSocket contract
const { exec } = require('child_process');
const os = require('os');
const net = require('net');
const dgram = require('dgram');
const crypto = require('crypto');

const PORT = 19800;
const clients = new Set();

let prevCpu = sampleCpuTimes();

function sampleCpuTimes() {
  const cpus = os.cpus();
  let idle = 0;
  let total = 0;
  for (const cpu of cpus) {
    idle += cpu.times.idle;
    total += cpu.times.user + cpu.times.nice + cpu.times.sys + cpu.times.irq + cpu.times.idle;
  }
  return { idle, total, model: cpus[0]?.model?.trim() || 'Windows CPU' };
}

function collectMetrics() {
  const cur = sampleCpuTimes();
  const dTotal = cur.total - prevCpu.total;
  const dIdle = cur.idle - prevCpu.idle;
  prevCpu = cur;

  const usagePercent = dTotal > 0 ? Math.round(((dTotal - dIdle) / dTotal) * 1000) / 10 : 0;
  const totalGb = Math.round((os.totalmem() / (1024 ** 3)) * 10) / 10;
  const freeGb = os.freemem() / (1024 ** 3);
  const usedGb = Math.round((totalGb - freeGb) * 10) / 10;
  const memPct = totalGb > 0 ? Math.round((usedGb / totalGb) * 1000) / 10 : 0;

  return {
    type: 'pc_metrics',
    timestamp: Math.floor(Date.now() / 1000),
    hostname: os.hostname(),
    cpu: {
      name: cur.model,
      usagePercent,
      tempCelsius: null,
      powerWatts: null
    },
    gpu: null,
    memory: {
      usedGb,
      totalGb,
      usagePercent: memPct
    },
    network: {
      uploadMbps: 0,
      downloadMbps: 0
    }
  };
}

function buildTextFrame(text) {
  const payload = Buffer.from(text, 'utf8');
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.from([0x81, len]);
  } else if (len <= 65535) {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

const server = net.createServer((socket) => {
  socket.setNoDelay(true);
  let handshakeDone = false;
  let reqBuf = Buffer.alloc(0);

  socket.on('data', (chunk) => {
    if (handshakeDone) {
      const opcode = chunk[0] & 0x0f;
      if (opcode === 0x8) {
        socket.end();
        return;
      }
      if (opcode === 0x1 && chunk.length >= 6) {
        const masked = (chunk[1] & 0x80) !== 0;
        const len = chunk[1] & 0x7f;
        if (masked && len < 126 && chunk.length >= 6 + len) {
          const mask = chunk.subarray(2, 6);
          const payload = Buffer.alloc(len);
          for (let i = 0; i < len; i++) payload[i] = chunk[6 + i] ^ mask[i % 4];
          handleClientCommand(payload.toString('utf8'));
        }
      }
      return;
    }
    reqBuf = Buffer.concat([reqBuf, chunk]);
    const headerEnd = reqBuf.indexOf('\r\n\r\n');
    if (headerEnd === -1) return;

    const reqText = reqBuf.slice(0, headerEnd).toString('ascii');
    const match = reqText.match(/Sec-WebSocket-Key:\s*(.+)\r\n/i);
    if (!match) {
      socket.destroy();
      return;
    }
    const accept = crypto
      .createHash('sha1')
      .update(match[1].trim() + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11')
      .digest('base64');
    socket.write(
      'HTTP/1.1 101 Switching Protocols\r\n' +
      'Upgrade: websocket\r\n' +
      'Connection: Upgrade\r\n' +
      `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
    );
    handshakeDone = true;
    clients.add(socket);
    socket.write(buildTextFrame(JSON.stringify(collectMetrics())));
  });

  socket.on('close', () => clients.delete(socket));
  socket.on('error', () => clients.delete(socket));
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`FramePad dev WebSocket bridge listening on :${PORT}`);
});

const udp = dgram.createSocket('udp4');
udp.bind(() => {
  try { udp.setBroadcast(true); } catch {}
});

function handleClientCommand(raw) {
  try {
    const msg = JSON.parse(raw);
    if (msg.cmd === 'media_play_pause') {
      exec('powershell -NoProfile -Command "$w = New-Object -ComObject WScript.Shell; $w.SendKeys([char]179)"');
    } else if (msg.cmd === 'media_next') {
      exec('powershell -NoProfile -Command "$w = New-Object -ComObject WScript.Shell; $w.SendKeys([char]176)"');
    } else if (msg.cmd === 'media_prev') {
      exec('powershell -NoProfile -Command "$w = New-Object -ComObject WScript.Shell; $w.SendKeys([char]177)"');
    } else if (msg.cmd === 'volume_mute') {
      exec('powershell -NoProfile -Command "$w = New-Object -ComObject WScript.Shell; $w.SendKeys([char]173)"');
    } else if (msg.cmd === 'volume_set' && typeof msg.value === 'number') {
      const target = Math.max(0, Math.min(100, Math.round(msg.value)));
      const steps = Math.round(target / 2);
      const script = `$w = New-Object -ComObject WScript.Shell; 1..50 | ForEach-Object { $w.SendKeys([char]174) }; if (${steps} -gt 0) { 1..${steps} | ForEach-Object { $w.SendKeys([char]175) } }`;
      exec(`powershell -NoProfile -Command "${script}"`);
    } else if (msg.cmd === 'lock_screen') {
      exec('rundll32.exe user32.dll,LockWorkStation');
    }
  } catch {}
}

setInterval(() => {
  if (clients.size > 0) {
    const frame = buildTextFrame(JSON.stringify(collectMetrics()));
    for (const s of clients) {
      try { s.write(frame); } catch { clients.delete(s); }
    }
  }
}, 1500);

setInterval(() => {
  const msg = Buffer.from(JSON.stringify({ service: 'framepad-pc', wsPort: PORT, host: os.hostname() }));
  try { udp.send(msg, 0, msg.length, PORT, '255.255.255.255'); } catch {}
}, 5000);
