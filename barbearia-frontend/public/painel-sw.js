// Apenas push e clique. Sem interceptar fetch, sem cache de dados ou pings.
self.addEventListener('install', event => event.waitUntil(self.skipWaiting()));
self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));
self.addEventListener('push', event => {
  event.waitUntil(self.registration.showNotification('Alquimista Barbearia', {
    body: 'Há uma atualização na agenda. Abra o painel para conferir.',
    icon: '/painel-192.png', badge: '/painel-192.png',
    data: { url: '/admin/painel' }
  }));
});
self.addEventListener('notificationclick', event => {
  event.notification.close();
  event.waitUntil((async () => {
    const target = new URL('/admin/painel', self.location.origin).href;
    for (const client of await self.clients.matchAll({type:'window', includeUncontrolled:true})) {
      if (client.url === target) { await client.focus(); return; }
    }
    await self.clients.openWindow(target);
  })());
});
