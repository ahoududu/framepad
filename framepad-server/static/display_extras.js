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
      position: fixed; bottom: 62px; left: 50%; transform: translateX(-50%);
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
    @media (max-width: 640px) {
      #fpExModal .shell { width: 98vw; height: 92vh; padding: 12px; border-radius: 12px; }
      #fpDoorbellModal .box { width: 96vw; padding: 12px; border-radius: 12px; }
      #fpPinGate .card { width: min(320px, 92vw); padding: 18px; }
      #fpAlertBanner { bottom: calc(68px + env(safe-area-inset-bottom)); max-width: 94vw; font-size: 12px; flex-wrap: wrap; justify-content: center; border-radius: 14px; }
      .fp-ex-grid { grid-template-columns: 1fr; }
    }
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
  let aiFilterMode = localStorage.getItem('fp_ai_filter_mode') || 'all';
  let aiBadSet = new Set();
  let aiHiSet = new Set();
  let aiPersonRels = null;
  let aiPersonLabel = '';
  let cmpPairs = [];
  let cmpIdx = 0;

  async function refreshAiFilterSets() {
    try {
      const d = await (await fetch(api('/display/hub/curator/filter-sets'), { cache: 'no-store' })).json();
      if (d && d.ok) {
        aiBadSet = new Set(d.bad_rels || []);
        aiHiSet = new Set(d.highlight_rels || []);
      }
    } catch {}
  }
  window._fpAiFilterFn = item => {
    const rel = String((item && (item.rel || item.mediaRel)) || '');
    if (!rel) return true;
    if (aiPersonRels && aiPersonRels.size) return aiPersonRels.has(rel);
    if (aiFilterMode === 'all') return true;
    if (aiFilterMode === 'skip_bad') return !aiBadSet.has(rel);
    if (aiFilterMode === 'only_hi') return aiHiSet.size ? aiHiSet.has(rel) : !aiBadSet.has(rel);
    return true;
  };
  window.fpSetAiFilter = m => {
    aiPersonRels = null; aiPersonLabel = '';
    aiFilterMode = m;
    localStorage.setItem('fp_ai_filter_mode', m);
    window.toast?.(m === 'all' ? '已恢复全部照片轮播' : (m === 'skip_bad' ? '已开启：跳过模糊/重复/截屏' : '已开启：仅看 AI 精选'));
    renderExtras();
  };
  window.fpFilterByPerson = (label, relsJson) => {
    try {
      const rels = JSON.parse(decodeURIComponent(relsJson));
      aiPersonRels = new Set(rels);
      aiPersonLabel = label;
      window.toast?.(`已切换轮播人物专题：「${label}」（${rels.length} 张）`);
      renderExtras();
    } catch {}
  };
  window.fpClearPersonFilter = () => {
    aiPersonRels = null; aiPersonLabel = '';
    window.toast?.('已取消人物专题筛选');
    renderExtras();
  };
  window.fpVoiceAssist = () => {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SR) { window.toast?.('当前浏览器不支持语音识别（需 HTTPS 或 Chrome/Edge）'); return; }
    const rec = new SR();
    rec.lang = 'zh-CN'; rec.interimResults = false; rec.maxAlternatives = 1;
    window.toast?.('🎤 请说出指令（如：打开客厅灯）…', 4000);
    rec.onresult = async ev => {
      const txt = (ev.results && ev.results[0] && ev.results[0][0] && ev.results[0][0].transcript) || '';
      if (!txt) return;
      window.toast?.(`识别：${txt}`, 2500);
      try {
        const r = await (await fetch(api('/display/hub/haos/assist'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ text: txt }) })).json();
        window.toast?.(r.reply || r.speech || (r.ok ? '已执行' : (r.error || '执行失败')), 4000);
      } catch (e) { window.toast?.('语音指令发送失败: ' + e.message); }
    };
    rec.onerror = e => window.toast?.('语音识别错误: ' + e.error);
    rec.start();
  };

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

    const bMic = document.createElement('button');
    bMic.id = 'fpBtnMic';
    bMic.className = 'dock-btn';
    bMic.title = '语音唤醒 HAOS Assist 中文控家';
    bMic.textContent = '🎤';
    bMic.onclick = window.fpVoiceAssist;

    if (rightGroup && rightGroup !== dock) {
      rightGroup.insertBefore(bTv, rightGroup.firstChild);
      rightGroup.insertBefore(bMic, rightGroup.firstChild);
      rightGroup.insertBefore(bEx, rightGroup.firstChild);
    } else {
      dock.appendChild(bEx);
      dock.appendChild(bMic);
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
      ['entrance', '🚪 出门与扫码快传'],
      ['auto', '⚡ 自动化联动'],
      ['energy', '📊 能耗月报与账单'],
      ['curator', '🤖 AI 精选与人物'],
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
    } else if (exTab === 'entrance') {
      const [ent, tgts] = await Promise.all([
        fetch(api('/display/hub/entrance'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/targets'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({ targets: [] })),
      ]);
      const cm = ent.commute || {};
      const pcs = (ent.parcels && ent.parcels.parcels) || [];
      const qrOpts = (tgts.targets || [{ id: 'all', label: '全屋所有屏幕' }]);
      const defUrl = `${location.origin}${api('/upload/')}?target=all`;
      body.innerHTML = `
        <div class="fp-ex-grid">
          <div class="fp-ex-card">
            <strong style="color:#38bdf8">🚗 出门通勤与天气建议</strong>
            <div style="font-size:14px;color:#f1f5f9">${esc(cm.summary || '暂无通勤配置')}</div>
            <div class="hint">${cm.configured ? '已接入高德实时驾车路况（10 分钟缓存）' : '未配置高德 Key，可在管理台「玄关通勤」填入 Key 与起终点'}</div>
          </div>
          <div class="fp-ex-card" style="align-items:center;text-align:center">
            <strong style="color:#4ade80">📱 手机扫码快传（按房间定向投屏）</strong>
            <select id="qrTargetSel" onchange="fpUpdateQr()" style="height:30px;border-radius:7px;background:#1a2232;border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 8px">
              ${qrOpts.map(t => `<option value="${esc(t.id)}">${esc(t.label)}</option>`).join('')}
            </select>
            <img id="exQrImg" src="${esc(api('/display/hub/qr.svg?data=' + encodeURIComponent(defUrl)))}" style="width:156px;height:156px;background:#fff;padding:6px;border-radius:10px" alt="扫码快传"/>
            <div id="exQrUrl" class="hint" style="word-break:break-all;font-size:10.5px">${esc(defUrl)}</div>
          </div>
        </div>
        <div class="fp-ex-card">
          <strong>📦 待取快递登记与提醒</strong>
          <div class="fp-ex-grid">
            <input id="pcCode" placeholder="取件码，如 3-2-1805" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <input id="pcStation" placeholder="驿站，如 菜鸟驿站" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <input id="pcCarrier" placeholder="快递公司，如 顺丰" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <button class="mbtn pri" onclick="fpAddParcel()">+ 添加待取快递</button>
          </div>
          <div style="display:flex;flex-direction:column;gap:6px;margin-top:6px">
            ${pcs.map(p => `<div class="fp-ex-row" style="padding:7px 10px;border-radius:8px;background:rgba(255,255,255,.04)">
              <div><strong style="color:#fbbf24;font-size:15px">${esc(p.code)}</strong> · ${esc(p.station || '驿站')} <span class="hint">${esc(p.carrier || '')}</span></div>
              <div style="display:flex;gap:6px"><button class="mbtn pri" style="padding:2px 8px;font-size:11px" onclick="fpPickParcel('${esc(p.id)}')">已取件</button><button class="mbtn danger" style="padding:2px 8px;font-size:11px" onclick="fpDelParcel('${esc(p.id)}')">删除</button></div>
            </div>`).join('') || '<div class="hint">当前无待取快递 🎉</div>'}
          </div>
        </div>`;
    } else if (exTab === 'auto') {
      const [ar, ha] = await Promise.all([
        fetch(api('/display/hub/auto-rules'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({ rules: [] })),
        fetch(api('/display/hub/haos'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
      ]);
      const eids = [...(ha.switches || []), ...(ha.lights || []), ...(ha.climates || [])].slice(0, 100);
      body.innerHTML = `
        <div class="fp-ex-card">
          <strong>新建轻量自动化规则（IF → THEN）</strong>
          <div class="fp-ex-grid">
            <input id="auName" placeholder="规则名，如：雾霾提醒" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <select id="auTrig" style="height:32px;border-radius:8px;background:#1a2232;border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 8px">
              <option value="aqi_above">AQI 大于</option>
              <option value="temp_above">室内温度高于 (°C)</option>
              <option value="temp_below">室内温度低于 (°C)</option>
              <option value="power_above">总功率高于 (W)</option>
              <option value="power_below">指定插座低于 (W)</option>
              <option value="time_daily">每日定时 (HHMM 如 2300)</option>
            </select>
            <input id="auThresh" type="number" value="120" placeholder="阈值" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <select id="auAct" style="height:32px;border-radius:8px;background:#1a2232;border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 8px">
              <option value="alert_banner">弹出顶部横幅</option>
              <option value="speak">小爱语音播报</option>
              <option value="webhook">手机 Webhook 推送</option>
              <option value="haos_turn_off">关闭 HAOS 设备</option>
              <option value="haos_turn_on">开启 HAOS 设备</option>
              <option value="kiosk_screen_off">玩客云关屏</option>
              <option value="kiosk_screen_on">玩客云开屏</option>
            </select>
          </div>
          <div class="fp-ex-grid">
            <select id="auTarget" style="height:32px;border-radius:8px;background:#1a2232;border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 8px">
              <option value="">目标设备（可选）</option>
              ${eids.map(x => `<option value="${esc(x.entity_id)}">${esc(x.name)}</option>`).join('')}
            </select>
            <input id="auText" placeholder="提示/播报文案（可选）" style="height:32px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.16);color:#fff;padding:0 10px"/>
            <button class="mbtn pri" onclick="fpSaveAuto()">保存规则</button>
          </div>
        </div>
        <div class="fp-ex-grid">
          ${(ar.rules || []).map(r => `<div class="fp-ex-card">
            <div class="fp-ex-row"><strong>${esc(r.name)}</strong><button class="mbtn danger" style="padding:2px 8px;font-size:11px" onclick="fpDelAuto('${esc(r.id)}')">删除</button></div>
            <div class="hint">${esc(r.trigger_kind)} (${r.threshold}) → ${esc(r.action_kind)} ${esc(r.action_target || '')}</div>
          </div>`).join('') || '<div class="hint">暂无自动化规则。</div>'}
        </div>`;
    } else if (exTab === 'energy') {
      const [r, bill] = await Promise.all([
        fetch(api('/display/hub/energy/report'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/energy/bill'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
      ]);
      const daily = r.daily || [];
      const maxKwh = Math.max(1, ...daily.map(x => Number(x.est_kwh || 0)));
      const hourly = r.hourly || [];
      const maxHw = Math.max(1, ...hourly.map(x => Number(x.avg_w || 0)));
      body.innerHTML = `
        <div class="fp-ex-grid">
          <div class="fp-ex-card"><span class="hint">历史采样点数</span><strong style="font-size:22px;color:#38bdf8">${r.sample_count || 0}</strong></div>
          <div class="fp-ex-card"><span class="hint">用电峰值时段</span><strong style="font-size:22px;color:#fbbf24">${r.peak_hour?.hour ?? 0}:00 (${r.peak_hour?.avg_w ?? 0}W)</strong></div>
          <div class="fp-ex-card"><span class="hint">本月预估账单 (${esc(bill.month || '')})</span><strong style="font-size:20px;color:#4ade80">¥${bill.projected_cost ?? '--'} (${bill.projected_kwh ?? '--'}度)</strong><span class="hint">${esc(bill.tier || '')}${bill.gas_total ? ' · 燃气 ' + esc(bill.gas_total) : ''}</span></div>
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
      const [cu, he, me, sm, fc, cmp] = await Promise.all([
        fetch(api('/display/hub/curator'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/health'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/memories'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/smart-health'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/curator/faces'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
        fetch(api('/display/hub/memories/compare'), { cache: 'no-store' }).then(x => x.json()).catch(() => ({})),
      ]);
      cmpPairs = (cmp && cmp.pairs) || [];
      if (cmpIdx >= cmpPairs.length) cmpIdx = 0;
      const curPair = cmpPairs[cmpIdx] || null;
      const cmpHtml = curPair ? `
        <div class="fp-ex-card">
          <div class="fp-ex-row">
            <strong style="color:#fbbf24">🕰 ${esc(curPair.title)}</strong>
            <div style="display:flex;gap:6px">
              ${cmpPairs.length > 1 ? `<button class="mbtn" onclick="fpNextCompare()">换一组 (${cmpIdx + 1}/${cmpPairs.length})</button>` : ''}
              <button class="mbtn pri" onclick="fpShowCompareNow()">一键双拼展示</button>
            </div>
          </div>
          <div class="hint">${esc(curPair.subtitle)}</div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:4px">
            <div style="text-align:center"><img src="${esc(api(curPair.left.thumbUrl))}" style="width:100%;height:190px;object-fit:cover;border-radius:10px;background:#000"/><div class="hint" style="margin-top:4px">${esc(curPair.left.date)} ${esc(curPair.left.location || '')}</div></div>
            <div style="text-align:center"><img src="${esc(api(curPair.right.thumbUrl))}" style="width:100%;height:190px;object-fit:cover;border-radius:10px;background:#000"/><div class="hint" style="margin-top:4px">${esc(curPair.right.date)} ${esc(curPair.right.location || '')}</div></div>
          </div>
        </div>` : '';
      const faceHtml = `
        <div class="fp-ex-card">
          <div class="fp-ex-row">
            <strong>👤 人脸聚类与人物专题 ${fc.installed ? `(${esc(fc.engine || 'opencv')} · 后端 ${esc((fc.backend || 'cpu').toUpperCase())} · 已扫 ${fc.scanned_files || 0} 张)` : '(未安装)'}</strong>
            <div style="display:flex;gap:6px;flex-wrap:wrap">
              ${aiPersonLabel ? `<button class="mbtn" onclick="fpClearPersonFilter()">取消筛选：${esc(aiPersonLabel)}</button>` : ''}
              <button class="mbtn" onclick="fpResetFaces()">清空重聚</button>
              <button class="mbtn pri" onclick="fpStartFaceScan()">扫描下一批 80 张</button>
            </div>
          </div>
          <div style="display:flex;gap:14px;flex-wrap:wrap;align-items:center;padding:6px 8px;border-radius:8px;background:rgba(255,255,255,.035);font-size:12px">
            <label style="display:inline-flex;align-items:center;gap:5px;cursor:pointer"><input type="checkbox" ${fc.config?.opencv_enabled !== false ? 'checked' : ''} onchange="fpSaveAiCfg({opencv_enabled:this.checked})"/> 启用 OpenCV 人脸识别</label>
            <label style="display:inline-flex;align-items:center;gap:5px;cursor:pointer"><input type="checkbox" ${fc.config?.use_hw_accel ? 'checked' : ''} onchange="fpSaveAiCfg({use_hw_accel:this.checked})"/> 尝试核显加速 (OpenCL)</label>
            <label style="display:inline-flex;align-items:center;gap:5px;cursor:pointer"><input type="checkbox" ${fc.config?.vaapi_transcode !== false ? 'checked' : ''} onchange="fpSaveAiCfg({vaapi_transcode:this.checked})"/> 视频优先 VAAPI 硬解</label>
            <span class="hint" style="margin:0">
              ${fc.hardware?.dri_render ? 'renderD128✓' : 'renderD128✗'} ·
              ${fc.hardware?.vaapi_driver ? 'VAAPI✓' : 'VAAPI✗'} ·
              ${fc.hardware?.have_opencl ? 'OpenCL✓' : 'OpenCL✗'} ·
              ${fc.hardware?.sface_ready ? 'SFace✓' : 'SFace✗'} ·
              ${fc.hardware?.ffmpeg_installed ? 'ffmpeg✓' : 'ffmpeg✗'}
            </span>
          </div>
          <div class="hint">${esc(fc.scan_state?.message || fc.note || '')}</div>
          <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(130px,1fr));gap:8px;margin-top:6px">
            ${(fc.clusters || []).map(cl => `<div class="fp-ex-card" style="padding:8px;align-items:center;text-align:center;${aiPersonLabel===cl.label?'border-color:#38bdf8':''}">
              ${cl.cover_url ? `<img src="${esc(api(cl.cover_url))}" style="width:68px;height:68px;border-radius:50%;object-fit:cover;background:#000"/>` : '<div style="width:68px;height:68px;border-radius:50%;background:#1e293b;display:flex;align-items:center;justify-content:center;font-size:24px">👤</div>'}
              <strong style="font-size:13px">${esc(cl.label)}</strong>
              <span class="hint">${cl.photo_count || cl.count} 张</span>
              <div style="display:flex;gap:4px">
                <button class="mbtn" style="padding:2px 6px;font-size:10.5px" data-fid="${esc(cl.id)}" data-flbl="${esc(cl.label)}" onclick="fpRenameFace(this.dataset.fid,this.dataset.flbl)">改名</button>
                <button class="mbtn pri" style="padding:2px 6px;font-size:10.5px" data-flbl="${esc(cl.label)}" data-frels="${esc(JSON.stringify(cl.rels || []))}" onclick="fpFilterByPerson(this.dataset.flbl,encodeURIComponent(this.dataset.frels))">轮播</button>
              </div>
            </div>`).join('') || '<div class="hint">点击「扫描下一批 80 张」开始真实人脸检测与聚类。</div>'}
          </div>
        </div>`;
      body.innerHTML = `
        <div class="fp-ex-grid">
          <div class="fp-ex-card"><span class="hint">AI 引擎模式</span><strong style="font-size:14px;color:#38bdf8">${esc(cu.engine || 'pillow')}</strong><span class="hint">${fc.installed ? '✅ 已启用 OpenCV 人脸聚类' : '轻量模式'}</span></div>
          <div class="fp-ex-card"><span class="hint">已分析 / 精选</span><strong style="font-size:20px;color:#4ade80">${cu.scanned || 0} / ${cu.highlights_count || 0}</strong><span class="hint">模糊 ${cu.blurry_count || 0} · 重复 ${cu.duplicate_count || 0} · 截屏 ${cu.screenshot_count || 0}</span></div>
          <div class="fp-ex-card"><span class="hint">相册库与 SMART 健康</span><strong style="font-size:15px;color:${he.status === 'ok' ? '#4ade80' : '#fbbf24'}">${he.status === 'ok' ? '健康' : '需关注'}</strong><span class="hint">索引 ${he.catalog_count || 0} · 盘温 ${he.nas_max_temp_c ?? '-'}°C · 备份 ${he.backup_count || 0} 份</span></div>
        </div>
        ${cmpHtml}
        ${faceHtml}
        <div class="fp-ex-card">
          <div class="fp-ex-row">
            <strong>轮播精选过滤模式</strong>
            <div style="display:flex;gap:6px;flex-wrap:wrap">
              <button class="mbtn ${aiFilterMode==='all'?'pri':''}" onclick="fpSetAiFilter('all')">全部照片</button>
              <button class="mbtn ${aiFilterMode==='skip_bad'?'pri':''}" onclick="fpSetAiFilter('skip_bad')">跳过模糊/重复/截屏</button>
              <button class="mbtn ${aiFilterMode==='only_hi'?'pri':''}" onclick="fpSetAiFilter('only_hi')">仅看 AI 精选</button>
            </div>
          </div>
          <div class="fp-ex-row" style="margin-top:6px">
            <strong>离线增量精选 & 备份</strong>
            <div style="display:flex;gap:6px;flex-wrap:wrap"><button class="mbtn" onclick="fpRunBackup()">本地备份</button><button class="mbtn" onclick="fpOffsiteBackup()">异地同步</button><button class="mbtn pri" onclick="fpStartCurate()">分析 240 张</button></div>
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
  window.fpOffsiteBackup = async () => {
    const r = await (await fetch(api('/display/hub/backup/offsite'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' })).json();
    window.toast?.(r.ok ? `已同步至 ${r.remote}` : (r.error || '异地同步未配置'), 3500);
  };
  window.fpSaveAuto = async () => {
    const name = document.getElementById('auName').value.trim();
    if (!name) { window.toast?.('请填写规则名称'); return; }
    const r = await (await fetch(api('/display/hub/auto-rules'), {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name,
        trigger_kind: document.getElementById('auTrig').value,
        threshold: Number(document.getElementById('auThresh').value) || 0,
        action_kind: document.getElementById('auAct').value,
        action_target: document.getElementById('auTarget').value,
        entity_id: document.getElementById('auTarget').value,
        action_text: document.getElementById('auText').value.trim(),
      }),
    })).json();
    window.toast?.(r.ok ? '自动化规则已保存' : (r.error || '保存失败'));
    renderExtras();
  };
  window.fpDelAuto = async id => {
    await fetch(api('/display/hub/auto-rules/delete'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    renderExtras();
  };
  window.fpUpdateQr = () => {
    const t = document.getElementById('qrTargetSel')?.value || 'all';
    const u = `${location.origin}${api('/upload/')}?target=${encodeURIComponent(t)}`;
    const img = document.getElementById('exQrImg');
    if (img) img.src = api('/display/hub/qr.svg?data=' + encodeURIComponent(u));
    const tx = document.getElementById('exQrUrl');
    if (tx) tx.textContent = u;
  };
  window.fpAddParcel = async () => {
    const code = document.getElementById('pcCode').value.trim();
    if (!code) { window.toast?.('请输入取件码'); return; }
    await fetch(api('/display/hub/parcels'), {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        code,
        station: document.getElementById('pcStation').value.trim() || '驿站',
        carrier: document.getElementById('pcCarrier').value.trim() || '快递',
      }),
    });
    window.toast?.('已添加待取快递');
    renderExtras();
  };
  window.fpPickParcel = async id => {
    await fetch(api('/display/hub/parcels/pick'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    window.toast?.('已标记为已取件');
    renderExtras();
  };
  window.fpDelParcel = async id => {
    await fetch(api('/display/hub/parcels/delete'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    renderExtras();
  };
  window.fpNextCompare = () => { cmpIdx = (cmpIdx + 1) % Math.max(1, cmpPairs.length); renderExtras(); };
  window.fpShowCompareNow = () => {
    const p = cmpPairs[cmpIdx];
    if (!p || !window.showGroup) { window.toast?.('当前对比图已就绪'); return; }
    exModal.style.display = 'none';
    window.showGroup([
      { rel: p.left.rel, url: api(p.left.url), thumbUrl: api(p.left.thumbUrl), caption: p.title, capturedAt: p.left.date, locationName: p.left.location },
      { rel: p.right.rel, url: api(p.right.url), thumbUrl: api(p.right.thumbUrl), caption: p.title, capturedAt: p.right.date, locationName: p.right.location },
    ]);
  };
  window.fpStartFaceScan = async () => {
    await fetch(api('/display/hub/curator/faces/scan'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ limit: 80 }) });
    window.toast?.('已启动真实人脸检测与聚类');
    setTimeout(renderExtras, 2000);
  };
  window.fpRenameFace = async (id, oldLbl) => {
    const nl = prompt('重命名人物专题（如：宝宝 / 妈妈 / 爸爸 / 全家）', oldLbl);
    if (!nl || !nl.trim()) return;
    await fetch(api('/display/hub/curator/faces/rename'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id, label: nl.trim() }) });
    renderExtras();
  };
  window.fpSaveAiCfg = async patch => {
    const r = await (await fetch(api('/display/hub/curator/config'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(patch) })).json();
    if (r && r.ok) {
      const be = (r.hardware?.active_backend || 'cpu').toUpperCase();
      window.toast?.(`已保存 OpenCV 配置（当前生效后端：${be}${patch.use_hw_accel && !r.hardware?.have_opencl ? '，未检测到 OpenCL ICD 自动回退 CPU' : ''}）`, 3500);
    }
    renderExtras();
  };
  window.fpResetFaces = async () => {
    if (!confirm('确认清空现有旧人脸簇，准备使用 SFace ONNX 重新聚类？')) return;
    await fetch(api('/display/hub/curator/faces/reset'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' });
    window.toast?.('已清空旧人脸簇，请点击「扫描下一批 80 张」重聚');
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

  // --- v0.5.19 Expansion: Quick links, Presence Dim, Sync Room, Sticker Toast ---
  let _lastStickerId = '';
  let _lastSyncSeq = -1;
  function mountExtQuickLinks() {
    if (document.getElementById('fpExtRemoteBtn')) return;
    const dock = document.querySelector('#dock .dock-left, #dock .dock-right, #bottomDock, .bottom-dock, .dock');
    const anchor = document.querySelector('#fpExtDockBtn') || document.querySelector('#dock .dock-right');
    const a = document.createElement('a');
    a.id = 'fpExtRemoteBtn';
    a.href = api('/remote/');
    a.textContent = '📱 遥控';
    a.className = 'dock-btn';
    a.style.cssText = 'text-decoration:none;display:inline-flex;align-items:center;gap:4px;';
    if (anchor && anchor.parentNode) {
      anchor.parentNode.insertBefore(a, anchor.nextSibling);
    } else if (dock) {
      dock.appendChild(a);
    }
  }
  async function pollPresenceAndStickers() {
    try {
      const pr = await fetch(api('/display/hub/ext/presence')).then(r => r.json());
      if (pr && pr.ok && pr.policy && pr.policy.enabled) {
        let ov = document.getElementById('fpPresenceDim');
        if (!pr.screen_should_be_on) {
          if (!ov) {
            ov = document.createElement('div');
            ov.id = 'fpPresenceDim';
            ov.style.cssText = 'position:fixed;inset:0;background:rgba(0,0,0,0.92);z-index:9990;display:flex;align-items:center;justify-content:center;color:#64748b;font-size:14px;cursor:pointer;';
            ov.textContent = '无人自动息屏省电中（点击唤醒）';
            ov.onclick = () => ov.remove();
            document.body.appendChild(ov);
          }
        } else if (ov) {
          ov.remove();
        }
      }
    } catch {}
    try {
      const st = await fetch(api('/display/hub/ext/stickers')).then(r => r.json());
      const top = (st && st.stickers && st.stickers[0]) || null;
      if (top && top.id !== _lastStickerId) {
        const isFirst = !_lastStickerId;
        _lastStickerId = top.id;
        if (!isFirst && top.created_at > (Date.now() / 1000 - 120)) {
          let box = document.getElementById('fpStickerToast');
          if (!box) {
            box = document.createElement('div');
            box.id = 'fpStickerToast';
            box.style.cssText = 'position:fixed;bottom:70px;left:18px;z-index:9980;max-width:260px;background:rgba(15,23,42,0.92);border:1px solid rgba(56,189,248,0.45);border-radius:14px;padding:10px;color:#e2e8f0;font-size:12px;';
            document.body.appendChild(box);
          }
          box.innerHTML = '';
          const hdr = document.createElement('div');
          hdr.textContent = `💌 ${top.sender || '家人'}${top.caption ? '：' + top.caption : ''}`;
          box.appendChild(hdr);
          if (top.kind === 'doodle') {
            const img = document.createElement('img');
            img.src = api('/display/hub/ext/stickers/file/' + encodeURIComponent(top.id));
            img.style.cssText = 'width:100%;max-height:110px;object-fit:contain;margin-top:6px;border-radius:8px;background:#0b1222;';
            box.appendChild(img);
          } else {
            const au = document.createElement('audio');
            au.controls = true; au.style.cssText = 'width:100%;margin-top:6px;';
            au.src = api('/display/hub/ext/stickers/file/' + encodeURIComponent(top.id));
            box.appendChild(au);
          }
          clearTimeout(window.__fpStT);
          window.__fpStT = setTimeout(() => box.remove(), 18000);
        }
      }
    } catch {}
    try {
      const sy = await fetch(api('/display/hub/ext/sync')).then(r => r.json());
      if (sy && sy.ok && sy.enabled && sy.seq !== _lastSyncSeq) {
        _lastSyncSeq = sy.seq;
        window.dispatchEvent(new CustomEvent('framepad-sync-state', { detail: sy }));
      }
    } catch {}
  }

  // Init
  checkSecurityGate();
  mountDockButtons();
  mountExtQuickLinks();
  refreshAiFilterSets();
  refreshEnvAdvice();
  pollAlerts();
  pollPresenceAndStickers();
  setInterval(refreshEnvAdvice, 180000);
  setInterval(pollAlerts, 25000);
  setInterval(pollPresenceAndStickers, 15000);
})();
