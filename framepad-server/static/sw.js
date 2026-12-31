const FP_CACHE = 'framepad-shell-v1';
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
  if (u.pathname.includes('/display/hub/') || u.pathname.includes('/updates/') || u.pathname.includes('/api/')) return;
  e.respondWith(
    fetch(e.request).then(resp => {
      if (resp.ok && (u.pathname.endsWith('.html') || u.pathname.endsWith('.js') || u.pathname.endsWith('.json'))) {
        const clone = resp.clone();
        caches.open(FP_CACHE).then(c => c.put(e.request, clone)).catch(() => {});
      }
      return resp;
    }).catch(() => caches.match(e.request))
  );
});
