// Fast offline-first Service Worker (Stale-While-Revalidate) for PM-4 Motor Tracker
const CACHE_NAME = 'motor-tracker-v2.9.0';
const CORE_ASSETS = [
  './',
  './index.html',
  './styles.css',
  './app.js',
  './manifest.webmanifest',
  './motors.json',
  './icons/mgi-logo.png',
  './icons/drawer-cover.jpg',
  './icons/icon-192.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(CORE_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== CACHE_NAME)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

async function notifyUpdated() {
  const clients = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
  clients.forEach((client) => client.postMessage({ type: 'SW_UPDATED', version: CACHE_NAME }));
}

function responseChanged(prev, next) {
  if (!prev || !next) return false;
  const prevEtag = prev.headers.get('etag');
  const nextEtag = next.headers.get('etag');
  if (prevEtag && nextEtag) return prevEtag !== nextEtag;
  const prevMod = prev.headers.get('last-modified');
  const nextMod = next.headers.get('last-modified');
  if (prevMod && nextMod) return prevMod !== nextMod;
  const prevLen = prev.headers.get('content-length');
  const nextLen = next.headers.get('content-length');
  if (prevLen && nextLen) return prevLen !== nextLen;
  return false;
}

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);

  // Never intercept PWABuilder Digital Asset Links or cross-origin requests
  if (url.pathname.includes('/.well-known/')) return;
  if (url.origin !== self.location.origin) return;

  const isBypassCache = url.searchParams.has('t');
  const isAppShellOrData =
    request.mode === 'navigate' ||
    url.pathname.endsWith('.html') ||
    url.pathname.endsWith('.js') ||
    url.pathname.endsWith('.css') ||
    url.pathname.endsWith('.json') ||
    url.pathname.endsWith('.webmanifest') ||
    url.pathname.endsWith('/');

  if (isAppShellOrData && !isBypassCache) {
    // Instant cache-first startup + silent background revalidation (auto-updates on GitHub push)
    const cacheKey = request.mode === 'navigate' ? './index.html' : request;
    event.respondWith(
      caches.open(CACHE_NAME).then(async (cache) => {
        const cached = (await cache.match(cacheKey)) || (await cache.match(request));

        const refreshPromise = fetch(request, { cache: 'no-cache' })
          .then(async (networkRes) => {
            if (networkRes && networkRes.status === 200) {
              const changed = cached && responseChanged(cached, networkRes);
              await cache.put(cacheKey, networkRes.clone());
              if (changed && !url.pathname.endsWith('.json')) {
                notifyUpdated();
              }
            }
            return networkRes;
          })
          .catch(() => cached || new Response('', { status: 503, statusText: 'Offline' }));

        if (cached) {
          event.waitUntil(refreshPromise);
          return cached;
        }
        return refreshPromise;
      })
    );
    return;
  }

  // Cache-first for static icons/images and explicit force-sync requests fall through to network
  if (isBypassCache) return;

  event.respondWith(
    caches.match(request).then((cached) => {
      if (cached) return cached;
      return fetch(request).then((response) => {
        if (response && response.status === 200) {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
        }
        return response;
      });
    })
  );
});
