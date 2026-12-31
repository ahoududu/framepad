/* FramePad Web Console Extensions:
 * - Proactive event-driven alerts banner & 30s doorbell camera popup
 * - Environment ventilation / humidity / AQI linkage advice
 * - Energy monthly report, peak hour chart, standby vampire ranking & anomalies
 * - Custom Appliance Rules Editor (Web EditApplianceRuleDialog parity)
 * - AI Photo Curation (blur/dHash/screenshot), memory cards & library health
 * - TV D-Pad spatial focus mode (arrow keys + Enter + Back)
 * - PWA offline shell registration
 * - Optional PIN / Guest Read-Only Token gate
 */
(() => {
  'use strict';

  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const api = p => {
    const base = location.pathname.startsWith('/framepad-photos') ? '/framepad-photos' : '';
    return base + p;
  };

  // Inject minimal CSS once
  const css = document.createElement('style');
  css.textContent = `
    #fpAlertBanner {
      position: fixed; top: 10px; left: 50%; transform: translateX(-50%);
      z-index: 90; display: none; align-items: center; gap: 10px; max-width: 78vw;
      padding: 8px 14px; border-radius: 999px;
      background: rgba(127, 29, 29, 0.92); border: 1px solid rgba(251, 113, 133, 0.55);
      color: #ffe4e6; font-size: 12.5px; box-shadow: 0 8px 28px rgba(0,0,0,.45);
      backdrop-filter: blur(10px);
    }
    #fpAlertBanner.info { background: rgba(15, 23, 42, 0.92); border-color: rgba(56, 189, 248, 0.5); color: #e0f2fe; }
    #fpAlertBanner button { border: 1px solid rgba(255,255,255,.25); background: rgba(255,255,255,.1); color: #fff; border-radius: 999px; padding: 2px 9px; font-size: 11px; cursor: pointer; }
    #fpDoorbellModal {
      position: fixed; inset: 0; z-index: 120; display: none; align-items: center; justify-content: center;
      background: rgba(0,0,0,.78); backdrop-filter: blur(6px);
    }
    #fpDoorbellModal .box {
      width: min(760px, 92vw); background: #111827; border: 1px solid rgba(251,191,36,.5);
      border-radius: 16px; padding: 14px; display: flex; flex-direction: column; gap: 10px;
    }
    #fpEnvAdvice { font-size: 11px; color: #7dd3fc; margin-top: 2px; cursor: pointer; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 100%; }
    #fpPinGate {
      position: fixed; inset: 0; z-index: 200; display: none; align-items: center; justify-content: center;
      background: rgba(5,8,15,.94); backdrop-filter: blur(14px);
    }
    #fpPinGate .card {
      width: 320px; background: #131926; border: 1px solid rgba(255,255,255,.14); border-radius: 16px;
      padding: 22px; text-align: center; display: flex; flex-direction: column; gap: 12px;
    }
    #fpPinGate input { height: 42px; border-radius: 10px; border: 1px solid rgba(255,255,255,.2); background: rgba(255,255,255,.06); color: #fff; text-align: center; font-size: 18px; letter-spacing: 6px; }
    body.tv-mode *:focus-visible, body.tv-mode .fp-tv-focus {
      outline: 3px solid #38bdf8 !important;
      outline-offset: 2px !important;
      box-shadow: 0 0 0 5px rgba(56,189,248,.22) !important;
    }
    .fp-ex-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 10px; }
    .fp-ex-card { background: rgba(255,255,255,.04); border: 1px solid rgba(255,255,255,.1); border-radius: 12px; padding: 12px; display: flex; flex-direction: column; gap: 6px; }
    .fp-ex-row { display: flex; justify-content: space-between; align-items: center; gap: 8px; font-size: 12.5px; }
    .fp-ex-bar { height: 6px; border-radius: 99px; background: rgba(255,255,255,.08); overflow: hidden; }
    .fp-ex-bar > i { display: block; height: 100%; background: linear-gradient(90deg,#38bdf8,#22c55e); }
    #fpExModal {
      position: fixed; inset: 0; z-index: 105; display: none; align-items: center; justify-content: center;
      background: rgba(0,0,0,.72); backdrop-filter: blur(5px);
    }
    #fpExModal .shell {
      width: min(1040px, 94vw); height: min(760px, 90vh); background: #0f141e;
      border: 1px solid rgba(255,255,255,.14); border-radius: 16px; padding: 16px;
      display: flex; flex-direction: column; gap: 10px;
    }
    #fpExModal .body { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 12px; }
  `;
  document.head.appendChild(css);

  // Register PWA service worker safely
  if ('serviceWorker' in navigator && (location.protocol === 'https:' || location.hostname === 'localhost' || location.hostname === '127.0.0.1')) {
    navigator.serviceWorker.register(api('/sw.js')).catch(() => {});
  }

  // Create overlay DOMs
  const banner = document.createElement('div');
  banner.id = 'fpAlertBanner';
  document.body.appendChild(banner);

  const dbModal = document.createElement('div');
  dbModal.id = 'fpDoorbellModal';
  dbModal.innerHTML = `<div class="box">
    <div class="fp-ex-row"><strong id="fpDbTitle" style="color:#fbbf24;font-size:15px">🔔 门口动态抓拍</strong><span id="fpDbSec" style="color:#94a3b8;font-size:12px">30s</span></div>
    <img id="fpDbImg" style="width:100%;max-height:56vh;object-fit:contain;border-radius:10px;background:#000" alt="监控抓拍"/>
    <div style="display:flex;justify-content:flex-end;gap:8px">
      <button class="mbtn" id="fpDbView">查看全部监控</button>
      <button class="mbtn pri" id="fpDbDismiss">忽略</button>
    </div>
  </div>`;
  document.body.appendChild(dbModal);

  const pinGate = document.createElement('div');
  pinGate.id = 'fpPinGate';
  pinGate.innerHTML = `<div class="card">
    <strong style="font-size:18px">🔒 FramePad 访问锁</strong>
    <div style="font-size:12px;color:#94a3b8">请输入 PIN 码解锁查看</div>
    <input id="fpPinInput" type="password" inputmode="numeric" maxlength="16" placeholder="••••"/>
    <div id="fpPinErr" style="font-size:12px;color:#fb7185;min-height:16px"></div>
    <button class="mbtn pri" id="fpPinBtn">解锁</button>
  </div>`;
  document.body.appendChild(pinGate);

  const exModal = document.createElement('div');
  exModal.id = 'fpExModal';
  exModal.innerHTML = `<div class="shell">
    <div class="fp-ex-row">
      <strong style="font-size:17px">✨ 扩展中心 · 告警 / 能耗月报 / AI 精选 / 自定义家电</strong>
      <button class="mbtn" id="fpExClose">✕ 关闭</button>
    </div>
    <div style="display:flex;gap:6px;flex-wrap:wrap" id="fpExTabs"></div>
    <div class="body" id="fpExBody"></div>
  </div>`;
  document.body.appendChild(exModal);
  document.getElementById('fpExClose').onclick = () => { exModal.style.display = 'none'; };
  exModal.onclick = e => { if (e.target === exModal) exModal.style.display = 'none'; };

  let exTab = 'alerts';
  let dbTimer = null;
  let dbActiveKey = '';

  // Optional PIN / Guest token check
  async function checkSecurityGate() {
    try {
      const qs = new URLSearchParams(location.search);
      const tok = qs.get('token') || '';
      if (tok) {
        const vr = await fetch(api('/display/security/verify'), {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ token: tok }),
        });
        if (vr.ok) { sessionStorage.setItem('fp_unlocked', '1'); return; }
      }
      if (sessionStorage.getItem('fp_unlocked') === '1') return;
      const st = await (await fetch(api('/display/security/status'), { cache: 'no-store' })).json();
      if (st && st.pin_required && st.authorized === false) {
        pinGate.style.display = 'flex';
        document.getElementById('fpPinBtn').onclick = async () => {
          const pin = document.getElementById('fpPinInput').value.trim();
          const vr = await fetch(api('/display/security/verify'), {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ pin }),
          });
          if (vr.ok) {
            sessionStorage.setItem('fp_unlocked', '1');
            pinGate.style.display = 'none';
          } else {
            document.getElementById('fpPinErr').textContent = 'PIN 码不正确';
          }
        };
      }
    } catch {}
  }

  // Dock buttons (Extensions Hub + TV D-Pad mode)
  function mountDockButtons() {
    const dock = document.getElementById('dock');
    if (!dock || document.getElementById('fpBtnExtras')) return;
    const rightGroup = dock.lastElementChild;
    const bEx = document.createElement('button');
    bEx.id = 'fpBtnExtras';
    bEx.className = 'dock-btn';
    bEx.title = '告警 / 能耗月报 / AI 精选 / 自定义家电';
    bEx.textContent = '✨ 扩展';
    bEx.onclick = () => openExtras('alerts');

    const bTv = document.createElement('button');
    bTv.id = 'fpBtnTv';
    bTv.className = 'dock-btn';
    bTv.title = 'TV 遥控器方向键焦点模式 (快捷键 T)';
    bTv.textContent = '📺 TV';
    bTv.onclick = toggleTvMode;

    if (rightGroup && rightGroup !== dock) {
      rightGroup.insertBefore(bTv, rightGroup.firstChild);
      rightGroup.insertBefore(bEx, rightGroup.firstChild);
    } else {
      dock.appendChild(bEx);
      dock.appendChild(bTv);
    }
    if (new URLSearchParams(location.search).get('tv') === '1') {
      document.body.classList.add('tv-mode');
    }
  }

  // TV D-Pad spatial focus mode
  let tvIdx = -1;
  function getTvFocusables() {
    const scope = (exModal.style.display === 'flex') ? exModal : (document.getElementById('modal')?.classList.contains('show') ? document.getElementById('modal') : document);
    return [...scope.querySelectorAll('button, .wcard.clickable, .lamp-row, .ha-card, input, select')].filter(el => {
      const r = el.getBoundingClientRect();
      return r.width > 12 && r.height > 12 && el.offsetParent !== null;
    });
  }
  function toggleTvMode() {
    const on = document.body.classList.toggle('tv-mode');
    window.toast?.(on ? '已开启 TV 遥控器焦点模式（方向键切换，Enter 确认）' : '已退出 TV 焦点模式');
    if (on) {
      const els = getTvFocusables();
      tvIdx = 0;
      document.querySelectorAll('.fp-tv-focus').forEach(x => x.classList.remove('fp-tv-focus'));
      els[0]?.classList.add('fp-tv-focus');
    } else {
      document.querySelectorAll('.fp-tv-focus').forEach(x => x.classList.remove('fp-tv-focus'));
    }
  }
  document.addEventListener('keydown', e => {
    if (['INPUT', 'SELECT', 'TEXTAREA'].includes(document.activeElement?.tagName)) return;
    if (e.key.toLowerCase() === 't') { toggleTvMode(); return; }
    if (!document.body.classList.contains('tv-mode')) return;
    const els = getTvFocusables();
    if (!els.length) return;
    if (['ArrowDown', 'ArrowRight'].includes(e.key)) {
      e.preventDefault();
      els.forEach(x => x.classList.remove('fp-tv-focus'));
      tvIdx = (tvIdx + 1) % els.length;
      els[tvIdx].classList.add('fp-tv-focus');
      els[tvIdx].scrollIntoView({ block: 'nearest', inline: 'nearest' });
    } else if (['ArrowUp', 'ArrowLeft'].includes(e.key)) {
      e.preventDefault();
      els.forEach(x => x.classList.remove('fp-tv-focus'));
      tvIdx = (tvIdx - 1 + els.length) % els.length;
      els[tvIdx].classList.add('fp-tv-focus');
      els[tvIdx].scrollIntoView({ block: 'nearest', inline: 'nearest' });
    } else if (e.key === 'Enter' && tvIdx >= 0 && els[tvIdx]) {
      e.preventDefault();
      els[tvIdx].click();
    } else if (e.key === 'Escape' && exModal.style.display === 'flex') {
      exModal.style.display = 'none';
    }
  });

  // Environment ventilation advice pill on Clock card
  async function refreshEnvAdvice() {
    try {
      const d = await (await fetch(api('/display/hub/env-advice'), { cache: 'no-store' })).json();
      if (!d || !d.ok) return;
      let el = document.getElementById('fpEnvAdvice');
      if (!el) {
        const card = document.getElementById('cardClock');
        if (!card) return;
        el = document.createElement('div');
        el.id = 'fpEnvAdvice';
        el.onclick = () => openExtras('alerts');
        card.appendChild(el);
      }
      el.textContent = `💡 ${d.summary || ''}`;
      el.title = (d.tips || []).map(t => t.text).join('\n');
    } catch {}
  }

  // Event-driven alerts banner & 30s doorbell popup
  async function pollAlerts() {
    try {
      const d = await (await fetch(api('/display/hub/alerts'), { cache: 'no-store' })).json();
      if (!d || !d.ok) return;
      const list = d.alerts || [];
      if (list.length) {
        const top = list[0];
        banner.className = top.level === 'info' ? 'info' : '';
        banner.style.display = 'flex';
        banner.innerHTML = `<span>${top.level === 'bad' ? '🚨' : (top.level === 'info' ? '🔔' : '⚠')} <b>${esc(top.title)}</b> · ${esc(top.message)}</span>
          <button id="fpAlView">详情 (${list.length})</button>
          <button id="fpAlDis">忽略</button>`;
        document.getElementById('fpAlView').onclick = () => openExtras('alerts');
        document.getElementById('fpAlDis').onclick = async () => {
          await fetch(api('/display/hub/alerts/dismiss'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id: top.id }) });
          banner.style.display = 'none';
        };
      } else {
        banner.style.display = 'none';
      }

      const db = d.doorbell;
      if (db && db.snapshot_url) {
        const key = `${db.triggered_at}|${db.camera_entity_id}`;
        if (key !== dbActiveKey) {
          dbActiveKey = key;
          showDoorbell(db);
        }
      }
    } catch {}
  }

  function showDoorbell(db) {
    document.getElementById('fpDbTitle').textContent = `🔔 ${db.title || '门口动态抓拍'}`;
    document.getElementById('fpDbImg').src = api(db.snapshot_url) + '&t=' + Date.now();
    dbModal.style.display = 'flex';
    clearInterval(dbTimer);
    const tick = () => {
      const left = Math.max(0, Math.round(db.expires_at - Date.now() / 1000));
      document.getElementById('fpDbSec').textContent = `${left}s 后自动关闭`;
      if (left <= 0) { clearInterval(dbTimer); dbModal.style.display = 'none'; }
    };
    tick();
    dbTimer = setInterval(tick, 1000);
    document.getElementById('fpDbDismiss').onclick = async () => {
      clearInterval(dbTimer);
      dbModal.style.display = 'none';
      await fetch(api('/display/hub/alerts/dismiss'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id: 'doorbell' }) });
    };
    document.getElementById('fpDbView').onclick = () => {
      clearInterval(dbTimer);
      dbModal.style.display = 'none';
      window.setAppCat?.('cameras');
      window.openModal?.('appliances');
    };
  }

  // Extensions Hub Modal
  window.openExtras = (tab = 'alerts') => {
    exTab = tab;
    exModal.style.display = 'flex';
    renderExtras();
  };

  async function renderExtras() {
    const tabs = [
      ['alerts', '🔔 主动告警与环境'],
      ['energy', '📊 能耗月报与偷电排行'],
      ['curator', '🤖 AI 精选与相册健康'],
      ['rules', '🧩 自定义家电卡片'],
    ];
    document.getElementById('fpExTabs').innerHTML = tabs.map(([k, l]) =>
      `<button class="mtab ${k === exTab ? 'active' : ''}" onclick="openExtras('${k}')">${l}</button>`
    ).join('');
    const body = document.getElementById('fpExBody');
    body.innerHTML = '<div class="hint">加载中…</div>';

    if (exTab === 'alerts') {
      const [al, env] = await Promise.all([
        fetch(api('/display/hub/alerts'), { cache: 'no-store' }).then(r => r.json()).catch(() => ({ alerts: [] })),
        fetch(api('/display/hub/env-advice'), { cache: 'no-store' }).then(r => r.json()).catch(() => ({ tips: [] })),
      ]);
      const alerts = al.alerts || [];
      body.innerHTML = `
        <div class="fp-ex-card">
          <div class="fp-ex-row"><strong style="color:#38bdf8">🌿 全屋环境与通风建议</strong></div>
          ${(env.tips || []).map(t => `<div style="font-size:13px;color:${t.level === 'bad' ? '#fb7185' : (t.level === 'warn' ? '#fbbf24' : '#86efac')}">• ${esc(t.text)}</div>`).join('')}
        </div>
        <div class="fp-ex-card">
          <div class="fp-ex-row">
            <strong>活动告警中心（${alerts.length} 条）</strong>
            <div style="display:flex;gap:6px">
              <button class="mbtn" onclick="fpTestDoorbell()">模拟门铃抓拍</button>
              <button class="mbtn danger" onclick="fpDismissAll()">全部忽略</button>
            </div>
          </div>
          ${alerts.map(a => `<div class="fp-ex-row" style="padding:7px 9px;border-radius:8px;background:rgba(255,255,255,.04)">
            <div><strong>${esc(a.title)}</strong> <span style="color:#94a3b8;font-size:11px">${new Date(a.created_at * 1000).toLocaleString()}</span><div style="color:#cbd5e1;font-size:12px">${esc(a.message)}</div></div>
            <button class="mbtn" onclick="fpDismissOne('${esc(a.id)}')">忽略</button>
          </div>`).join('') || '<div class="hint">当前无未处理告警</div>'}
        </div>`;
    } else if (exTab === 'energy') {
      const r = await fetch(api('/display/hub/energy/report'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({}));
      const daily = r.daily || [];
      const maxKwh = Math.max(1, ...daily.map(x => Number(x.est_kwh || 0)));
      const hourly = r.hourly || [];
      const maxHw = Math.max(1, ...hourly.map(x => Number(x.avg_w || 0)));
      body.innerHTML = `
        <div class="fp-ex-grid">
          <div class="fp-ex-card"><span class="hint">历史采样点数</span><strong style="font-size:22px;color:#38bdf8">${r.sample_count || 0}</strong></div>
          <div class="fp-ex-card"><span class="hint">用电峰值时段</span><strong style="font-size:22px;color:#fbbf24">${r.peak_hour?.hour ?? 0}:00 (${r.peak_hour?.avg_w ?? 0}W)</strong></div>
          <div class="fp-ex-card"><span class="hint">异常功耗告警</span><strong style="font-size:13px;color:${(r.anomalies || []).length ? '#fb7185' : '#4ade80'}">${(r.anomalies || []).length ? r.anomalies.join('；') : '当前负载正常'}</strong></div>
        </div>
        <div class="fp-ex-card">
          <div class="fp-ex-row"><strong>近 14 日用电估算趋势（kWh）</strong><button class="mbtn" onclick="fpBackfillEnergy()">从 HAOS 回填 14 天历史</button></div>
          <div style="display:flex;align-items:flex-end;gap:6px;height:110px;padding-top:8px">
            ${daily.map(d => `<div style="flex:1;display:flex;flex-direction:column;align-items:center;gap:4px">
              <span style="font-size:10px;color:#94a3b8">${d.est_kwh}</span>
              <div style="width:100%;height:${Math.max(6, Math.round(d.est_kwh / maxKwh * 72))}px;background:linear-gradient(180deg,#38bdf8,#1d4ed8);border-radius:4px 4px 0 0"></div>
              <span style="font-size:10px;color:#64748b">${esc(d.day.slice(5))}</span>
            </div>`).join('') || '<div class="hint">采样累积中（每 5 分钟自动记录一次）</div>'}
          </div>
        </div>
        <div class="fp-ex-grid">
          <div class="fp-ex-card">
            <strong>24 小时平均功率分布</strong>
            <div style="display:flex;align-items:flex-end;gap:2px;height:76px;padding-top:6px">
              ${hourly.map(h => `<div title="${h.hour}:00 ${h.avg_w}W" style="flex:1;height:${Math.max(3, Math.round(h.avg_w / maxHw * 62))}px;background:#fbbf24;opacity:${h.avg_w > 0 ? 0.85 : 0.15};border-radius:2px"></div>`).join('')}
            </div>
          </div>
          <div class="fp-ex-card">
            <strong>🔌 待机偷电排行（常亮低功率设备）</strong>
            ${(r.standby_ranking || []).map(v => `<div class="fp-ex-row"><span>${esc(v.name)}</span><span style="color:#fbbf24">${v.avg_w}W · 约 ${v.est_month_kwh}度/月</span></div>`).join('') || '<div class="hint">暂无足够历史样本</div>'}
          </div>
        </div>`;
    } else if (exTab === 'curator') {
      const [cu, he, me] = await Promise.all([
        fetch(api('/display/hub/curator'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/health'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/memories'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
      ]);
      body.innerHTML = `
        <div class="fp-ex-grid">
          <div class="fp-ex-card"><span class="hint">AI 引擎模式</span><strong style="font-size:14px;color:#38bdf8">${esc(cu.engine || 'pillow')}</strong><span class="hint">${cu.face_clustering_available ? '已支持人脸聚类' : '轻量模式（未装 cv2，已启用清晰度/dHash去重/截屏检测）'}</span></div>
          <div class="fp-ex-card"><span class="hint">已分析 / 精选</span><strong style="font-size:20px;color:#4ade80">${cu.scanned || 0} / ${cu.highlights_count || 0}</strong><span class="hint">模糊 ${cu.blurry_count || 0} · 重复 ${cu.duplicate_count || 0} · 截屏 ${cu.screenshot_count || 0}</span></div>
          <div class="fp-ex-card"><span class="hint">相册库与 NAS 健康</span><strong style="font-size:15px;color:${he.status === 'ok' ? '#4ade80' : '#fbbf24'}">${he.status === 'ok' ? '健康' : '需关注'}</strong><span class="hint">索引 ${he.catalog_count || 0} · 扫描 ${he.scan_stale_hours ?? '-'}h 前 · 最高盘温 ${he.nas_max_temp_c ?? '-'}°C · 备份 ${he.backup_count || 0} 份</span></div>
        </div>
        <div class="fp-ex-card">
          <div class="fp-ex-row">
            <strong>离线增量精选分析</strong>
            <div style="display:flex;gap:6px"><button class="mbtn" onclick="fpRunBackup()">立即备份数据库</button><button class="mbtn pri" onclick="fpStartCurate()">立即分析下一批 240 张</button></div>
          </div>
          <div class="hint">${esc(cu.scan_state?.message || '')}</div>
        </div>
        <div class="fp-ex-card">
          <strong>📸 自动回忆卡片</strong>
          <div class="fp-ex-grid">${(me.cards || []).map(c => `<div class="fp-ex-card" style="background:rgba(56,189,248,.08)"><strong>${esc(c.title)}</strong><span class="hint">${esc(c.subtitle)}</span></div>`).join('')}</div>
        </div>`;
    } else if (exTab === 'rules') {
      const [rl, ha] = await Promise.all([
        fetch(api('/display/hub/appliance-rules'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({ rules: [] })),
        fetch(api('/display/hub/haos'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
      ]);
      const eids = [...(ha.switches || []), ...(ha.lights || []), ...(ha.climates || []), ...(ha.fans || [])].slice(0, 120);
      body.innerHTML = `
        <div class="fp-ex-card">
          <strong>新增自定义家电精控卡（Web EditApplianceRuleDialog）</strong>
          <div class="fp-ex-grid">
            <input id="arTitle" placeholder="卡片名称，如：空气净化器" style="height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <input id="arRoom" placeholder="房间，如：客厅" style="height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <input id="arIcon" value="🔌" placeholder="图标" style="height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <select id="arSwitch" style="height:34px;border-radius:8px;background:#1a2232;border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 8px">
              <option value="">选择主开关实体…</option>
              ${eids.map(x => `<option value="${esc(x.entity_id)}">${esc(x.name)} (${esc(x.entity_id)})</option>`).join('')}
            </select>
          </div>
          <div class="fp-ex-grid">
            <input id="arPower" placeholder="可选：功率传感器 entity_id" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px;font-size:12px"/>
            <input id="arTemp" placeholder="可选：温度传感器 entity_id" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px;font-size:12px"/>
            <button class="mbtn pri" onclick="fpSaveRule()">保存自定义卡片</button>
          </div>
        </div>
        <div class="fp-ex-grid">
          ${(rl.rules || []).map(r => `<div class="fp-ex-card">
            <div class="fp-ex-row"><strong>${esc(r.icon)} ${esc(r.title)}</strong><button class="mbtn danger" style="padding:2px 8px;font-size:11px" onclick="fpDelRule('${esc(r.id)}')">删除</button></div>
            <div class="hint">房间：${esc(r.room || '-')} · 开关：${esc(r.switch_eid || '-')}</div>
            ${r.switch_eid ? `<button class="mbtn pri" onclick="window.haosToggle?.('${esc(r.switch_eid)}')">切换开关</button>` : ''}
          </div>`).join('') || '<div class="hint">尚未创建自定义家电卡片。添加新 HAOS 设备时，在此勾选实体即可。</div>'}
        </div>`;
    }
  }

  window.fpDismissOne = async id => {
    await fetch(api('/display/hub/alerts/dismiss'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    renderExtras(); pollAlerts();
  };
  window.fpDismissAll = async () => {
    await fetch(api('/display/hub/alerts/dismiss'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id: 'all' }) });
    renderExtras(); pollAlerts();
  };
  window.fpTestDoorbell = async () => {
    await fetch(api('/display/hub/doorbell/trigger'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: '测试门铃抓拍' }) });
    exModal.style.display = 'none';
    pollAlerts();
  };
  window.fpStartCurate = async () => {
    await fetch(api('/display/hub/curator/scan'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ limit: 240 }) });
    window.toast?.('已启动离线 AI 精选扫描');
    setTimeout(renderExtras, 1200);
  };
  window.fpBackfillEnergy = async () => {
    window.toast?.('正在从 HAOS 回填近 14 天功率历史…');
    const r = await (await fetch(api('/display/hub/energy/backfill'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ days: 14 }) })).json();
    window.toast?.(r.ok ? `回填完成：新增 ${r.buckets_inserted} 个小时样本` : ('回填失败: ' + (r.error || '')));
    renderExtras();
  };
  window.fpRunBackup = async () => {
    const r = await (await fetch(api('/display/hub/backup/run'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' })).json();
    window.toast?.(r.ok ? `已备份 ${(r.files || []).join(', ')} 到 ${r.dir}` : '备份失败');
    renderExtras();
  };
  window.fpSaveRule = async () => {
    const title = document.getElementById('arTitle').value.trim();
    if (!title) { window.toast?.('请输入卡片名称'); return; }
    await fetch(api('/display/hub/appliance-rules'), {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title,
        room: document.getElementById('arRoom').value.trim(),
        icon: document.getElementById('arIcon').value.trim() || '🔌',
        switch_eid: document.getElementById('arSwitch').value,
        power_eid: document.getElementById('arPower').value.trim(),
        temp_eid: document.getElementById('arTemp').value.trim(),
      }),
    });
    window.toast?.('自定义家电卡片已保存');
    renderExtras();
  };
  window.fpDelRule = async id => {
    await fetch(api('/display/hub/appliance-rules/delete'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    renderExtras();
  };

  // Init
  checkSecurityGate();
  mountDockButtons();
  refreshEnvAdvice();
  pollAlerts();
  setInterval(refreshEnvAdvice, 180000);
  setInterval(pollAlerts, 25000);
})();
