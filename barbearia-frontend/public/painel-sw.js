// Apenas push e clique. Sem interceptar fetch, sem cache de dados ou pings.
self.addEventListener('install', event => event.waitUntil(self.skipWaiting()));
self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));
self.addEventListener('push', event => {
  let title = 'Alquimista Barbearia';
  let body = 'Há uma atualização na agenda. Abra o painel para conferir.';
  if (event.data) {
    const [kind, ...lines] = event.data.text().split('\n');
    if (['Novo agendamento', 'Agendamento cancelado', 'Agendamento reagendado', 'Lembrete de retorno', 'Lembrete de fidelização', 'Notificação de teste'].includes(kind) && lines.length) {
      title = kind;
      body = lines.join('\n').slice(0, 600);
    }
  }
  event.waitUntil(self.registration.showNotification(title, {
    body,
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
