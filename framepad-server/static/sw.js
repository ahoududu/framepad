const FP_CACHE = 'framepad-shell-v3';
const SKIP_PREFIXES = [
  '/display/hub/', '/display/config', '/display/weather', '/display/clients',
  '/display/targets', '/display/security/', '/display/status',
  '/lite/config', '/lite/weather', '/media/transcode', '/remote', '/studio',
  '/updates/', '/api/', '/feed', '/timeline', '/thumb/', '/meta', '/stories', '/cities', '/bgm', '/state', '/upload',
];
self.addEventListener('install', e => {
  self.skipWaiting();
  e.waitUntil(caches.open(FP_CACHE).then(c => c.addAll(['./manifest.json']).catch(() => {})));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== FP_CACHE).map(k => caches.delete(k)))));
  self.clients.claim();
});
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  const u = new URL(e.request.url);
  if (SKIP_PREFIXES.some(p => u.pathname.includes(p))) return;
  e.respondWith(
    fetch(e.request).then(resp => {
      if (resp.ok && (u.pathname.endsWith('.html') || u.pathname.endsWith('.js') || u.pathname.endsWith('manifest.json'))) {
        const clone = resp.clone();
        caches.open(FP_CACHE).then(c => c.put(e.request, clone)).catch(() => {});
      }
      return resp;
    }).catch(() => caches.match(e.request))
  );
});
