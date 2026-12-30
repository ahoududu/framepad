/* FramePad Web Console — Android-aligned wide 2-column modals & True 3D Floorplan Engine */
(() => {
  'use strict';

  // Exact architectural geometry from android-app Floorplan3DScene.kt
  const FP3D = {
    cx: 0.49, cy: 0.48,
    rooms: [
      ['小阳台', 0.205, 0.118, 0.395, 0.222, '#1e293b'],
      ['餐厅',   0.205, 0.222, 0.395, 0.422, '#242b38'],
      ['客厅',   0.121, 0.422, 0.395, 0.789, '#1f2633'],
      ['大阳台', 0.121, 0.789, 0.395, 0.878, '#1e293b'],
      ['厨房',   0.395, 0.118, 0.525, 0.366, '#232a36'],
      ['储物',   0.395, 0.366, 0.620, 0.422, '#1b202b'],
      ['走廊',   0.395, 0.422, 0.702, 0.523, '#202634'],
      ['主卫',   0.702, 0.366, 0.862, 0.523, '#1e2a38'],
      ['小屋',   0.525, 0.118, 0.766, 0.366, '#252a37'],
      ['',       0.605, 0.082, 0.702, 0.118, '#1a2f40'],
      ['奶奶屋', 0.395, 0.523, 0.618, 0.752, '#262b38'],
      ['主卧',   0.618, 0.523, 0.862, 0.820, '#262c3a'],
      ['',       0.685, 0.820, 0.815, 0.868, '#1a2f40'],
    ],
    walls: [
      [0.1129,0.4062,0.129,0.885],[0.8548,0.3594,0.871,0.8281],[0.1935,0.1094,0.2097,0.430],
      [0.6129,0.5156,0.629,0.8281],[0.3871,0.5156,0.4032,0.7969],[0.5161,0.1094,0.5323,0.375],
      [0.7581,0.1094,0.7742,0.375],[0.6935,0.5156,0.8548,0.5312],[0.3871,0.1094,0.4032,0.25],
      [0.4032,0.5156,0.5484,0.5312],[0.3871,0.3594,0.5161,0.375],[0.5323,0.3594,0.629,0.375],
      [0.4032,0.738,0.454,0.758],[0.562,0.738,0.6129,0.758],[0.5323,0.1094,0.608,0.125],
      [0.698,0.1094,0.7581,0.125],[0.6935,0.3594,0.7581,0.375],[0.3226,0.7812,0.3871,0.7969],
      [0.629,0.8125,0.6935,0.8281],[0.8065,0.8125,0.8226,0.870],[0.3871,0.375,0.4032,0.4219],
      [0.6935,0.375,0.7097,0.4219],[0.129,0.7812,0.1774,0.7969],[0.5968,0.5156,0.6129,0.5312],
      [0.6774,0.8281,0.6935,0.870],[0.5968,0.0781,0.6129,0.1094],[0.6935,0.0781,0.7097,0.1094],
      [0.4032,0.1094,0.4355,0.125],[0.2097,0.1094,0.228,0.130],[0.2097,0.211,0.236,0.228],
      [0.3871,0.3281,0.4032,0.3594],[0.6129,0.375,0.629,0.408],[0.174,0.4062,0.1935,0.430],
      [0.6935,0.4844,0.7097,0.5156],[0.8226,0.8125,0.8548,0.8281],[0.366,0.211,0.3871,0.228],
      [0.7742,0.3594,0.7903,0.375],
    ],
    windows: [
      [0.129,0.872,0.387,0.886],[0.226,0.109,0.387,0.125],[0.693,0.856,0.807,0.870],
      [0.610,0.078,0.696,0.090],[0.436,0.109,0.516,0.125],[0.464,0.742,0.556,0.758],
      [0.387,0.797,0.403,0.875],[0.790,0.357,0.855,0.372],[0.129,0.406,0.174,0.422],
    ],
    furniture: [
      [0.132,0.492,0.002,0.212,0.520,0.036,'#0ea5e9','#0369a1'],
      [0.140,0.565,0.002,0.205,0.720,0.026,'#475569','#334155'],
      [0.140,0.565,0.026,0.160,0.720,0.040,'#64748b','#475569'],
      [0.205,0.675,0.002,0.250,0.720,0.024,'#475569','#334155'],
      [0.228,0.605,0.002,0.285,0.650,0.018,'#785a40','#543c29'],
      [0.348,0.575,0.002,0.382,0.705,0.022,'#334155','#1e293b'],
      [0.265,0.285,0.002,0.338,0.365,0.028,'#8c6239','#5d4024'],
      [0.465,0.130,0.002,0.514,0.345,0.032,'#64748b','#475569'],
      [0.405,0.130,0.002,0.465,0.175,0.032,'#64748b','#475569'],
      [0.715,0.130,0.002,0.755,0.225,0.028,'#a16207','#713f12'],
      [0.715,0.260,0.002,0.755,0.345,0.028,'#a16207','#713f12'],
      [0.540,0.132,0.002,0.628,0.265,0.022,'#cbd5e1','#94a3b8'],
      [0.545,0.132,0.022,0.622,0.155,0.038,'#92400e','#78350f'],
      [0.455,0.555,0.002,0.585,0.680,0.022,'#cbd5e1','#94a3b8'],
      [0.455,0.555,0.022,0.585,0.575,0.038,'#78350f','#5c280b'],
      [0.405,0.540,0.002,0.440,0.700,0.068,'#6b4f35','#4a3623'],
      [0.665,0.570,0.002,0.805,0.710,0.024,'#e2e8f0','#94a3b8'],
      [0.665,0.570,0.024,0.805,0.592,0.042,'#78350f','#5c280b'],
      [0.818,0.540,0.002,0.852,0.720,0.070,'#6b4f35','#4a3623'],
      [0.818,0.435,0.002,0.852,0.510,0.030,'#cbd5e1','#64748b'],
      [0.768,0.375,0.002,0.850,0.425,0.008,'#1e3a5f','#0f2540'],
    ],
  };

  // Extra CSS injected cleanly once
  const style = document.createElement('style');
  style.textContent = `
    #modalBox { width: min(1180px, 96vw) !important; height: min(760px, 92vh) !important; max-height: 92vh !important; }
    .modal-body { padding: 14px 16px !important; display: flex; flex-direction: column; min-height: 0; }
    .m-head-pills { display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
    .m-pill { padding:4px 10px; border-radius:999px; font-size:12px; font-weight:600; border:1px solid rgba(255,255,255,.14); background:rgba(255,255,255,.06); color:#e2e8f0; }
    .m-pill.blue { background:rgba(56,189,248,.16); border-color:rgba(56,189,248,.4); color:#bae6fd; }
    .m-pill.green { background:rgba(34,197,94,.16); border-color:rgba(34,197,94,.42); color:#86efac; }
    .m-pill.amber { background:rgba(245,158,11,.18); border-color:rgba(245,158,11,.45); color:#fde68a; }
    .m-pill.coral { background:rgba(249,115,22,.22); border-color:rgba(251,146,60,.55); color:#fed7aa; }
    .split-3d { display:grid; grid-template-columns:minmax(0,1fr) 310px; gap:12px; flex:1; min-height:0; }
    .stage-3d { position:relative; border-radius:14px; border:1px solid rgba(255,255,255,.1); background:radial-gradient(circle at 50% 45%,#151b26 0%,#0b0d12 100%); overflow:hidden; min-height:420px; }
    .stage-3d canvas { width:100%; height:100%; display:block; cursor:grab; }
    .stage-3d canvas:active { cursor:grabbing; }
    .stage-hud { position:absolute; left:12px; bottom:12px; padding:5px 11px; border-radius:999px; background:rgba(10,13,20,.78); border:1px solid rgba(255,255,255,.14); font-size:11.5px; color:#cbd5e1; pointer-events:none; }
    .side-3d { display:flex; flex-direction:column; gap:9px; min-height:0; background:#151922; border:1px solid rgba(255,255,255,.09); border-radius:14px; padding:12px; overflow:hidden; }
    .lamp-list { flex:1; overflow-y:auto; display:flex; flex-direction:column; gap:6px; padding-right:2px; }
    .lamp-row { display:flex; align-items:center; justify-content:space-between; padding:8px 11px; border-radius:10px; border:1px solid rgba(255,255,255,.09); background:rgba(255,255,255,.035); cursor:pointer; font-size:13px; color:#e2e8f0; }
    .lamp-row.on { background:rgba(245,158,11,.18); border-color:rgba(251,191,36,.5); color:#fef3c7; font-weight:600; }
    .sw-toggle { position:relative; width:40px; height:22px; border-radius:999px; background:#3b3844; border:1px solid rgba(255,255,255,.16); flex:none; transition:background .15s; cursor:pointer; }
    .sw-toggle::after { content:""; position:absolute; top:2px; left:2px; width:16px; height:16px; border-radius:50%; background:#a8a2b3; transition:transform .15s, background .15s; }
    .sw-toggle.on { background:#a882f8; border-color:#c4b5fd; }
    .sw-toggle.on::after { transform:translateX(18px); background:#231347; }
    .ha-layout { display:grid; grid-template-columns:210px minmax(0,1fr); gap:12px; flex:1; min-height:0; }
    .ha-rooms { display:flex; flex-direction:column; gap:6px; background:#151922; border:1px solid rgba(255,255,255,.09); border-radius:12px; padding:10px; overflow-y:auto; }
    .room-btn { display:flex; justify-content:space-between; align-items:center; padding:8px 10px; border-radius:9px; border:1px solid rgba(255,255,255,.08); background:rgba(255,255,255,.03); color:#dce4f0; font-size:12.5px; cursor:pointer; }
    .room-btn.active { border-color:#38bdf8; background:rgba(56,189,248,.14); color:#fff; font-weight:600; }
    .ha-grid4 { display:grid; grid-template-columns:repeat(4, minmax(0,1fr)); gap:8px; }
    .ha-card { padding:10px 11px; border-radius:11px; border:1px solid rgba(255,255,255,.09); background:#181d27; display:flex; align-items:center; justify-content:space-between; gap:8px; }
    .ha-card.on { border-color:rgba(34,197,94,.55); background:rgba(20,42,33,.65); }
    .kpi4 { display:grid; grid-template-columns:repeat(4, minmax(0,1fr)); gap:10px; margin-bottom:12px; }
    .kpi { border-radius:12px; padding:11px 14px; border:1px solid rgba(255,255,255,.12); background:rgba(255,255,255,.035); }
    .kpi.green { background:rgba(16,40,30,.75); border-color:rgba(34,197,94,.45); }
    .kpi.blue { background:rgba(16,34,48,.75); border-color:rgba(56,189,248,.45); }
    .kpi.amber { background:rgba(46,35,16,.75); border-color:rgba(245,158,11,.45); }
    .kpi.purple { background:rgba(34,26,52,.75); border-color:rgba(167,139,250,.45); }
    .kpi .k { font-size:11.5px; color:#9aa7bc; }
    .kpi .v { font-size:24px; font-weight:700; margin-top:4px; font-variant-numeric:tabular-nums; }
    .kpi .s { font-size:11.5px; color:#94a3b8; margin-top:3px; }
    .en-layout { display:grid; grid-template-columns:300px minmax(0,1fr); gap:12px; flex:1; min-height:0; }
    .en-grid2 { display:grid; grid-template-columns:repeat(2, minmax(0,1fr)); gap:8px; align-content:start; overflow-y:auto; }
    .wx-layout { display:grid; grid-template-columns:360px minmax(0,1fr); gap:12px; flex:1; min-height:0; overflow-y:auto; }
    .wx-days { display:grid; grid-template-columns:repeat(7, minmax(0,1fr)); gap:6px; }
    .wx-day { padding:10px 4px; border-radius:11px; border:1px solid rgba(255,255,255,.1); background:rgba(255,255,255,.03); text-align:center; cursor:pointer; }
    .wx-day.active { border-color:#38bdf8; background:rgba(56,189,248,.16); }
    .wx-hrs { display:flex; gap:6px; margin-top:8px; overflow-x:auto; padding-bottom:6px; scrollbar-width:thin; }
    .wx-hrs .wx-day { flex:0 0 66px; }
    .cal-layout { display:grid; grid-template-columns:minmax(0,1.55fr) minmax(0,1fr); gap:12px; flex:1; min-height:0; }
    .cal-mgrid { display:grid; grid-template-columns:repeat(7, 1fr); gap:6px; }
    .cal-mcell { min-height:68px; border-radius:11px; background:#1c212b; border:1px solid rgba(255,255,255,.06); display:flex; flex-direction:column; align-items:center; justify-content:center; gap:3px; cursor:pointer; }
    .cal-mcell.today { background:rgba(56,189,248,.22); border-color:#38bdf8; }
    .cal-mcell.sel { border-color:#a78bfa; box-shadow:inset 0 0 0 1px #a78bfa; }
    .cal-mcell.other { opacity:.35; }
    .cal-mcell .g { font-size:16px; font-weight:700; }
    .cal-mcell .l { font-size:11px; color:#9aa7bc; }
    .cal-mcell.term .l, .cal-mcell.fest .l { color:#fbbf24; font-weight:600; }
    .set-layout { display:grid; grid-template-columns:190px minmax(0,1fr); gap:14px; flex:1; min-height:0; }
    .set-nav { display:flex; flex-direction:column; gap:6px; border-right:1px solid rgba(255,255,255,.08); padding-right:10px; }
    .set-btn { text-align:left; padding:9px 12px; border-radius:9px; border:1px solid transparent; background:transparent; color:#cbd5e1; font-size:13px; cursor:pointer; }
    .set-btn.active { background:rgba(59,130,246,.2); border-color:rgba(59,130,246,.45); color:#fff; font-weight:600; }
    .preset-row { display:flex; gap:6px; flex-wrap:wrap; margin:8px 0; }
    .pchip { padding:5px 11px; border-radius:8px; border:1px solid rgba(255,255,255,.14); background:rgba(255,255,255,.04); color:#e2e8f0; font-size:12px; cursor:pointer; }
    .pchip.active { background:rgba(168,130,248,.25); border-color:#c4b5fd; color:#fff; font-weight:600; }
    .range-slider { width:100%; accent-color:#a882f8; cursor:pointer; height:24px; }
  `;
  document.head.appendChild(style);

  // State shared across modals
  const st3d = { mode: '3d', yaw: -0.49, pitch: 0.66, zoom: 1.0, showLabels: true, lamps: [] };
  const haState = { room: 'ALL', filter: 'ALL', q: '', showEid: false, pinned: new Set() };
  let appCat = 'heater';
  let wxSelDay = 0;
  let histShowHum = false;
  let histPointsCache = null;
  let pveSelNode = 'ALL';
  let pveRunningOnly = false;
  let nasSection = 'ALL';
  let calSelDate = '';
  let deskTimer = { sec: 0, id: null, label: '' };
  let setTab = 'layout';

  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const $ = id => document.getElementById(id);
  const api = p => (window._fpApi ? window._fpApi(p) : p);

  // Expose helper from main script cleanly
  function getCtx() {
    return window._fpCtx || {};
  }

  function inferRoom(name) {
    const rooms = ['主卧','二楼主卧','小屋','奶奶屋','客厅','餐厅','厨房','厕所','主卫','卫生间','大阳台','小阳台','走廊','玄关','次卧','书房'];
    for (const r of rooms) if (String(name || '').includes(r)) return r;
    return '其他';
  }

  // ===== TRUE 3D CANVAS ENGINE (Z-up right-handed, back-to-front painter's order) =====
  function project3D(x, y, z, w, h) {
    const dx = x - FP3D.cx;
    const dy = y - FP3D.cy;
    const cy = Math.cos(st3d.yaw), sy = Math.sin(st3d.yaw);
    const cp = Math.cos(st3d.pitch), sp = Math.sin(st3d.pitch);
    const rx = dx * cy - dy * sy;
    const ry = dx * sy + dy * cy;
    // Larger `depth` = closer to viewer (south/front & top)
    const depth = ry * cp + z * sp;
    // Screen Y: smaller = UP on screen, so subtract z * cp to extrude UP cleanly
    const screenY = ry * sp - z * cp;
    const baseScale = Math.min(w, h) * 1.18 * st3d.zoom;
    const persp = 2.6 / (2.6 - depth * 0.52);
    return { x: w * 0.5 + rx * baseScale * persp, y: h * 0.56 + screenY * baseScale * persp, depth, s: persp };
  }

  function drawBox3D(ctx, b, w, h, topCol, sideCol, edgeCol, alpha = 1) {
    const [x0, y0, z0, x1, y1, z1] = b;
    const pts = [
      project3D(x0,y0,z0,w,h), project3D(x1,y0,z0,w,h), project3D(x1,y1,z0,w,h), project3D(x0,y1,z0,w,h),
      project3D(x0,y0,z1,w,h), project3D(x1,y0,z1,w,h), project3D(x1,y1,z1,w,h), project3D(x0,y1,z1,w,h),
    ];
    const faces = [
      { idx: [0,1,5,4], col: sideCol },
      { idx: [1,2,6,5], col: sideCol },
      { idx: [2,3,7,6], col: sideCol },
      { idx: [3,0,4,7], col: sideCol },
      { idx: [4,5,6,7], col: topCol },
    ];
    // Draw farthest face first, closest face last (ascending depth)
    faces.sort((a, c) => (a.idx.reduce((s,i)=>s+pts[i].depth,0)/4) - (c.idx.reduce((s,i)=>s+pts[i].depth,0)/4));
    ctx.save();
    ctx.globalAlpha = alpha;
    faces.forEach(f => {
      ctx.beginPath();
      ctx.moveTo(pts[f.idx[0]].x, pts[f.idx[0]].y);
      for (let i = 1; i < 4; i++) ctx.lineTo(pts[f.idx[i]].x, pts[f.idx[i]].y);
      ctx.closePath();
      ctx.fillStyle = f.col;
      ctx.fill();
      if (edgeCol) { ctx.strokeStyle = edgeCol; ctx.lineWidth = 0.85; ctx.stroke(); }
    });
    ctx.restore();
  }

  function render3DCanvas(canvas, elements) {
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    const w = Math.max(300, rect.width), h = Math.max(240, rect.height);
    canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr);
    const ctx = canvas.getContext('2d');
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, w, h);

    // Subtle base grid plate
    const bPts = [project3D(0.08,0.06,0,w,h),project3D(0.90,0.06,0,w,h),project3D(0.90,0.91,0,w,h),project3D(0.08,0.91,0,w,h)];
    ctx.beginPath(); bPts.forEach((p,i)=> i?ctx.lineTo(p.x,p.y):ctx.moveTo(p.x,p.y)); ctx.closePath();
    ctx.fillStyle = '#121824'; ctx.fill(); ctx.strokeStyle = 'rgba(125,211,252,0.22)'; ctx.lineWidth = 1; ctx.stroke();

    // Room floor plates
    FP3D.rooms.forEach(([nm, x0, y0, x1, y1, col]) => {
      const ps = [project3D(x0,y0,0.001,w,h),project3D(x1,y0,0.001,w,h),project3D(x1,y1,0.001,w,h),project3D(x0,y1,0.001,w,h)];
      ctx.beginPath(); ps.forEach((p,i)=> i?ctx.lineTo(p.x,p.y):ctx.moveTo(p.x,p.y)); ctx.closePath();
      ctx.fillStyle = col; ctx.fill(); ctx.strokeStyle = 'rgba(148,163,184,0.18)'; ctx.lineWidth = 0.7; ctx.stroke();
    });

    // Warm light pools on floor for ON lamps
    elements.forEach(el => {
      if (!el.on) return;
      const lx = parseFloat(el.left) / 100, ly = parseFloat(el.top) / 100;
      const p = project3D(lx, ly, 0.004, w, h);
      const r = 78 * st3d.zoom * p.s;
      const g = ctx.createRadialGradient(p.x, p.y, 4, p.x, p.y, r);
      g.addColorStop(0, 'rgba(251,191,36,0.42)');
      g.addColorStop(1, 'rgba(251,191,36,0)');
      ctx.fillStyle = g; ctx.beginPath(); ctx.arc(p.x, p.y, r, 0, Math.PI * 2); ctx.fill();
    });

    // Depth-sorted drawable prisms using exact 3D centroid depth (ascending = back-to-front)
    const items = [];
    const addBox = (bx, top, side, edge, alpha) => {
      const cx = (bx[0]+bx[3])/2, cy = (bx[1]+bx[4])/2, cz = (bx[2]+bx[5])/2;
      items.push({ depth: project3D(cx, cy, cz, w, h).depth, fn: () => drawBox3D(ctx, bx, w, h, top, side, edge, alpha) });
    };
    FP3D.furniture.forEach(f => addBox([f[0],f[1],f[2],f[3],f[4],f[5]], f[6], f[7], 'rgba(255,255,255,0.14)', 1));
    FP3D.walls.forEach(wa => addBox([wa[0],wa[1],0,wa[2],wa[3],0.092], '#475569', '#283548', 'rgba(125,211,252,0.34)', 0.96));
    FP3D.windows.forEach(wi => {
      addBox([wi[0],wi[1],0,wi[2],wi[3],0.026], '#3b4a62', '#222e42', 'rgba(125,211,252,0.3)', 1);
      addBox([wi[0],wi[1],0.026,wi[2],wi[3],0.088], 'rgba(103,232,249,0.68)', 'rgba(56,189,248,0.45)', 'rgba(186,230,253,0.75)', 0.85);
    });
    items.sort((a, b) => a.depth - b.depth);
    items.forEach(it => it.fn());

    // Project interactive lamps above walls (back-to-front)
    st3d.lamps = elements.map(el => {
      const lx = parseFloat(el.left) / 100, ly = parseFloat(el.top) / 100;
      const p = project3D(lx, ly, 0.112, w, h);
      return { el, x: p.x, y: p.y, depth: p.depth };
    }).sort((a, b) => a.depth - b.depth);
    st3d.lamps.forEach(({ el, x, y }) => {
      if (el.on) {
        const g = ctx.createRadialGradient(x, y, 2, x, y, 28);
        g.addColorStop(0, 'rgba(253,224,71,0.9)'); g.addColorStop(1, 'rgba(251,191,36,0)');
        ctx.fillStyle = g; ctx.beginPath(); ctx.arc(x, y, 28, 0, Math.PI * 2); ctx.fill();
      }
      ctx.beginPath(); ctx.arc(x, y, 13, 0, Math.PI * 2);
      ctx.fillStyle = el.on ? '#fbbf24' : 'rgba(20,25,36,0.9)';
      ctx.fill(); ctx.strokeStyle = el.on ? '#fef9c3' : 'rgba(148,163,184,0.65)'; ctx.lineWidth = 1.5; ctx.stroke();
      ctx.fillStyle = el.on ? '#111827' : '#e2e8f0';
      ctx.font = 'bold 12px sans-serif'; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText('💡', x, y + 0.5);
      if (st3d.showLabels) {
        const txt = el.name || '';
        ctx.font = '600 10.5px sans-serif';
        const tw = ctx.measureText(txt).width + 8;
        let lxOff = 0, lyOff = 15;
        if (txt.includes('小阳台')) { lyOff = -28; lxOff = -12; }
        else if (txt.includes('餐厅吸顶')) { lyOff = -28; lxOff = 18; }
        ctx.fillStyle = 'rgba(10,13,20,0.9)';
        ctx.fillRect(x + lxOff - tw/2, y + lyOff, tw, 16);
        ctx.fillStyle = el.on ? '#fde68a' : '#dbe4f0';
        ctx.fillText(txt, x + lxOff, y + lyOff + 8.5);
      }
    });

    const hud = $('hud3d');
    if (hud) {
      const degY = Math.round(st3d.yaw * 180 / Math.PI);
      const degP = Math.round(st3d.pitch * 180 / Math.PI);
      hud.textContent = `真 3D 矢量建筑模型 · 拖拽旋转 360° (方位 ${degY}° · 俯仰 ${degP}° · ${st3d.zoom.toFixed(1)}x)`;
    }
  }

  // ===== 1. 3D Floorplan Modal =====
  function renderFloorplan3D() {
    const c = getCtx();
    const h = c.getHaos() || {};
    const w = c.getWeather() || {};
    const e = c.getEnergy() || {};
    const els = (h.floorplan && h.floorplan.elements) || [];
    const onCnt = els.filter(x => x.on).length;
    $('modalTitle').innerHTML = `💡 全屋 3D 立体控灯 <span class="m-pill ${onCnt?'amber':'blue'}">${onCnt ? '亮 '+onCnt : '全灭'} (${els.length})</span> <span class="m-pill green">⚡ ${Math.round(e.total_power_w || 0)}W</span>`;
    $('modalTabs').innerHTML = `
      <button class="mtab ${st3d.mode==='3d'?'active':''}" onclick="fp3dAction('mode3d')">真 3D 立体</button>
      <button class="mtab ${st3d.mode==='2d'?'active':''}" onclick="fp3dAction('mode2d')">2D 平面</button>
      ${st3d.mode==='2d' ? `<button class="mtab ${(st3d.theme2d||'orig')==='orig'?'active':''}" onclick="fp3dAction('t_orig')">原彩</button><button class="mtab ${st3d.theme2d==='blueprint'?'active':''}" onclick="fp3dAction('t_blueprint')">蓝图</button><button class="mtab ${st3d.theme2d==='warm'?'active':''}" onclick="fp3dAction('t_warm')">暖金</button>` : `<button class="mtab" onclick="fp3dAction('zoomOut')">缩小</button><button class="mtab" onclick="fp3dAction('zoomIn')">放大</button><button class="mtab" onclick="fp3dAction('reset')">回正</button>`}
      <button class="mtab ${st3d.showLabels?'active':''}" onclick="fp3dAction('labels')">标签</button>`;

    const lampRows = els.map(el => `
      <div class="lamp-row ${el.on?'on':''}" onclick="haosToggle('${esc(el.entity_id)}')">
        <span>💡 ${esc(el.name)}</span><span>${el.on ? '开启' : '关闭'}</span>
      </div>`).join('');

    const fpFilter = st3d.theme2d === 'blueprint'
      ? 'filter:grayscale(1) sepia(1) hue-rotate(175deg) saturate(2.5) brightness(0.88) contrast(1.12);'
      : (st3d.theme2d === 'warm' ? 'filter:sepia(0.55) brightness(0.95) contrast(1.08);' : '');
    const leftHtml = st3d.mode === '3d'
      ? `<div class="stage-3d"><canvas id="cv3d"></canvas><div class="stage-hud" id="hud3d">加载 3D 模型…</div></div>`
      : `<div class="stage-3d" style="display:flex;align-items:center;justify-content:center;padding:8px">
          <div class="fp-wrap"><img src="${esc(api('/display/hub/floorplan-img'))}" style="${fpFilter}" alt="户型图"/>
            ${els.map(el => `<button class="fp-dot ${el.on?'on':''}" style="top:${esc(el.top)};left:${esc(el.left)}" onclick="haosToggle('${esc(el.entity_id)}')" title="${esc(el.name)}">${esc(st3d.showLabels ? el.name.slice(0,3) : '💡')}</button>`).join('')}
          </div></div>`;

    $('modalBody').innerHTML = `
      <div class="split-3d">
        ${leftHtml}
        <div class="side-3d">
          <div style="font-size:13px;font-weight:700;color:#38bdf8">快速情景与一键操作</div>
          <div class="grid2">
            <button class="mbtn" onclick="fp3dScene('all_off')">全关 (0)</button>
            <button class="mbtn" onclick="fp3dScene('cinema')">影院灯带</button>
            <button class="mbtn" onclick="fp3dScene('night')">起夜通道</button>
            <button class="mbtn" onclick="fp3dScene('all_on')">全开 (${els.length})</button>
          </div>
          <div style="padding:8px 10px;border-radius:9px;background:rgba(56,189,248,.10);border:1px solid rgba(56,189,248,.22);font-size:12.5px;color:#dbe4f0">
            室内 ${w.indoor_temp ?? '--'}°C · ${w.indoor_humidity ?? '--'}% · 室外 ${w.outdoor_temp ?? '--'}°C
          </div>
          <div style="font-size:12.5px;font-weight:600;color:#cbd5e1">全部灯具开关 (${els.length})</div>
          <div class="lamp-list">${lampRows}</div>
        </div>
      </div>`;

    if (st3d.mode === '3d') {
      const cv = $('cv3d');
      render3DCanvas(cv, els);
      let dragging = false, moved = false, lx = 0, ly = 0;
      cv.onpointerdown = ev => { dragging = true; moved = false; lx = ev.clientX; ly = ev.clientY; cv.setPointerCapture(ev.pointerId); };
      cv.onpointermove = ev => {
        if (!dragging) return;
        const dx = ev.clientX - lx, dy = ev.clientY - ly;
        if (Math.abs(dx) + Math.abs(dy) > 3) moved = true;
        lx = ev.clientX; ly = ev.clientY;
        st3d.yaw -= dx * 0.008;
        st3d.pitch = Math.max(0.18, Math.min(1.42, st3d.pitch + dy * 0.006));
        render3DCanvas(cv, els);
      };
      cv.onpointerup = ev => {
        dragging = false;
        if (!moved) {
          const r = cv.getBoundingClientRect();
          const mx = ev.clientX - r.left, my = ev.clientY - r.top;
          const hit = st3d.lamps.find(lp => Math.hypot(lp.x - mx, lp.y - my) <= 22);
          if (hit) window.haosToggle(hit.el.entity_id);
        }
      };
      cv.onwheel = ev => {
        ev.preventDefault();
        st3d.zoom = Math.max(0.65, Math.min(2.2, st3d.zoom * (ev.deltaY > 0 ? 0.92 : 1.09)));
        render3DCanvas(cv, els);
      };
    }
  }

  window.fp3dAction = act => {
    if (act === 'mode3d') st3d.mode = '3d';
    else if (act === 'mode2d') st3d.mode = '2d';
    else if (act === 'zoomIn') st3d.zoom = Math.min(2.2, st3d.zoom * 1.15);
    else if (act === 'zoomOut') st3d.zoom = Math.max(0.65, st3d.zoom / 1.15);
    else if (act === 'reset') { st3d.yaw = -0.49; st3d.pitch = 0.66; st3d.zoom = 1.0; }
    else if (act === 'labels') st3d.showLabels = !st3d.showLabels;
    else if (act === 't_orig') st3d.theme2d = 'orig';
    else if (act === 't_blueprint') st3d.theme2d = 'blueprint';
    else if (act === 't_warm') st3d.theme2d = 'warm';
    renderFloorplan3D();
  };
  window.fp3dScene = async scene => {
    const h = getCtx().getHaos() || {};
    const els = (h.floorplan && h.floorplan.elements) || [];
    for (const el of els) {
      const dom = el.entity_id.split('.')[0];
      let want = null;
      if (scene === 'all_off') want = el.on ? 'turn_off' : null;
      else if (scene === 'all_on') want = !el.on ? 'turn_on' : null;
      else if (scene === 'cinema') want = el.name.includes('灯带') ? 'turn_on' : (el.on ? 'turn_off' : null);
      else if (scene === 'night') want = (el.name.includes('走廊') || el.name.includes('玄关') || el.name.includes('厕所')) ? 'turn_on' : (el.on ? 'turn_off' : null);
      if (want) fetch(api('/display/hub/haos/call'), { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({ domain: dom, service: want, entity_id: el.entity_id }) }).catch(()=>{});
    }
    setTimeout(() => getCtx().refreshHaos?.().then(() => renderFloorplan3D()), 900);
  };

  // ===== 2. HAOS Full Console Modal =====
  function renderHaosConsole() {
    const h = getCtx().getHaos() || {};
    const w = getCtx().getWeather() || {};
    const e = getCtx().getEnergy() || {};
    const cfg = getCtx().getCfg() || {};
    haState.pinned = new Set(cfg.pinnedEntityIds || []);
    const all = [
      ...(h.lights||[]), ...(h.switches||[]), ...(h.climates||[]), ...(h.fans||[]),
    ].map(x => ({ ...x, room: inferRoom(x.name) }));
    const onAll = all.filter(x => x.state === 'on').length;
    $('modalTitle').innerHTML = `🏠 HAOS / 米家全屋控制台 <span class="m-pill amber">● 在线 ${all.length} · 运行 ${onAll}</span> <span class="m-pill blue">室内 ${w.indoor_temp??'--'}° · 室外 ${w.outdoor_temp??'--'}°</span> <span class="m-pill green">⚡ ${Math.round(e.total_power_w||0)}W</span>`;
    $('modalTabs').innerHTML = `
      <button class="mtab" onclick="openModal('haos','floorplan')">💡 3D灯光户型图</button>
      <button class="mtab" onclick="setAppCat('heater');openModal('appliances')">⚙ 家电精控中心</button>
      <button class="mtab" onclick="setAppCat('rules');openModal('appliances')">📣 小爱 / Assist (${(h.speakers||[]).length})</button>
      <button class="mtab" onclick="setAppCat('cameras');openModal('appliances')">📷 监控快照 (${(h.cameras||[]).length})</button>
      <button class="mtab ${haState.showEid?'active':''}" onclick="haToggleEid()">显示实体ID</button>`;

    const roomMap = {};
    all.forEach(x => {
      if (!roomMap[x.room]) roomMap[x.room] = { tot: 0, on: 0 };
      roomMap[x.room].tot++; if (x.state === 'on') roomMap[x.room].on++;
    });
    const rooms = Object.entries(roomMap).sort((a,b) => b[1].tot - a[1].tot);

    const kw = haState.q.toLowerCase();
    let list = all.filter(x => {
      if (haState.room !== 'ALL' && x.room !== haState.room) return false;
      if (haState.filter === 'ON' && x.state !== 'on') return false;
      if (haState.filter === 'PIN' && !haState.pinned.has(x.entity_id)) return false;
      if (haState.filter === 'LIGHT' && x.domain !== 'light') return false;
      if (haState.filter === 'SW' && x.domain !== 'switch') return false;
      if (haState.filter === 'CLIM' && !['climate','fan'].includes(x.domain)) return false;
      if (kw && !x.name.toLowerCase().includes(kw) && !x.entity_id.toLowerCase().includes(kw)) return false;
      return true;
    });

    const det = h.details || {};
    const appBar = [
      det.washer?.present ? `<button class="pchip" onclick="setAppCat('washer');openModal('appliances')">洗衣机 ${esc(zhState(det.washer.state))}</button>` : '',
      det.heater?.present ? `<button class="pchip" onclick="setAppCat('heater');openModal('appliances')">燃气热水器 ${det.heater.target_temp!=null?Math.round(det.heater.target_temp)+'°C':'待机'}</button>` : '',
      det.bath?.present ? `<button class="pchip" onclick="setAppCat('bath');openModal('appliances')">卫生间浴霸 ${det.bath.temperature!=null?det.bath.temperature+'°C':'待机'}</button>` : '',
      det.hood?.present ? `<button class="pchip" onclick="setAppCat('hood');openModal('appliances')">净烟机 PM2.5 ${det.hood.pm25??'--'}</button>` : '',
    ].filter(Boolean).join('');

    $('modalBody').innerHTML = `
      <div class="ha-layout">
        <div class="ha-rooms">
          <input id="haSearch" type="text" value="${esc(haState.q)}" placeholder="搜房间 / 设备…" style="height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.12);color:#fff;padding:0 10px;font-size:12.5px"/>
          <div style="font-size:11.5px;color:#38bdf8;margin-top:4px">房间分区</div>
          <button class="room-btn ${haState.room==='ALL'?'active':''}" onclick="haSetRoom('ALL')"><span>全部房间</span><span>开${onAll}/${all.length}</span></button>
          ${rooms.map(([r, st]) => `<button class="room-btn ${haState.room===r?'active':''}" onclick="haSetRoom('${esc(r)}')"><span>${esc(r)}</span><span style="color:${st.on?'#fbbf24':'#94a3b8'}">${st.on?`开${st.on}/${st.tot}`:st.tot}</span></button>`).join('')}
          <button class="mbtn danger" style="margin-top:auto" onclick="haTurnOffAll(${onAll})">⏻ 全屋关灯/开关 (${onAll})</button>
        </div>
        <div style="display:flex;flex-direction:column;gap:8px;min-height:0">
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center">
            ${[['ALL',`全部 (${all.length})`],['ON',`已开启 (${onAll})`],['PIN',`已固定 (${haState.pinned.size})`],['LIGHT','灯具'],['SW','开关插座'],['CLIM','空调/风扇']].map(([k,l]) => `<button class="pchip ${haState.filter===k?'active':''}" onclick="haSetFilter('${k}')">${l}</button>`).join('')}
            ${haState.room !== 'ALL' && (roomMap[haState.room]?.on || 0) > 0 ? `<button class="mbtn danger" style="margin-left:auto;padding:3px 9px;font-size:11.5px" onclick="haTurnOffRoom('${esc(haState.room)}',${roomMap[haState.room].on})">关闭「${esc(haState.room)}」(${roomMap[haState.room].on})</button>` : ''}
          </div>
          ${appBar ? `<div style="display:flex;gap:6px;flex-wrap:wrap">${appBar}</div>` : ''}
          <div style="overflow-y:auto;flex:1">
            <div class="ha-grid4">
              ${list.slice(0, 120).map(x => {
                const isOn = x.state === 'on';
                const pinned = haState.pinned.has(x.entity_id);
                const brHtml = (x.domain === 'light' && isOn && x.brightness_pct != null)
                  ? `<div style="margin-top:4px"><input class="range-slider" type="range" min="1" max="100" value="${Math.max(1,Math.min(100,Number(x.brightness_pct)||50))}" style="margin:2px 0" onchange="haosCall('light','turn_on','${esc(x.entity_id)}',{brightness_pct:Number(this.value)})"/><div style="display:flex;gap:3px">${[20,60,100].map(p=>`<button class="pchip" style="padding:1px 6px;font-size:10px" onclick="haosCall('light','turn_on','${esc(x.entity_id)}',{brightness_pct:${p}})">${p}%</button>`).join('')}</div></div>`
                  : '';
                return `<div class="ha-card ${isOn?'on':''}" style="flex-direction:column;align-items:stretch;gap:4px">
                  <div style="display:flex;align-items:center;justify-content:space-between;gap:6px">
                    <div style="min-width:0">
                      <div style="font-size:12.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap" title="${esc(x.name)}">${esc(x.name)}</div>
                      <div style="font-size:11px;color:${isOn?'#4ade80':'#94a3b8'}">${haState.showEid ? esc(x.entity_id) : (isOn ? (x.brightness_pct!=null?`亮 ${x.brightness_pct}%`:'运行中') : '已关闭')}</div>
                    </div>
                    <div style="display:flex;align-items:center;gap:5px;flex:none">
                      <span title="固定到底栏" style="cursor:pointer;opacity:${pinned?1:0.35};font-size:12px" onclick="haTogglePin('${esc(x.entity_id)}')">📌</span>
                      <div class="sw-toggle ${isOn?'on':''}" onclick="haosToggle('${esc(x.entity_id)}')"></div>
                    </div>
                  </div>${brHtml}
                </div>`;
              }).join('')}
            </div>
          </div>
        </div>
      </div>`;
    const inp = $('haSearch');
    if (inp) inp.oninput = () => {
      const pos = inp.selectionStart ?? inp.value.length;
      haState.q = inp.value; renderHaosConsole();
      const ni = $('haSearch'); if (ni) { ni.focus(); try { ni.setSelectionRange(pos, pos); } catch {} }
    };
  }
  window.haSetRoom = r => { haState.room = r; renderHaosConsole(); };
  window.haSetFilter = f => { haState.filter = f; renderHaosConsole(); };
  window.haToggleEid = () => { haState.showEid = !haState.showEid; renderHaosConsole(); };
  window.haTurnOffRoom = async (room, cnt) => {
    if (!room || !cnt) return;
    if (!confirm(`确认关闭「${room}」当前开启的 ${cnt} 个设备？`)) return;
    const h = getCtx().getHaos() || {};
    const targets = [...(h.lights||[]), ...(h.switches||[]), ...(h.fans||[])].filter(x => x.state === 'on' && inferRoom(x.name) === room);
    for (const x of targets) {
      fetch(api('/display/hub/haos/call'), { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({ domain: x.domain, service: 'turn_off', entity_id: x.entity_id }) }).catch(()=>{});
    }
    window.toast?.(`正在关闭「${room}」${targets.length} 个设备…`);
    setTimeout(() => getCtx().refreshHaos?.().then(() => renderHaosConsole()), 900);
  };
  window.haTurnOffAll = async cnt => {
    if (!cnt) return;
    if (!confirm(`确认关闭当前开启的 ${cnt} 个设备？`)) return;
    const h = getCtx().getHaos() || {};
    const targets = [...(h.lights||[]), ...(h.switches||[])].filter(x => x.state === 'on');
    for (const x of targets) {
      fetch(api('/display/hub/haos/call'), { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({ domain: x.domain, service: 'turn_off', entity_id: x.entity_id }) }).catch(()=>{});
    }
    window.toast?.(`正在关闭 ${targets.length} 个设备…`);
    setTimeout(() => getCtx().refreshHaos?.().then(() => renderHaosConsole()), 900);
  };
  window.haTogglePin = eid => {
    const cfg = getCtx().getCfg();
    const arr = Array.isArray(cfg.pinnedEntityIds) ? [...cfg.pinnedEntityIds] : [];
    const idx = arr.indexOf(eid);
    if (idx >= 0) arr.splice(idx, 1); else arr.push(eid);
    cfg.pinnedEntityIds = arr;
    getCtx().saveCfg?.();
    getCtx().refreshHaos?.();
    renderHaosConsole();
  };

  const ST_ZH = { on:'开启', off:'关闭', heat:'制热', cool:'制冷', dry:'除湿', fan_only:'送风', auto:'自动', idle:'待机', playing:'播放中', paused:'暂停', unavailable:'离线', unknown:'未知', heat_cool:'自动温控' };
  const zhState = s => ST_ZH[String(s || '').toLowerCase()] || String(s || '--');

  function aqiColorClass(aqi) {
    const n = Number(aqi);
    if (!isFinite(n)) return 'blue';
    if (n <= 50) return 'green';
    if (n <= 100) return 'amber';
    return 'coral';
  }

  // ===== 3. Appliances Fine Control Modal (1:1 Android appliances-heater.png) =====
  function renderAppliances() {
    const h = getCtx().getHaos() || {};
    const e = getCtx().getEnergy() || {};
    const det = h.details || {};
    const clims = h.climates || [];
    const ht = det.heater || {};
    const ws = det.washer || {};
    const bt = det.bath || {};
    const hd = det.hood || {};
    $('modalTitle').innerHTML = `🌡 家电精细操控中心 <span class="m-pill green">⚡ ${Math.round(e.total_power_w||0)}W</span>`;
    $('modalTabs').innerHTML = '';
    const cats = [
      ['heater',   '🔥 燃气热水器', ht.target_temp != null ? `目标 ${Math.round(ht.target_temp)}°C` : '海尔实时参数'],
      ['climates', '🌡 全屋空调',   `${clims.length} 台 · 分房温控`],
      ['washer',   '🧺 洗衣机',     `${zhState(ws.state)}${ws.washed_times ? ' · 已洗'+ws.washed_times+'次' : ''}`],
      ['bath',     '♨ 卫生间浴霸',  bt.temperature != null ? `${bt.temperature}°C` : '暖风 / 换气'],
      ['hood',     '🍳 净烟机 · 灶具', hd.pm25 != null ? `PM2.5 ${hd.pm25}` : '风量 / 联动'],
      ['media',    '📺 电视 · 音箱', `${(h.media_players||[]).length} 媒体`],
      ['cameras',  '📷 相机 · 快照', `${(h.cameras||[]).length} 路监控`],
      ['logbook',  '🛡 空间 · 流水', '近 12h 活动'],
      ['rules',    '🧠 情景 · 小爱 · Assist', `${(h.scenes||[]).length} 情景`],
    ];
    let rightHtml = '';
    if (appCat === 'heater' && ht.present) {
      const tt = Math.round(ht.target_temp || 42);
      const presets = [[36,'36°C 温凉'],[38,'38°C 夏浴'],[40,'40°C 洗漱'],[42,'42°C 舒适'],[45,'45°C 冬浴'],[48,'48°C 驱寒'],[52,'52°C 厨用']];
      rightHtml = `
        <div class="kpi4" style="margin-bottom:10px">
          <div class="kpi amber"><div class="k">出水温度</div><div class="v" style="color:#fbbf24">${ht.out_water_temp ?? '--'}°C</div></div>
          <div class="kpi blue"><div class="k">进水温度</div><div class="v" style="color:#38bdf8">${ht.in_water_temp ?? '--'}°C</div></div>
          <div class="kpi purple"><div class="k">燃烧火力</div><div class="v" style="color:#fb7185">${esc(ht.fire_pct ?? '0')}%</div></div>
          <div class="kpi green"><div class="k">累计用气 / 水</div><div class="v" style="font-size:15px;color:#4ade80">${esc(ht.total_gas || '--')} / ${esc(ht.total_water || '--')}</div></div>
        </div>
        <div class="ecard" style="margin-bottom:10px">
          <div class="wrow">
            <strong style="color:#fbbf24">目标水温精确设定（32°C ~ 60°C，步进 1°C）</strong>
            <div style="display:flex;align-items:center;gap:8px">
              <button class="mbtn" onclick="haosCall('number','set_value','${esc(ht.target_temp_eid)}',{value:${Math.max(32,tt-1)}})">-1°C</button>
              <strong style="font-size:20px;color:#fbbf24">${tt}°C</strong>
              <button class="mbtn" onclick="haosCall('number','set_value','${esc(ht.target_temp_eid)}',{value:${Math.min(60,tt+1)}})">+1°C</button>
            </div>
          </div>
          <input class="range-slider" type="range" min="32" max="60" value="${tt}" onchange="haosCall('number','set_value','${esc(ht.target_temp_eid)}',{value:Number(this.value)})"/>
          <div class="preset-row">${presets.map(([v,l]) => `<button class="pchip ${tt===v?'active':''}" onclick="haosCall('number','set_value','${esc(ht.target_temp_eid)}',{value:${v}})">${l}</button>`).join('')}</div>
        </div>
        ${ht.scour_options?.length ? `<div class="ecard" style="margin-bottom:10px"><div class="wrow"><strong>海尔燃气热水器 洗浴状态</strong><span style="color:#38bdf8;font-size:12.5px">${esc(ht.scour_mode)}</span></div>
          <div class="preset-row">${ht.scour_options.slice(0,10).map(o => `<button class="pchip ${o===ht.scour_mode?'active':''}" onclick="haosCall('select','select_option','${esc(ht.scour_mode_eid)}',{option:'${esc(o)}'})">${esc(o)}</button>`).join('')}</div></div>` : ''}
        ${ht.pressure_options?.length ? `<div class="ecard" style="margin-bottom:10px"><div class="wrow"><strong>智能增压模式</strong><span style="color:#38bdf8;font-size:12.5px">${esc(ht.pressure_mode)}</span></div>
          <div class="preset-row">${ht.pressure_options.map(o => `<button class="pchip ${o===ht.pressure_mode?'active':''}" onclick="haosCall('select','select_option','${esc(ht.pressure_eid)}',{option:'${esc(o)}'})">${esc(o)}</button>`).join('')}</div></div>` : ''}
        ${ht.curve_options?.length ? `<div class="ecard"><div class="wrow"><strong>设定曲线 ID</strong><span style="color:#38bdf8;font-size:12.5px">${esc(ht.curve_mode)}</span></div>
          <div class="preset-row">${ht.curve_options.map(o => `<button class="pchip ${o===ht.curve_mode?'active':''}" onclick="haosCall('select','select_option','${esc(ht.curve_eid)}',{option:'${esc(o)}'})">${esc(o)}</button>`).join('')}</div></div>` : ''}`;
    } else if (appCat === 'washer' && ws.present) {
      rightHtml = `
        <div class="kpi4" style="grid-template-columns:repeat(3,minmax(0,1fr));margin-bottom:10px">
          <div class="kpi blue"><div class="k">运行状态</div><div class="v" style="color:#38bdf8">${esc(zhState(ws.state))}</div></div>
          <div class="kpi amber"><div class="k">洗涤时长</div><div class="v" style="color:#fbbf24">${ws.wash_time ?? '--'} 分钟</div></div>
          <div class="kpi green"><div class="k">累计洗涤次数</div><div class="v" style="color:#4ade80">${ws.washed_times ?? '--'} 次</div></div>
        </div>
        <div class="ecard"><strong style="margin-bottom:6px">洗衣机快捷控制</strong>
          <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button class="mbtn pri" onclick="haosCall('button','press','${esc(ws.start_eid)}')">▶ 开始洗涤</button>
            <button class="mbtn danger" onclick="haosCall('button','press','${esc(ws.stop_eid)}')">■ 停止洗涤</button>
          </div>
          <div class="hint" style="margin-top:8px">洗涤强度：${esc(ws.wash_level || '--')}</div>
        </div>`;
    } else if (appCat === 'bath' && bt.present) {
      rightHtml = `
        <div class="kpi4" style="grid-template-columns:repeat(2,minmax(0,1fr));margin-bottom:10px">
          <div class="kpi amber"><div class="k">卫生间浴霸温度</div><div class="v" style="color:#fbbf24">${bt.temperature ?? '--'}°C</div></div>
          <div class="kpi blue"><div class="k">在线功能开关</div><div class="v" style="color:#38bdf8">${(bt.switches||[]).length} 项</div></div>
        </div>
        <div class="en-grid2">${(bt.switches||[]).map(sw => `<div class="ha-card ${sw.state==='on'?'on':''}"><strong>${esc(sw.name)}</strong><div class="sw-toggle ${sw.state==='on'?'on':''}" onclick="haosToggle('${esc(sw.entity_id)}')"></div></div>`).join('')}</div>`;
    } else if (appCat === 'hood' && hd.present) {
      rightHtml = `
        <div class="kpi4" style="grid-template-columns:repeat(3,minmax(0,1fr));margin-bottom:10px">
          <div class="kpi amber"><div class="k">厨房 PM2.5</div><div class="v" style="color:#fbbf24">${hd.pm25 ?? '--'}</div></div>
          <div class="kpi blue"><div class="k">左灶档位 / 定时</div><div class="v" style="font-size:18px">${esc(zhState(hd.left_stove))} · ${hd.left_timer}m</div></div>
          <div class="kpi green"><div class="k">右灶档位 / 定时</div><div class="v" style="font-size:18px">${esc(zhState(hd.right_stove))} · ${hd.right_timer}m</div></div>
        </div>
        <div class="en-grid2">${(hd.switches||[]).map(sw => `<div class="ha-card ${sw.state==='on'?'on':''}"><strong>${esc(sw.name)}</strong><div class="sw-toggle ${sw.state==='on'?'on':''}" onclick="haosToggle('${esc(sw.entity_id)}')"></div></div>`).join('')}</div>`;
    } else if (appCat === 'climates') {
      const modes = [['cool','制冷'],['heat','制热'],['dry','除湿'],['fan_only','送风'],['auto','自动']];
      rightHtml = `<div class="en-grid2">${clims.map(c => {
        const isOn = c.state !== 'off' && c.state !== 'unavailable';
        const curT = Math.max(16, Math.min(30, Math.round(Number(c.temperature || 24))));
        return `<div class="ecard ${isOn?'on':''}">
          <div class="wrow"><strong>${esc(c.name)}</strong><div class="sw-toggle ${isOn?'on':''}" onclick="haosCall('climate','${isOn?'turn_off':'turn_on'}','${esc(c.entity_id)}')"></div></div>
          <div style="font-size:12px;color:#cbd5e1">${esc(zhState(c.state))} · 室温 ${c.current_temperature??'--'}°C · 设定 <strong style="color:#fbbf24">${curT}°C</strong></div>
          <input class="range-slider" type="range" min="16" max="30" step="1" value="${curT}" onchange="haosCall('climate','set_temperature','${esc(c.entity_id)}',{temperature:Number(this.value)})"/>
          <div style="display:flex;gap:5px;flex-wrap:wrap;align-items:center">
            <button class="mbtn" onclick="haosCall('climate','set_temperature','${esc(c.entity_id)}',{temperature:${Math.max(16,curT-1)}})">-1°C</button>
            <button class="mbtn" onclick="haosCall('climate','set_temperature','${esc(c.entity_id)}',{temperature:${Math.min(30,curT+1)}})">+1°C</button>
            ${modes.map(([mv,ml]) => `<button class="pchip ${c.state===mv?'active':''}" onclick="haosCall('climate','set_hvac_mode','${esc(c.entity_id)}',{hvac_mode:'${mv}'})">${ml}</button>`).join('')}
          </div>
        </div>`;
      }).join('')}</div>`;
    } else if (appCat === 'cameras') {
      const cams = h.cameras || [];
      rightHtml = cams.length
        ? `<div class="en-grid2">${cams.map(cam => `<div class="ecard"><div class="wrow"><strong>${esc(cam.name)}</strong><button class="mbtn" onclick="this.parentElement.nextElementSibling.src='${esc(api('/display/hub/haos/camera?entity_id=' + encodeURIComponent(cam.entity_id)))}&t='+Date.now()">刷新画面</button></div><img style="width:100%;border-radius:8px;background:#0a0d12;margin-top:6px" src="${esc(api('/display/hub/haos/camera?entity_id=' + encodeURIComponent(cam.entity_id)))}"/></div>`).join('')}</div>`
        : '<div class="hint" style="padding:16px">未检测到在线监控摄像头。</div>';
    } else if (appCat === 'logbook') {
      rightHtml = `<div class="ecard"><div class="wrow"><strong>近 12 小时 HAOS 活动流水</strong><button class="mbtn" onclick="loadLogbookPanel()">刷新流水</button></div><div id="lbBody" class="hint" style="margin-top:6px">加载中…</div></div>`;
      setTimeout(() => window.loadLogbookPanel?.(), 10);
    } else if (appCat === 'rules') {
      const spks = h.speakers || [];
      const scns = h.scenes || [];
      rightHtml = `
        <div class="ecard" style="margin-bottom:10px">
          <strong style="color:#38bdf8">💬 HAOS Assist 中文对话</strong>
          <div style="display:flex;gap:6px;margin-top:6px">
            <input id="assistIn" type="text" placeholder="输入自然语言指令，如：打开客厅灯" style="flex:1;height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.14);color:#fff;padding:0 10px"/>
            <button class="mbtn pri" onclick="sendAssist()">发送</button>
          </div>
          <div id="assistOut" class="hint" style="margin-top:6px"></div>
        </div>
        ${spks.length ? `<div class="ecard" style="margin-bottom:10px">
          <strong style="color:#fbbf24">📣 小爱语音播报</strong>
          <div style="display:flex;gap:6px;margin-top:6px;flex-wrap:wrap">
            <select id="spkSel" style="height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.14);color:#fff;padding:0 8px">${spks.map(s => `<option value="${esc(s.entity_id)}">${esc(s.name)}</option>`).join('')}</select>
            <input id="spkTxt" type="text" placeholder="输入播报内容…" style="flex:1;min-width:160px;height:34px;border-radius:8px;background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.14);color:#fff;padding:0 10px"/>
            <button class="mbtn pri" onclick="sendSpeak()">播报</button>
          </div>
        </div>` : ''}
        <div class="ecard"><strong style="color:#4ade80">⚡ 原生情景 / 脚本 / 自动化 (${scns.length})</strong>
          <div class="preset-row">${scns.slice(0,24).map(sc => `<button class="pchip" onclick="haosCall('${esc(sc.domain)}','${sc.domain==='automation'?'trigger':'turn_on'}','${esc(sc.entity_id)}')">${esc(sc.name)}</button>`).join('') || '<span class="hint">暂无情景</span>'}</div>
        </div>`;
    } else if (appCat === 'media') {
      rightHtml = `<div class="en-grid2">${(h.media_players||[]).map(m => `<div class="ecard"><div class="wrow"><strong>${esc(m.name)}</strong><span class="m-pill" style="padding:2px 8px;font-size:11px">${esc(zhState(m.state))}</span></div>
        <div style="display:flex;gap:6px"><button class="mbtn" onclick="haosCall('media_player','media_play_pause','${esc(m.entity_id)}')">播放/暂停</button>
        <button class="mbtn" onclick="haosCall('media_player','volume_mute','${esc(m.entity_id)}',{is_volume_muted:true})">静音</button></div></div>`).join('')}</div>`;
    } else {
      rightHtml = '<div class="hint" style="padding:16px">当前分类暂无在线实体。</div>';
    }
    $('modalBody').innerHTML = `<div class="ha-layout">
      <div class="ha-rooms">${cats.map(([k,t,s]) => `<button class="room-btn ${appCat===k?'active':''}" style="flex-direction:column;align-items:flex-start;gap:2px" onclick="setAppCat('${k}')"><span>${t}</span><span style="font-size:11px;color:#94a3b8">${s}</span></button>`).join('')}</div>
      <div style="overflow-y:auto">${rightHtml}</div>
    </div>`;
  }
  window.setAppCat = k => { appCat = k; renderAppliances(); };
  window.loadLogbookPanel = async () => {
    const el = $('lbBody'); if (!el) return;
    try {
      const d = await (await fetch(api('/display/hub/haos/logbook?hours=12'))).json();
      el.innerHTML = (d.entries||[]).map(x => `<div class="list-row" style="margin:3px 0;font-size:12px"><span><b>${esc(x.name)}</b> · ${esc(x.message)}</span><span style="color:#94a3b8">${esc((x.when||'').slice(11,16))}</span></div>`).join('') || '暂无记录';
    } catch (e) { el.textContent = '加载失败: ' + e.message; }
  };
  window.sendAssist = async () => {
    const txt = ($('assistIn')?.value||'').trim(); if (!txt) return;
    const out = $('assistOut'); if (out) out.textContent = '执行中…';
    try {
      const d = await (await fetch(api('/display/hub/haos/assist'), { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({ text: txt }) })).json();
      if (out) out.textContent = d.ok ? ('回复：' + (d.reply || '已执行')) : ('失败：' + (d.error || ''));
    } catch (e) { if (out) out.textContent = '失败：' + e.message; }
  };
  window.sendSpeak = async () => {
    const eid = $('spkSel')?.value || '', txt = ($('spkTxt')?.value||'').trim();
    if (!eid || !txt) return;
    const d = await (await fetch(api('/display/hub/haos/speak'), { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({ entity_id: eid, text: txt }) })).json();
    window.toast?.(d.ok ? '已发送播报' : ('失败：' + (d.error||'')));
  };

  let enActiveOnly = false;
  let enEditEid = '';

  // ===== 4. Energy Topology Modal (1:1 Android EnergyDetailModal + live topology editor!) =====
  function renderEnergy() {
    const e = getCtx().getEnergy() || {};
    const g = e.grid || {};
    const topo = e.topology || { parents: {}, excluded: [] };
    const hasTopo = (Object.keys(topo.parents || {}).length > 0) || ((topo.excluded || []).length > 0);
    const allSocks = e.sockets || [];
    const socks = enActiveOnly ? allSocks.filter(x => x.power_w > 0) : allSocks;
    $('modalTitle').innerHTML = `⚡ 全屋用电统计与实时功率 <span class="m-pill blue">${esc(g.tier || '第一阶梯')}</span>`;
    $('modalTabs').innerHTML = `
      ${hasTopo ? `<button class="mtab" style="color:#fbbf24" onclick="enClearTopo()">清空拓扑</button>` : ''}
      <button class="mtab ${enActiveOnly?'active':''}" onclick="enToggleActive()">${enActiveOnly ? '仅带载' : `全部回路 (${allSocks.length})`}</button>
      <button class="mtab" onclick="openModal('settings')">设置</button>`;
    const top6 = [...allSocks].filter(x => x.power_w > 0 && !x.dedup_excluded && !x.is_excluded).sort((a,b) => b.power_w - a.power_w).slice(0, 6);
    const total = Math.max(1, Number(e.total_power_w || 1));
    const maxSockW = Math.max(10, ...socks.map(s => Number(s.power_w || 0)));
    const subPower = (e.deduplicated_w > 0)
      ? `已去重 ${Math.round(e.deduplicated_w)}W · 原合计 ${Math.round(e.raw_sum_w || 0)}W`
      : `${allSocks.filter(x => x.power_w > 0 && !x.is_excluded).length} 路带载运行`;
    $('modalBody').innerHTML = `
      <div class="kpi4">
        <div class="kpi green"><div class="k">全屋净实时功率</div><div class="v" style="color:#4ade80">${e.total_power_w ?? '--'} W</div><div class="s">${subPower}</div></div>
        <div class="kpi blue"><div class="k">昨日用电量</div><div class="v" style="color:#38bdf8">${e.yesterday_kwh ?? '--'} kWh</div><div class="s">${g.balance != null ? `余额 ¥${g.balance.toFixed(2)}` : '国家电网'}</div></div>
        <div class="kpi amber"><div class="k">本月用电 / 阶梯账单</div><div class="v" style="color:#fbbf24">${e.month_kwh ?? '--'} kWh</div><div class="s">${e.est_month_cost != null ? `账单 ¥${e.est_month_cost}` : ''}</div></div>
        <div class="kpi purple"><div class="k">年度累计用电</div><div class="v" style="color:#c4b5fd">${e.year_kwh ?? '--'} kWh</div><div class="s">${e.est_year_cost != null ? `约 ¥${e.est_year_cost}` : ''}</div></div>
      </div>
      <div class="en-layout">
        <div style="display:flex;flex-direction:column;gap:10px;overflow-y:auto">
          ${g.tier ? `<div class="ecard"><strong style="color:#38bdf8">国家电网峰谷与阶梯</strong>
            <div class="list-row" style="margin:2px 0"><span>峰电费用 (${g.peak_price??'-'}元/度)</span><b style="color:#fbbf24">¥${g.peak_cost??'-'}</b></div>
            <div class="list-row" style="margin:2px 0"><span>谷电费用 (${g.valley_price??'-'}元/度)</span><b style="color:#4ade80">¥${g.valley_cost??'-'}</b></div>
            <div class="list-row" style="margin:2px 0"><span>一档余量</span><b>${g.tier1_rem_kwh??'-'} kWh</b></div>
            <div class="list-row" style="margin:2px 0"><span>二档余量</span><b>${g.tier2_rem_kwh??'-'} kWh</b></div>
            <div style="font-size:12px;color:#fbbf24;margin-top:4px">本月阶梯累计预计：¥${g.month_cost ?? e.est_month_cost ?? '-'}</div>
          </div>` : ''}
          <div class="ecard"><strong style="color:#38bdf8">🔥 当前主要耗电设备 Top ${top6.length}</strong>
            ${top6.map(s => `<div class="wrow" style="font-size:12.5px"><span>${esc(s.name.slice(0,13))}</span><strong style="color:#fbbf24">${s.power_w}W (${Math.round(s.power_w/total*100)}%)</strong></div>`).join('')}
          </div>
        </div>
        <div style="display:flex;flex-direction:column;gap:6px;min-height:0">
          <div style="font-size:12.5px;font-weight:600;color:#dbe4f0">各设备实时功率与防重复拓扑（${socks.length}/${allSocks.length} 路 · 点击卡片设归属/排除）</div>
          <div class="en-grid2">${socks.map(s => {
            const pct = Math.min(100, Math.round(s.power_w / maxSockW * 100));
            const editing = enEditEid === s.entity_id;
            const barCls = s.is_excluded ? '' : (s.power_w >= 100 ? 'amber' : (s.power_w > 0 ? 'green' : ''));
            let topoTag = '点击设上级/排除 ›';
            let tagCol = '#8a99b2';
            if (s.is_excluded) { topoTag = '🚫 不计总功率'; tagCol = '#94a3b8'; }
            else if (s.parent_name) { topoTag = `↳ 归属「${s.parent_name}」`; tagCol = '#60a5fa'; }
            else if (s.children_count > 0) { topoTag = `🧩 总控 · 下挂${s.children_count}路 (${s.children_watts}W) · 余${s.unaccounted_watts??0}W`; tagCol = '#fbbf24'; }
            const cands = editing ? allSocks.filter(c => c.entity_id !== s.entity_id && c.parent_entity_id !== s.entity_id).sort((a,b) => {
              const pa = (a.name.includes('供电')||a.name.includes('总')||a.children_count>0)?0:1;
              const pb = (b.name.includes('供电')||b.name.includes('总')||b.children_count>0)?0:1;
              return pa - pb || b.power_w - a.power_w;
            }) : [];
            return `<div class="ecard" style="${editing?'border-color:#38bdf8;background:#15233e;':''}cursor:pointer" onclick="enToggleEdit('${esc(s.entity_id)}')">
              <div class="wrow">
                <div style="min-width:0;flex:1">
                  <div style="font-size:12.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(s.name)}</div>
                  <div style="font-size:10.5px;color:${tagCol};overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(topoTag)}</div>
                </div>
                <div style="display:flex;align-items:center;gap:6px;flex:none">
                  <strong style="color:${s.is_excluded?'#94a3b8':(s.power_w>=100?'#fbbf24':(s.power_w>0?'#4ade80':'#94a3b8'))};font-size:15px">${s.power_w}W</strong>
                  ${s.switch_eid ? `<div class="sw-toggle ${s.switch_on?'on':''}" onclick="event.stopPropagation();haosToggle('${esc(s.switch_eid)}')"></div>` : ''}
                </div>
              </div>
              <div class="bar-track"><div class="bar-fill ${barCls}" style="width:${pct}%"></div></div>
              ${editing ? `<div onclick="event.stopPropagation()" style="margin-top:6px;padding-top:6px;border-top:1px solid rgba(255,255,255,.1)">
                <div style="font-size:11px;color:#38bdf8;font-weight:600;margin-bottom:4px">供电统计归属（保存后与 Android 平板同步）：</div>
                <div class="preset-row" style="margin:0 0 5px">
                  <button class="pchip ${!s.is_excluded && !s.parent_entity_id ? 'active' : ''}" onclick="enSetTopo('${esc(s.entity_id)}','root')">🏠 独立计总</button>
                  <button class="pchip ${s.is_excluded ? 'active' : ''}" onclick="enSetTopo('${esc(s.entity_id)}','exclude')">🚫 排除</button>
                </div>
                <div style="display:flex;gap:4px;flex-wrap:wrap;max-height:84px;overflow-y:auto">
                  ${cands.slice(0,12).map(c => `<button class="pchip ${s.parent_entity_id===c.entity_id?'active':''}" onclick="enSetTopo('${esc(s.entity_id)}','parent','${esc(c.entity_id)}')">🔗 ${esc(c.name)} (${Math.round(c.power_w)}W)</button>`).join('')}
                </div>
              </div>` : ''}
            </div>`;
          }).join('')}</div>
        </div>
      </div>`;
  }
  window.enToggleActive = () => { enActiveOnly = !enActiveOnly; renderEnergy(); };
  window.enToggleEdit = eid => { enEditEid = (enEditEid === eid ? '' : eid); renderEnergy(); };
  async function saveTopoPatch(nextParents, nextExcluded) {
    try {
      const r = await (await fetch(api('/display/hub/energy/topology'), {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ parents: nextParents, excluded: nextExcluded }),
      })).json();
      if (!r.ok) throw new Error(r.error || '保存失败');
      getCtx().setEnergy?.(r);
      enEditEid = '';
      renderEnergy();
      window.toast?.('拓扑已保存并同步');
    } catch (err) { window.toast?.('保存拓扑失败: ' + err.message); }
  }
  window.enSetTopo = (eid, mode, parentId = '') => {
    const topo = (getCtx().getEnergy()?.topology) || { parents: {}, excluded: [] };
    const parents = { ...(topo.parents || {}) };
    const excl = new Set(topo.excluded || []);
    if (mode === 'root') { delete parents[eid]; excl.delete(eid); }
    else if (mode === 'exclude') { delete parents[eid]; excl.add(eid); }
    else if (mode === 'parent' && parentId) { parents[eid] = parentId; excl.delete(eid); }
    saveTopoPatch(parents, [...excl]);
  };
  window.enClearTopo = () => saveTopoPatch({}, []);

  // ===== 5. Weather Detail Modal =====
  function renderWeatherDetail() {
    const w = getCtx().getWeather() || {};
    const fc = w.forecast || [];
    const sel = fc[wxSelDay] || fc[0] || {};
    const hr = w.hourly || [];
    const wxIcon = c => !c ? '☁' : (c.includes('雷') ? '⛈' : (c.includes('雪') ? '❄' : (c.includes('雨') ? '🌧' : (c.includes('晴') ? '☀' : (c.includes('雾') || c.includes('霾') ? '🌫' : '☁')))));
    let hrCurve = '';
    const hrVals = hr.map(x => Number(x.temp)).filter(isFinite);
    if (hrVals.length >= 3) {
      const W = 560, H = 56, mn = Math.min(...hrVals), mx = Math.max(...hrVals), sp = Math.max(2, mx - mn);
      const pts = hr.map((x, i) => [10 + (i / Math.max(1, hr.length - 1)) * (W - 20), 10 + (1 - ((Number(x.temp) - mn) / sp)) * (H - 20)]);
      const d = pts.map((p, i) => `${i?'L':'M'}${p[0].toFixed(1)},${p[1].toFixed(1)}`).join(' ');
      hrCurve = `<svg viewBox="0 0 ${W} ${H}" style="width:100%;height:56px;display:block;margin-top:4px"><path d="${d} L${pts[pts.length-1][0].toFixed(1)},${H-4} L${pts[0][0].toFixed(1)},${H-4} Z" fill="rgba(251,191,36,0.12)"/><path d="${d}" fill="none" stroke="#fbbf24" stroke-width="2.2"/></svg>`;
    }
    $('modalTitle').innerHTML = `☁ ${esc(w.city || '')} · ${esc(w.condition || '天气')} <span style="color:#fbbf24;margin-left:6px">${w.temperature ?? '--'}°C</span> <span class="m-pill ${aqiColorClass(w.aqi)}">AQI ${w.aqi ?? '--'}</span>`;
    $('modalTabs').innerHTML = `<button class="mtab active" onclick="openModal('history')">🌡 查看室内外温湿度曲线</button>`;
    $('modalBody').innerHTML = `
      <div class="wx-layout">
        <div style="display:flex;flex-direction:column;gap:10px">
          ${(w.alerts||[]).length ? `<div class="ecard" style="border-color:rgba(251,113,133,.5);background:rgba(251,113,133,.1)"><strong style="color:#fb7185">⚠ 气象预警</strong>${w.alerts.map(a=>`<div style="font-size:12px;color:#fecdd3">${esc(a)}</div>`).join('')}</div>` : ''}
          <div class="ecard"><strong style="color:#38bdf8">✨ 智能出行提醒</strong>
            ${w.minutely ? `<div style="font-size:12.5px;color:#7dd3fc">⏱ ${esc(w.minutely)}</div>` : ''}
            ${w.dressing_tip ? `<div style="font-size:12.5px;color:#e2e8f0">🧥 ${esc(w.dressing_tip)}</div>` : ''}
            <div style="font-size:13px;color:#fbbf24">☂ ${esc(w.keypoint || '暂无提醒')}</div>
            <div class="hint">室外探头 ${w.outdoor_temp??'--'}°C · 室内 ${w.indoor_temp??'--'}°C · ${w.indoor_humidity??'--'}%</div>
          </div>
          <div class="ecard"><strong style="color:#38bdf8">实况气象指标</strong>
            <div class="grid2" style="font-size:12.5px">
              <div>风速：<b>${w.wind_speed??'--'} km/h</b>${w.wind_bearing?` (${esc(w.wind_bearing)})`:''}</div>
              <div>湿度：<b>${w.humidity??'--'}%</b></div>
              <div>气压：<b>${w.pressure??'--'} hPa</b></div>
              <div>AQI：<b>${w.aqi??'--'}</b></div>
              ${w.visibility!=null?`<div>能见度：<b>${w.visibility} km</b></div>`:''}
            </div>
          </div>
          <div class="ecard"><strong style="color:#4ade80">生活指数建议</strong>
            <div class="grid2">${(w.indexes||[]).map(ix => `<div class="list-row" style="margin:0;padding:6px 8px;font-size:12px"><span>${esc(ix.name)}</span><b>${esc(ix.desc)}</b></div>`).join('') || '<div class="hint">暂无指数</div>'}</div>
          </div>
        </div>
        <div style="display:flex;flex-direction:column;gap:10px;min-width:0">
          <div class="ecard"><strong>未来多日预报（点击日期看详情）</strong>
            <div class="wx-days">${fc.map((f, i) => `<div class="wx-day ${i===wxSelDay?'active':''}" onclick="wxSelect(${i})">
              <div style="font-size:11.5px;color:#38bdf8">${i===0?'今天':esc((f.date||'').slice(5))}</div>
              <div style="font-size:18px;margin:4px 0">${wxIcon(f.condition)}</div>
              <div style="color:#fbbf24;font-weight:700">${f.high!=null?Math.round(f.high):'-'}°</div>
              <div style="color:#38bdf8;font-size:11.5px">${f.low!=null?Math.round(f.low):'-'}°</div>
            </div>`).join('')}</div>
            <div class="hint" style="margin-top:6px;color:#bae6fd">${esc(sel.date||'')}：${esc(sel.condition||'')} · 最高 ${sel.high??'-'}°C / 最低 ${sel.low??'-'}°C${sel.humidity!=null?` · 湿度 ${Math.round(sel.humidity)}%`:''}${sel.precip!=null && Number(sel.precip)>0?` · 降水 ${sel.precip}mm`:''}${sel.wind_bearing?` · ${esc(sel.wind_bearing)}`:''}</div>
          </div>
          <div class="ecard" style="min-width:0">
            <div class="wrow"><strong>逐小时趋势预报 (${hr.length}h)</strong>${w.hourly_source==='open-meteo'?'<span class="hint" style="margin:0">Open-Meteo 实时补齐</span>':''}</div>
            ${hrCurve}
            <div class="wx-hrs">${hr.map(x => `<div class="wx-day" style="cursor:default;padding:7px 4px">
              <div style="font-size:11px;color:#94a3b8">${esc(x.time)}</div>
              <div style="font-size:15px;margin:2px 0">${wxIcon(x.condition)}</div>
              <div style="color:#fbbf24;font-weight:700;font-size:13px">${x.temp!=null?Number(x.temp).toFixed(1).replace(/\.0$/,''):'-'}°</div>
              ${x.humidity!=null?`<div style="font-size:10px;color:#7dd3fc">${Math.round(x.humidity)}%</div>`:''}
              ${x.precip!=null && Number(x.precip)>0?`<div style="font-size:10px;color:#38bdf8">${x.precip}mm</div>`:''}
            </div>`).join('') || '<div class="hint">暂无逐小时数据</div>'}</div>
          </div>
        </div>
      </div>`;
  }
  window.wxSelect = i => { wxSelDay = i; renderWeatherDetail(); };

  // ===== 6. Temp History Filled-Area Dual-Axis Curve Modal + Interactive Hover Crosshair =====
  async function renderTempHistory(hours = 24) {
    $('modalTitle').innerHTML = `🌡 室内外温湿度变化曲线 (${hours}h)`;
    $('modalTabs').innerHTML = [6,24,48,72].map(h => `<button class="mtab ${h===hours?'active':''}" onclick="openTempHist(${h})">${h}h</button>`).join('') + `<button class="mtab ${histShowHum?'active':''}" onclick="toggleHistHum(${hours})">叠加湿度%</button>`;
    const d = await (await fetch(api('/display/hub/history?hours=' + hours))).json();
    histPointsCache = d;
    const inT = d.indoor_temp || [], outT = d.outdoor_temp || [], inH = d.indoor_humidity || [];
    const last = a => a.length ? a[a.length-1].v : null;
    const mm = a => a.length ? `低 ${Math.min(...a.map(x=>x.v)).toFixed(1)} · 高 ${Math.max(...a.map(x=>x.v)).toFixed(1)}` : '--';
    const diff = (last(inT)!=null && last(outT)!=null) ? (last(inT) - last(outT)).toFixed(1) : '--';
    const tempSeries = [{ pts: inT, col: '#fb923c', fill: 'rgba(251,146,60,0.12)', lbl: '室内温度 °C' }, { pts: outT, col: '#38bdf8', fill: null, lbl: '室外温度 °C' }];
    const allV = tempSeries.flatMap(s => s.pts.map(p => p.v));
    let svg = '<div class="hint">暂无采样数据</div>';
    if (allV.length) {
      const W = 980, H = 300, pl = 48, pr = histShowHum ? 44 : 18, pt = 18, pb = 34, iw = W - pl - pr, ih = H - pt - pb;
      const mn = Math.floor(Math.min(...allV) - 1), mx = Math.ceil(Math.max(...allV) + 1), sp = Math.max(4, mx - mn);
      const parseTs = t => { const ms = new Date(t).getTime(); return isFinite(ms) ? ms : NaN; };
      const allTs = [...inT, ...outT, ...(histShowHum ? inH : [])].map(p => parseTs(p.t)).filter(isFinite);
      const tMin = allTs.length ? Math.min(...allTs) : NaN;
      const tMax = allTs.length ? Math.max(...allTs) : NaN;
      const useTimeX = isFinite(tMin) && isFinite(tMax) && tMax > tMin;
      const xOf = (p, i, len) => {
        if (useTimeX) {
          const ms = parseTs(p.t);
          if (isFinite(ms)) return pl + ((ms - tMin) / (tMax - tMin)) * iw;
        }
        return pl + (len === 1 ? iw / 2 : i / (len - 1) * iw);
      };
      const grid = [0,0.25,0.5,0.75,1].map(f => {
        const y = pt + ih * (1 - f), val = Math.round(mn + sp * f);
        return `<line x1="${pl}" y1="${y}" x2="${W-pr}" y2="${y}" stroke="rgba(255,255,255,.08)" stroke-dasharray="4 4"/><text x="${pl-8}" y="${y+4}" fill="#94a3b8" font-size="11" text-anchor="end">${val}°</text>`;
      }).join('');
      const fmtHm = ts => { try { const dt = new Date(ts); if (!isNaN(dt.getTime())) return `${String(dt.getHours()).padStart(2,'0')}:${String(dt.getMinutes()).padStart(2,'0')}`; } catch {} return String(ts||'').slice(11,16); };
      const refPts = tempSeries[0].pts || [];
      const xLabels = useTimeX
        ? [0,0.25,0.5,0.75,1].map(f => `<text x="${(pl + f * iw).toFixed(1)}" y="${H-10}" fill="#94a3b8" font-size="11" text-anchor="middle">${esc(fmtHm(tMin + f * (tMax - tMin)))}</text>`).join('')
        : (refPts.length > 1 ? [0,0.25,0.5,0.75,1].map(f => {
            const idx = Math.min(refPts.length - 1, Math.round(f * (refPts.length - 1)));
            return `<text x="${(pl + f * iw).toFixed(1)}" y="${H-10}" fill="#94a3b8" font-size="11" text-anchor="middle">${esc(fmtHm(refPts[idx].t))}</text>`;
          }).join('') : '');
      const curves = tempSeries.map(s => {
        if (!s.pts.length) return '';
        const coords = s.pts.map((p,i) => [xOf(p, i, s.pts.length), pt + ih - (p.v - mn) / sp * ih]);
        const lineD = coords.map((c,i) => `${i?'L':'M'}${c[0].toFixed(1)},${c[1].toFixed(1)}`).join(' ');
        const area = s.fill ? `<path d="${lineD} L${coords[coords.length-1][0].toFixed(1)},${H-pb} L${coords[0][0].toFixed(1)},${H-pb} Z" fill="${s.fill}"/>` : '';
        return area + `<path d="${lineD}" fill="none" stroke="${s.col}" stroke-width="2.5"/>`;
      }).join('');
      let humOverlay = '';
      if (histShowHum && inH.length) {
        const hCoords = inH.map((p,i) => [xOf(p, i, inH.length), pt + ih - (Math.max(0,Math.min(100,p.v))/100) * ih]);
        const hD = hCoords.map((c,i) => `${i?'L':'M'}${c[0].toFixed(1)},${c[1].toFixed(1)}`).join(' ');
        humOverlay = `<path d="${hD}" fill="none" stroke="#c084fc" stroke-width="1.8" stroke-dasharray="5 3"/>` +
          [0,50,100].map(v => `<text x="${W-pr+6}" y="${pt + ih*(1-v/100) + 4}" fill="#c084fc" font-size="10.5">${v}%</text>`).join('');
      }
      const legend = `<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;font-size:12px">
        <div style="display:flex;gap:14px"><span style="color:#fb923c">● 室内温度</span><span style="color:#38bdf8">● 室外温度</span>${histShowHum?'<span style="color:#c084fc">--- 室内湿度%</span>':''}</div>
        <span id="histHoverTip" style="color:#e2e8f0;font-variant-numeric:tabular-nums">移动鼠标查看任意时刻数值</span>
      </div>`;
      svg = legend + `<svg id="histSvg" viewBox="0 0 ${W} ${H}" style="width:100%;height:auto;display:block;cursor:crosshair">${grid}${curves}${humOverlay}${xLabels}<line id="histCross" x1="0" y1="${pt}" x2="0" y2="${H-pb}" stroke="rgba(255,255,255,0.45)" stroke-dasharray="3 3" style="display:none"/></svg>`;
    }
    const diffNum = Number(diff);
    const diffSub = isFinite(diffNum) ? (diffNum >= 0 ? '室内高于室外' : '室内低于室外') : '';
    $('modalBody').innerHTML = `
      <div class="kpi4">
        <div class="kpi amber"><div class="k">室内温度</div><div class="v" style="color:#fb923c">${last(inT)??'--'}°C</div><div class="s">${mm(inT)}</div></div>
        <div class="kpi blue"><div class="k">室外温度</div><div class="v" style="color:#38bdf8">${last(outT)??'--'}°C</div><div class="s">${mm(outT)}</div></div>
        <div class="kpi green"><div class="k">室内外温差</div><div class="v" style="color:#4ade80">${diff!=='--'?(diffNum>=0?'+':'')+diff:'--'}°C</div><div class="s">${diffSub}</div></div>
        <div class="kpi purple"><div class="k">室内湿度</div><div class="v" style="color:#c084fc">${last(inH)??'--'}%</div><div class="s">${mm(inH)}</div></div>
      </div>
      <div class="ecard" style="flex:1;justify-content:center">${svg}</div>`;
    const svgEl = $('histSvg');
    if (svgEl && inT.length) {
      const parseTs = t => { const ms = new Date(t).getTime(); return isFinite(ms) ? ms : NaN; };
      const allTs = [...inT, ...outT, ...(histShowHum ? inH : [])].map(p => parseTs(p.t)).filter(isFinite);
      const tMin = allTs.length ? Math.min(...allTs) : NaN;
      const tMax = allTs.length ? Math.max(...allTs) : NaN;
      const useTimeX = isFinite(tMin) && isFinite(tMax) && tMax > tMin;
      const nearestByTs = (arr, targetMs) => {
        if (!arr.length) return -1;
        let best = 0, bestD = Infinity;
        for (let i = 0; i < arr.length; i++) {
          const d = Math.abs(parseTs(arr[i].t) - targetMs);
          if (d < bestD) { bestD = d; best = i; }
        }
        return best;
      };
      svgEl.onmousemove = ev => {
        const r = svgEl.getBoundingClientRect();
        const pl = 48, pr = histShowHum ? 44 : 18, W = 980;
        const sx = (ev.clientX - r.left) / r.width * W;
        const f = Math.max(0, Math.min(1, (sx - pl) / (W - pl - pr)));
        let idx, oIdx, hIdx;
        if (useTimeX) {
          const targetMs = tMin + f * (tMax - tMin);
          idx = nearestByTs(inT, targetMs);
          oIdx = nearestByTs(outT, targetMs);
          hIdx = nearestByTs(inH, targetMs);
        } else {
          idx = Math.min(inT.length - 1, Math.round(f * (inT.length - 1)));
          oIdx = outT.length ? Math.min(outT.length - 1, Math.round(f * (outT.length - 1))) : -1;
          hIdx = inH.length ? Math.min(inH.length - 1, Math.round(f * (inH.length - 1))) : -1;
        }
        const cx = pl + f * (W - pl - pr);
        const ln = $('histCross'); if (ln) { ln.setAttribute('x1', cx); ln.setAttribute('x2', cx); ln.style.display = 'block'; }
        const tip = $('histHoverTip');
        if (tip && idx >= 0) {
          const dt = new Date(inT[idx].t);
          const hm = !isNaN(dt.getTime()) ? `${String(dt.getHours()).padStart(2,'0')}:${String(dt.getMinutes()).padStart(2,'0')}` : '';
          tip.textContent = `${hm} · 室内 ${inT[idx].v}°C${oIdx>=0?' · 室外 '+outT[oIdx].v+'°C':''}${hIdx>=0?' · 湿度 '+inH[hIdx].v+'%':''}`;
        }
      };
      svgEl.onmouseleave = () => { const ln = $('histCross'); if (ln) ln.style.display = 'none'; };
    }
  }
  window.openTempHist = h => renderTempHistory(h);
  window.toggleHistHum = h => { histShowHum = !histShowHum; renderTempHistory(h); };

  // ===== 7. Brightness / Display Scale Modal =====
  function renderBrightnessScale() {
    const cfg = getCtx().getCfg();
    const pct = Math.round((cfg.uiScale || 1) * 100);
    $('modalTitle').innerHTML = `☀ 屏幕亮度 · 显示缩放与防鼓包策略`;
    $('modalTabs').innerHTML = '';
    $('modalBody').innerHTML = `
      <div class="grid2" style="margin-bottom:12px">
        <div class="kpi amber"><div class="k">当前调度</div><div class="v" style="color:#fbbf24">${esc(cfg.layoutMode)} · ${pct}%</div><div class="s">Web 端常亮运行</div></div>
        <div class="kpi green"><div class="k">显示端模式</div><div class="v" style="color:#4ade80">AC 供电</div><div class="s">无电池鼓包风险</div></div>
      </div>
      <div class="ecard" style="margin-bottom:12px">
        <div style="font-size:14px;font-weight:700;color:#38bdf8">界面缩放与信息密度：${pct}%（全局即效）</div>
        <div class="preset-row">${[[0.58,'58% 超密'],[0.68,'68% 高密'],[0.78,'78% 紧凑'],[0.88,'88%'],[1.0,'100% 标准'],[1.15,'115%'],[1.28,'128%']].map(([v,l]) => `<button class="pchip ${Math.abs((cfg.uiScale||1)-v)<0.03?'active':''}" onclick="setUiScale(${v})">${l}</button>`).join('')}</div>
        <input class="range-slider" type="range" min="55" max="135" value="${pct}" oninput="setUiScale(this.value/100)"/>
      </div>
      <div class="grid3">
        <button class="mbtn" style="padding:12px" onclick="closeModal();toggleNight()">🌙 夜间极简待机</button>
        <button class="mbtn" style="padding:12px" onclick="closeModal();startWipeLock()">🧹 擦屏锁 30s</button>
        <button class="mbtn ${cfg.guestLockEnabled?'on':''}" style="padding:12px" onclick="toggleGuestLock()">🔒 访客只读锁</button>
      </div>`;
  }
  window.setUiScale = v => {
    const cfg = getCtx().getCfg();
    cfg.uiScale = Math.max(0.55, Math.min(1.35, Number(v)));
    getCtx().saveCfg?.(); getCtx().applyLayout?.();
    renderBrightnessScale();
  };
  window.toggleGuestLock = () => {
    const cfg = getCtx().getCfg(); cfg.guestLockEnabled = !cfg.guestLockEnabled;
    getCtx().saveCfg?.(); renderBrightnessScale();
  };

  // ===== Dedicated Win PC / PVE / NAS Modals =====
  function renderPcModal() {
    const d = getCtx().getPc() || {};
    const m = d.metrics || {};
    const online = !!d.online;
    const cpu = Number(m.cpu?.usagePercent ?? 0);
    const memU = Number(m.memory?.usedGb ?? 0), memT = Number(m.memory?.totalGb ?? 0), memP = Number(m.memory?.usagePercent ?? 0);
    const gpu = m.gpu?.usagePercent != null ? Number(m.gpu.usagePercent) : null;
    const up = Number(m.network?.uploadMbps ?? 0).toFixed(1), dn = Number(m.network?.downloadMbps ?? 0).toFixed(1);
    $('modalTitle').innerHTML = `💻 Windows PC 监控与控制 <span class="m-pill ${online?'green':'coral'}">${online ? '● 在线 ' + esc(m.hostname || d.host || '') : '● 离线'}</span>`;
    $('modalTabs').innerHTML = `<button class="mtab" onclick="openModal('pve')">PVE 集群</button><button class="mtab" onclick="openModal('nas')">NAS 存储</button>`;
    $('modalBody').innerHTML = `
      <div class="kpi4">
        <div class="kpi green"><div class="k">CPU 使用率</div><div class="v" style="color:#4ade80">${online?cpu.toFixed(1)+'%':'--'}</div><div class="s">${m.cpu?.tempCelsius!=null?Math.round(m.cpu.tempCelsius)+'°C · ':''}${esc((m.cpu?.name||'').slice(0,22))}</div></div>
        <div class="kpi blue"><div class="k">内存使用率</div><div class="v" style="color:#38bdf8">${online?memP.toFixed(1)+'%':'--'}</div><div class="s">${memT?`${memU.toFixed(1)} / ${memT.toFixed(1)} GB`:'--'}</div></div>
        <div class="kpi amber"><div class="k">GPU 使用率</div><div class="v" style="color:#fbbf24">${gpu!=null?gpu.toFixed(0)+'%':'--'}</div><div class="s">${m.gpu?.tempCelsius!=null?Math.round(m.gpu.tempCelsius)+'°C · ':''}${esc((m.gpu?.name||'未检测到独立显卡').slice(0,22))}</div></div>
        <div class="kpi purple"><div class="k">实时网络</div><div class="v" style="font-size:18px;color:#c4b5fd">上 ${up} / 下 ${dn}</div><div class="s">Mbps</div></div>
      </div>
      <div class="en-layout">
        <div class="ecard">
          <strong style="color:#38bdf8">硬件负载</strong>
          <div style="font-size:12.5px;margin-top:4px">CPU (${cpu.toFixed(1)}%)</div>
          <div class="bar-track"><div class="bar-fill green" style="width:${Math.min(100,cpu)}%"></div></div>
          <div style="font-size:12.5px;margin-top:8px">内存 (${memP.toFixed(1)}%)</div>
          <div class="bar-track"><div class="bar-fill sky" style="width:${Math.min(100,memP)}%"></div></div>
          ${gpu!=null ? `<div style="font-size:12.5px;margin-top:8px">GPU (${gpu.toFixed(0)}%)</div><div class="bar-track"><div class="bar-fill amber" style="width:${Math.min(100,gpu)}%"></div></div>` : ''}
          <div class="hint" style="margin-top:10px">主机地址：${esc(d.host || '--')}:${esc(d.port || 19800)}</div>
        </div>
        <div class="ecard">
          <strong style="color:#fbbf24">远程媒体与系统控制</strong>
          <div class="grid3" style="margin-top:6px">
            <button class="mbtn" style="padding:12px" onclick="sendPcCmd('media_prev')">⏮ 上一曲</button>
            <button class="mbtn pri" style="padding:12px" onclick="sendPcCmd('media_play_pause')">⏯ 播放/暂停</button>
            <button class="mbtn" style="padding:12px" onclick="sendPcCmd('media_next')">⏭ 下一曲</button>
          </div>
          <div style="margin-top:12px">
            <div class="wrow"><span style="font-size:12.5px">系统音量调节 <b id="pcVolLbl">50%</b></span><button class="mbtn" onclick="sendPcCmd('volume_mute')">🔇 静音切换</button></div>
            <input class="range-slider" type="range" min="0" max="100" value="50" oninput="document.getElementById('pcVolLbl').textContent=this.value+'%'" onchange="fetch(window._fpApi('/display/hub/pc/cmd'),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({cmd:'volume_set',value:Number(this.value)})}).then(()=>window.toast?.('音量已设为 '+this.value+'%'))"/>
          </div>
          <div style="display:flex;justify-content:space-between;gap:8px;margin-top:10px">
            <button class="mbtn" style="padding:9px 14px" onclick="fetch(window._fpApi('/display/hub/pc/wol'),{method:'POST'}).then(r=>r.json()).then(d=>window.toast?.(d.ok?'已发送 WOL 魔术包':'失败: '+(d.error||'')))">⚡ WOL 远程开机</button>
            <button class="mbtn danger" style="padding:9px 18px" onclick="sendPcCmd('lock_screen')">🔒 远程锁屏</button>
          </div>
        </div>
      </div>`;
  }

  function renderPveModal() {
    const d = getCtx().getPve() || {};
    const nodes = d.nodes || [];
    let vmRun=0, vmTot=0, lxRun=0, lxTot=0;
    nodes.forEach(n => (n.guests||[]).forEach(g => { if(g.type==='QEMU'){vmTot++;if(g.status==='running')vmRun++;}else{lxTot++;if(g.status==='running')lxRun++;} }));
    const shownNodes = pveSelNode === 'ALL' ? nodes : nodes.filter(n => n.node === pveSelNode);
    $('modalTitle').innerHTML = `🖥 Proxmox VE 集群 <span class="m-pill blue">VM ${vmRun}/${vmTot} · LXC ${lxRun}/${lxTot}</span>`;
    $('modalTabs').innerHTML = `
      <button class="mtab ${pveSelNode==='ALL'?'active':''}" onclick="pveSetNode('ALL')">全部节点</button>
      ${nodes.map(n => `<button class="mtab ${pveSelNode===n.node?'active':''}" onclick="pveSetNode('${esc(n.node)}')">${esc(n.node)}</button>`).join('')}
      <button class="mtab ${pveRunningOnly?'active':''}" onclick="pveToggleRun()">${pveRunningOnly?'仅运行中':'显示全部'}</button>
      <button class="mtab" onclick="openModal('pc')">Win PC</button><button class="mtab" onclick="openModal('nas')">NAS</button>`;
    const fmtUp = s => { const dy = Math.floor(s/86400), hr = Math.floor((s%86400)/3600); return `${dy}天 ${hr}小时`; };
    $('modalBody').innerHTML = `
      <div class="grid2" style="margin-bottom:10px">${shownNodes.map(n => `
        <div class="kpi ${n.online?'blue':''}">
          <div class="wrow"><strong style="font-size:16px">${esc(n.node)}</strong><span class="m-pill ${n.online?'green':'coral'}">${n.online?'在线 · '+fmtUp(n.uptime_sec||0):'离线'}</span></div>
          <div style="font-size:12.5px;color:#cbd5e1;margin-top:6px">CPU ${n.cpu_pct??'--'}% · 内存 ${n.mem_used_gb??'-'}/${n.mem_total_gb??'-'} GB (${n.mem_pct??'-'}%)${n.load1m?` · Load ${esc(n.load1m)}`:''}</div>
          <div class="bar-track" style="margin-top:5px"><div class="bar-fill sky" style="width:${Math.min(100,n.mem_pct||0)}%"></div></div>
          ${(n.storages||[]).length ? `<div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(130px,1fr));gap:6px;margin-top:8px">${n.storages.map(sp => `<div style="background:rgba(255,255,255,.04);padding:5px 7px;border-radius:7px;font-size:11px"><div class="wrow"><b>${esc(sp.storage)}</b><span>${sp.percent}%</span></div><div style="color:#94a3b8">${sp.used_gb}/${sp.total_gb}G</div><div class="bar-track" style="margin-top:3px"><div class="bar-fill ${sp.percent>=85?'coral':sp.percent>=65?'amber':'green'}" style="width:${Math.min(100,sp.percent)}%"></div></div></div>`).join('')}</div>` : ''}
        </div>`).join('')}</div>
      <div style="overflow-y:auto;flex:1">${shownNodes.map(n => {
        const gs = (n.guests||[]).filter(g => !pveRunningOnly || g.status === 'running');
        return `<div style="font-size:12.5px;color:#38bdf8;font-weight:600;margin:6px 0">${esc(n.node)} 实例列表 (${gs.length}/${(n.guests||[]).length})</div>
        <div class="ha-grid4">${gs.map(g => `
          <div class="ha-card ${g.status==='running'?'on':''}" style="flex-direction:column;align-items:flex-start;gap:4px">
            <div class="wrow" style="width:100%"><strong style="font-size:12.5px">${esc(g.name)}</strong><span class="m-pill ${g.status==='running'?'green':''}" style="padding:1px 6px;font-size:10px">${g.type}</span></div>
            <div style="font-size:11px;color:#9aa7bc">${g.vmid} · ${g.status==='running'?'运行中':'已停止'} · CPU ${g.cpu_pct}% · ${g.mem_mb}MB</div>
          </div>`).join('')}</div>`;
      }).join('')}</div>`;
  }
  window.pveSetNode = n => { pveSelNode = n; renderPveModal(); };
  window.pveToggleRun = () => { pveRunningOnly = !pveRunningOnly; renderPveModal(); };

  async function renderNasModal() {
    $('modalTitle').innerHTML = `💾 NAS 存储详情（OMV / 威联通）`;
    $('modalTabs').innerHTML = `
      <button class="mtab ${nasSection==='ALL'?'active':''}" onclick="nasSetSec('ALL')">全部视图</button>
      <button class="mtab ${nasSection==='TEMP'?'active':''}" onclick="nasSetSec('TEMP')">温度墙</button>
      <button class="mtab ${nasSection==='VOL'?'active':''}" onclick="nasSetSec('VOL')">存储卷</button>
      <button class="mtab" onclick="openModal('pc')">Win PC</button><button class="mtab" onclick="openModal('pve')">PVE</button>`;
    let nd = null;
    try { nd = await (await fetch(api('/display/hub/nas'), { cache: 'no-store' })).json(); } catch {}
    if (!nd || !nd.ok) { $('modalBody').innerHTML = '<div class="hint">NAS SNMP 数据暂不可用。</div>'; return; }
    const tempHtml = `<div class="ecard"><strong style="color:#fbbf24">🌡 温度传感器 (${(nd.sensors||[]).length})</strong>
      ${(nd.sensors||[]).map(t => `<div class="list-row" style="margin:2px 0"><span>${esc(t.label)}</span><b style="color:${t.value>=55?'#fb923c':'#4ade80'}">${t.value}°C</b></div>`).join('') || '<div class="hint">无传感器数据</div>'}</div>`;
    const volHtml = `<div class="en-grid2">${(nd.disks||[]).map(dk => {
      const cls = dk.percent >= 85 ? 'coral' : (dk.percent >= 65 ? 'amber' : 'sky');
      return `<div class="ecard"><div class="wrow"><strong style="font-size:12.5px">${esc(dk.mnt)}</strong><b>${dk.percent}%</b></div>
        <div class="hint" style="margin:0">${dk.used_gb} GB / ${dk.size_gb} GB</div>
        <div class="bar-track"><div class="bar-fill ${cls}" style="width:${Math.min(100,dk.percent)}%"></div></div></div>`;
    }).join('')}</div>`;
    $('modalBody').innerHTML = `
      <div class="kpi4" style="grid-template-columns:repeat(3,minmax(0,1fr));margin-bottom:12px">
        ${(nd.nodes||[]).map(n => `<div class="kpi ${n.online?'green':''}">
          <div class="wrow"><strong style="font-size:15px">${esc(n.name)}</strong><span class="m-pill ${n.online?'green':'coral'}">${n.online?'在线':'离线'}</span></div>
          <div style="font-size:13px;color:#dbe4f0;margin-top:6px">CPU ${n.cpu_pct??'--'}% · 内存 ${n.mem_pct??'--'}%</div>
          <div class="bar-track" style="margin-top:5px"><div class="bar-fill green" style="width:${Math.min(100,n.mem_pct||0)}%"></div></div>
        </div>`).join('')}
        <div class="kpi blue"><div class="k">NAS 实时网络吞吐</div><div class="v" style="font-size:18px;color:#38bdf8">下 ${nd.rx_mbps??0} / 上 ${nd.tx_mbps??0}</div><div class="s">Mbps</div></div>
      </div>
      ${nasSection === 'TEMP' ? tempHtml : (nasSection === 'VOL' ? volHtml : `<div class="en-layout">${tempHtml}${volHtml}</div>`)}`;
  }
  window.nasSetSec = s => { nasSection = s; renderNasModal(); };

  // ===== 8. Left-Nav Android-Aligned Settings Modal =====
  function renderSettingsDialog() {
    const cfg = getCtx().getCfg();
    $('modalTitle').innerHTML = `⚙ FramePad 全局参数设置`;
    $('modalTabs').innerHTML = '';
    const navs = [['layout','常规与布局'],['photo','相框与媒体'],['cards','卡片与看板'],['alerts','亮度与告警'],['sync','同步与比例纠偏']];
    let right = '';
    const pct = Math.round((cfg.uiScale || 1) * 100);
    if (setTab === 'layout') {
      right = `<div class="grid2">
        <div class="field"><label>布局模式</label><select id="sLayout"><option value="STACKED" ${cfg.layoutMode==='STACKED'?'selected':''}>堆叠双栏</option><option value="FLOATING" ${cfg.layoutMode==='FLOATING'?'selected':''}>浮动全屏</option></select></div>
        <div class="field"><label>相框位置</label><select id="sPos"><option value="LEFT" ${cfg.stackedFramePosition==='LEFT'?'selected':''}>左侧</option><option value="RIGHT" ${cfg.stackedFramePosition==='RIGHT'?'selected':''}>右侧</option></select></div>
        <div class="field"><label>相框分栏占比 (0.45 ~ 0.70)</label><input id="sSplit" type="number" step="0.02" min="0.45" max="0.70" value="${cfg.frameSplitRatio}"/></div>
        <div class="field"><label>浮动卡片透明度 (0.15 ~ 0.85)</label><input id="sAlpha" type="number" step="0.05" min="0.15" max="0.85" value="${cfg.floatingBgAlpha}"/></div>
        <div class="field"><label>堆叠固定卡片数 (1 ~ 6)</label><input id="sPinCnt" type="number" min="1" max="6" value="${cfg.stackedPinnedCount??4}"/></div>
        <div class="field"><label>浮动卡片缩放 (0.60 ~ 1.30)</label><input id="sFloatScale" type="number" step="0.05" min="0.60" max="1.30" value="${cfg.floatingCardScale??1.0}"/></div>
        <div class="field"><label>浮动卡片四角锚点</label><select id="sFloatAnc">${[['TOP_RIGHT','右上角'],['TOP_LEFT','左上角'],['BOTTOM_RIGHT','右下角'],['BOTTOM_LEFT','左下角']].map(([v,l])=>`<option value="${v}" ${(cfg.floatingAnchor||'TOP_RIGHT')===v?'selected':''}>${l}</option>`).join('')}</select></div>
      </div>
      <div class="ecard" style="margin-top:8px">
        <div style="font-size:13px;font-weight:600;color:#38bdf8">全局显示缩放：${pct}%（桌面推荐 100%）</div>
        <div class="preset-row">${[[0.68,'68%'],[0.78,'78% 平板'],[0.88,'88%'],[1.0,'100% 标准'],[1.15,'115%'],[1.28,'128%']].map(([v,l]) => `<button class="pchip ${Math.abs((cfg.uiScale||1)-v)<0.03?'active':''}" onclick="$setScale(${v})">${l}</button>`).join('')}</div>
        <input id="sScale" class="range-slider" type="range" min="55" max="135" value="${pct}" oninput="this.previousElementSibling.previousElementSibling.textContent='全局显示缩放：'+this.value+'%（桌面推荐 100%）'"/>
      </div>
      <div style="display:flex;gap:8px;margin-top:10px">
        <button class="mbtn" onclick="openModal('brightness')">打开亮度与缩放快捷弹窗</button>
        <button class="mbtn" onclick="closeModal();toggleNight()">夜间纯时钟待机</button>
        <button class="mbtn" onclick="closeModal();startWipeLock()">擦屏锁 30s</button>
      </div>`;
    } else if (setTab === 'photo') {
      right = `<div class="grid2">
        <div class="field"><label>轮播间隔 (秒)</label><input id="sInt" type="number" min="5" max="300" value="${cfg.photoIntervalSec}"/></div>
        <div class="field"><label>缩放适配</label><select id="sFit"><option value="FIT" ${cfg.photoScaleMode==='FIT'?'selected':''}>完整显示</option><option value="CROP" ${cfg.photoScaleMode==='CROP'?'selected':''}>裁切铺满</option></select></div>
        <div class="field"><label>相框样式</label><select id="sFStyle">${[['AMBIENT_BLUR','环境光晕'],['CLEAN_MATTE','极简哑光'],['POLAROID_CARD','拍立得白边'],['CINEMA_LETTERBOX','影院黑边']].map(([v,l])=>`<option value="${v}" ${cfg.photoFrameStyle===v?'selected':''}>${l}</option>`).join('')}</select></div>
        <div class="field"><label>过渡动画</label><select id="sTrans">${[['CROSSFADE','平滑淡入淡出'],['KEN_BURNS_PAN','慢速推拉缩放'],['SLIDE_CLEAN','俐落滑动'],['INSTANT','瞬间切换']].map(([v,l])=>`<option value="${v}" ${cfg.photoTransitionStyle===v?'selected':''}>${l}</option>`).join('')}</select></div>
        <div class="field"><label>排序方式</label><select id="sSort"><option value="SHUFFLE" ${cfg.photoSortOrder==='SHUFFLE'?'selected':''}>随机洗牌</option><option value="SEQUENTIAL" ${cfg.photoSortOrder==='SEQUENTIAL'?'selected':''}>顺序播放</option></select></div>
        <div class="field"><label>那年今日窗口 (±天)</label><input id="sOtd" type="number" min="0" max="15" value="${cfg.photoOnThisDayWindowDays??3}"/></div>
        <div class="field"><label>BGM 音量 (%)</label><input id="sBgmVol" type="number" min="0" max="100" value="${cfg.photoBgmVolumePct??35}"/></div>
        <div class="field"><label>视频最长播放 (秒, 0=完整)</label><input id="sVidMax" type="number" min="0" max="600" value="${cfg.photoVideoMaxSec??0}"/></div>
        <div class="field"><label>默认筛选关键词</label><input id="sFilterTxt" type="text" value="${esc(cfg.photoFilterText||'')}" placeholder="如：2024 或 旅行"/></div>
      </div>
      <div class="field" style="margin-top:6px"><label>自定义 BGM URL（留空使用服务端目录）</label><input id="sBgmUrl" type="text" value="${esc(cfg.photoBgmUrl||'')}" placeholder="https://...mp3"/></div>
      <div class="grid2">
        <label class="chk-row"><span>视频混播</span><input type="checkbox" id="sVid" ${cfg.photoIncludeVideos?'checked':''}/></label>
        <label class="chk-row"><span>视频静音</span><input type="checkbox" id="sMuted" ${cfg.photoVideoMuted?'checked':''}/></label>
        <label class="chk-row"><span>竖图双拼</span><input type="checkbox" id="sDual" ${cfg.photoAutoCollage?'checked':''}/></label>
        <label class="chk-row"><span>实况微动 (MVIMG)</span><input type="checkbox" id="sMotion" ${cfg.photoPlayMotion?'checked':''}/></label>
        <label class="chk-row"><span>净屏过滤</span><input type="checkbox" id="sNs" ${cfg.photoFilterNonScenic?'checked':''}/></label>
        <label class="chk-row"><span>连拍折叠</span><input type="checkbox" id="sCb" ${cfg.photoCollapseBursts?'checked':''}/></label>
        <label class="chk-row"><span>背景音乐 BGM</span><input type="checkbox" id="sBgm" ${cfg.photoBgmEnabled?'checked':''}/></label>
      </div>`;
    } else if (setTab === 'alerts') {
      right = `<div class="grid2">
        <div class="field"><label>日间起始小时 (5~11)</label><input id="sDayH" type="number" min="5" max="11" value="${cfg.dayStartHour??8}"/></div>
        <div class="field"><label>日间亮度 (%)</label><input id="sDayB" type="number" min="10" max="100" value="${cfg.dayBrightnessPct??70}"/></div>
        <div class="field"><label>晚间起始小时 (16~22)</label><input id="sEveH" type="number" min="16" max="22" value="${cfg.eveningStartHour??19}"/></div>
        <div class="field"><label>晚间亮度 (%)</label><input id="sEveB" type="number" min="5" max="80" value="${cfg.eveningBrightnessPct??25}"/></div>
        <div class="field"><label>夜间起始小时 (21~23)</label><input id="sNightH" type="number" min="21" max="23" value="${cfg.nightStartHour??23}"/></div>
        <div class="field"><label>夜间亮度 (%)</label><input id="sNightB" type="number" min="3" max="50" value="${cfg.nightBrightnessPct??5}"/></div>
        <div class="field"><label>CPU 告警阈值 (%)</label><input id="sCpuA" type="number" min="50" max="99" value="${cfg.cpuAlertThresholdPct??85}"/></div>
        <div class="field"><label>温度告警阈值 (°C)</label><input id="sTempA" type="number" min="45" max="105" value="${cfg.tempAlertThresholdC??75}"/></div>
        <div class="field"><label>磁盘告警阈值 (%)</label><input id="sDiskA" type="number" min="50" max="98" value="${cfg.diskAlertThresholdPct??85}"/></div>
        <div class="field"><label>日历默认视图</label><select id="sCalView"><option value="WEEK" ${cfg.calendarDefaultView==='WEEK'?'selected':''}>周视图</option><option value="COLLAPSED" ${cfg.calendarDefaultView==='COLLAPSED'?'selected':''}>收起摘要</option><option value="MONTH" ${cfg.calendarDefaultView==='MONTH'?'selected':''}>整月视图</option></select></div>
      </div>
      <label class="chk-row"><span>夜间自动进入极简纯时钟</span><input type="checkbox" id="sAutoNight" ${cfg.autoNightClockMode!==false?'checked':''}/></label>`;
    } else if (setTab === 'cards') {
      right = `<div class="grid2">
        <label class="chk-row"><span>日历卡片</span><input type="checkbox" id="sShowCal" ${cfg.showCalendarCard?'checked':''}/></label>
        <label class="chk-row"><span>Win PC 卡片</span><input type="checkbox" id="sShowPc" ${cfg.showPcCard?'checked':''}/></label>
        <label class="chk-row"><span>PVE 卡片</span><input type="checkbox" id="sShowPve" ${cfg.showPveCard?'checked':''}/></label>
        <label class="chk-row"><span>NAS 卡片</span><input type="checkbox" id="sShowNas" ${cfg.showOmvCard?'checked':''}/></label>
        <label class="chk-row"><span>迷你趋势线</span><input type="checkbox" id="sSpark" ${cfg.showSparklines?'checked':''}/></label>
        <label class="chk-row"><span>访客只读锁</span><input type="checkbox" id="sGuest" ${cfg.guestLockEnabled?'checked':''}/></label>
      </div>`;
    } else {
      right = `<div class="field"><label>Client ID</label><input id="sClient" type="text" value="${esc(cfg.client)}"/></div>
        <div class="hint" style="margin-bottom:10px">点击「从服务端同步平板参数」会拉取 10.1.1.31 devices.json 中对应的全部非敏感参数；比例纠偏会自动从 /display/config 同步。</div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <button class="mbtn pri" onclick="pullServerProfile()">从服务端同步平板参数</button>
          <a class="mbtn" style="text-decoration:none" href="${esc(api('/display/devices/'))}" target="_blank">打开分辨率调优页</a>
          <button class="mbtn danger" onclick="resetSettingsModal()">恢复默认</button>
        </div>`;
    }
    $('modalBody').innerHTML = `<div class="set-layout">
      <div class="set-nav">${navs.map(([k,l]) => `<button class="set-btn ${setTab===k?'active':''}" onclick="setSettingsTab('${k}')">${l}</button>`).join('')}</div>
      <div style="display:flex;flex-direction:column;justify-content:space-between;min-height:0">
        <div style="overflow-y:auto">${right}</div>
        <div style="display:flex;justify-content:flex-end;gap:8px;padding-top:10px;border-top:1px solid rgba(255,255,255,.08)">
          <button class="mbtn" onclick="closeModal()">取消</button>
          <button class="mbtn pri" onclick="saveSetDialog()">保存并应用</button>
        </div>
      </div>
    </div>`;
  }
  window.setSettingsTab = k => { setTab = k; renderSettingsDialog(); };
  window.$setScale = v => { const el = $('sScale'); if (el) { el.value = Math.round(v*100); el.oninput?.(); } };
  window.saveSetDialog = () => {
    const cfg = getCtx().getCfg();
    const gv = id => $(id)?.value;
    const gc = id => $(id)?.checked;
    if (gv('sLayout') != null) cfg.layoutMode = gv('sLayout');
    if (gv('sPos') != null) cfg.stackedFramePosition = gv('sPos');
    if (gv('sScale') != null) {
      const sv = Number(gv('sScale'));
      cfg.uiScale = Math.max(0.55, Math.min(1.35, sv > 2 ? sv / 100 : (sv || 1)));
    }
    if (gv('sAlpha') != null) cfg.floatingBgAlpha = Math.max(0.15, Math.min(0.85, parseFloat(gv('sAlpha')) || 0.52));
    if (gv('sSplit') != null) cfg.frameSplitRatio = Math.max(0.45, Math.min(0.70, parseFloat(gv('sSplit')) || 0.57));
    if (gv('sPinCnt') != null) cfg.stackedPinnedCount = Math.max(1, Math.min(6, parseInt(gv('sPinCnt'), 10) || 4));
    if (gv('sFloatScale') != null) cfg.floatingCardScale = Math.max(0.6, Math.min(1.3, parseFloat(gv('sFloatScale')) || 1.0));
    if (gv('sFloatAnc') != null) cfg.floatingAnchor = gv('sFloatAnc');
    if (gv('sInt') != null) cfg.photoIntervalSec = Math.max(5, Math.min(300, parseInt(gv('sInt'), 10) || 15));
    if (gv('sVidMax') != null) cfg.photoVideoMaxSec = Math.max(0, Math.min(600, parseInt(gv('sVidMax'), 10) || 0));
    if (gv('sFilterTxt') != null) cfg.photoFilterText = gv('sFilterTxt').trim();
    if (gv('sBgmUrl') != null) cfg.photoBgmUrl = gv('sBgmUrl').trim();
    if (gv('sFit') != null) cfg.photoScaleMode = gv('sFit');
    if (gv('sFStyle') != null) cfg.photoFrameStyle = gv('sFStyle');
    if (gv('sTrans') != null) cfg.photoTransitionStyle = gv('sTrans');
    if (gc('sVid') != null) cfg.photoIncludeVideos = gc('sVid');
    if (gc('sMuted') != null) cfg.photoVideoMuted = gc('sMuted');
    if (gc('sDual') != null) cfg.photoAutoCollage = gc('sDual');
    if (gc('sMotion') != null) cfg.photoPlayMotion = gc('sMotion');
    if (gc('sNs') != null) cfg.photoFilterNonScenic = gc('sNs');
    if (gc('sCb') != null) cfg.photoCollapseBursts = gc('sCb');
    if (gc('sShowCal') != null) cfg.showCalendarCard = gc('sShowCal');
    if (gc('sShowPc') != null) cfg.showPcCard = gc('sShowPc');
    if (gc('sShowPve') != null) cfg.showPveCard = gc('sShowPve');
    if (gc('sShowNas') != null) cfg.showOmvCard = gc('sShowNas');
    if (gc('sSpark') != null) cfg.showSparklines = gc('sSpark');
    if (gc('sGuest') != null) cfg.guestLockEnabled = gc('sGuest');
    if (gv('sClient') != null) cfg.client = gv('sClient').trim() || 'web-console';
    if (gv('sSort') != null) cfg.photoSortOrder = gv('sSort');
    if (gv('sOtd') != null) cfg.photoOnThisDayWindowDays = Math.max(0, Math.min(15, parseInt(gv('sOtd'), 10) || 3));
    if (gv('sEveB') != null) cfg.eveningBrightnessPct = Math.max(5, Math.min(80, parseInt(gv('sEveB'), 10) || 25));
    if (gv('sNightB') != null) cfg.nightBrightnessPct = Math.max(3, Math.min(50, parseInt(gv('sNightB'), 10) || 5));
    if (gc('sBgm') != null) cfg.photoBgmEnabled = gc('sBgm');
    if (gv('sBgmVol') != null) cfg.photoBgmVolumePct = Math.max(0, Math.min(100, parseInt(gv('sBgmVol'), 10) || 35));
    if (gv('sDayH') != null) cfg.dayStartHour = parseInt(gv('sDayH'), 10) || 8;
    if (gv('sDayB') != null) cfg.dayBrightnessPct = parseInt(gv('sDayB'), 10) || 70;
    if (gv('sEveH') != null) cfg.eveningStartHour = parseInt(gv('sEveH'), 10) || 19;
    if (gv('sNightH') != null) cfg.nightStartHour = parseInt(gv('sNightH'), 10) || 23;
    if (gv('sCpuA') != null) cfg.cpuAlertThresholdPct = parseInt(gv('sCpuA'), 10) || 85;
    if (gv('sTempA') != null) cfg.tempAlertThresholdC = parseInt(gv('sTempA'), 10) || 75;
    if (gv('sDiskA') != null) cfg.diskAlertThresholdPct = parseInt(gv('sDiskA'), 10) || 85;
    if (gv('sCalView') != null) cfg.calendarDefaultView = gv('sCalView');
    if (gc('sAutoNight') != null) cfg.autoNightClockMode = gc('sAutoNight');
    getCtx().saveCfg?.(); getCtx().applyLayout?.(); window.closeModal();
    window.toast?.('设置已保存生效');
  };

  window._fpModals = {
    renderFloorplan3D,
    renderHaosConsole,
    renderAppliances,
    renderEnergy,
    renderWeatherDetail,
    renderTempHistory,
    renderBrightnessScale,
    renderSettingsDialog,
    renderPcModal,
    renderPveModal,
    renderNasModal,
  };
})();
