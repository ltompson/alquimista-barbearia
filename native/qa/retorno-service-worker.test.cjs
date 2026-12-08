'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

test('service worker exibe o lembrete e direciona ao painel', async () => {
  const handlers = {};
  const notificacoes = [];
  const abertos = [];
  const self = {
    addEventListener: (tipo, cb) => handlers[tipo] = cb,
    registration: { showNotification: async (title, options) => notificacoes.push({ title, options }) },
    clients: { matchAll: async () => [], openWindow: async url => abertos.push(url) },
    location: { origin: 'https://example.invalid' }
  };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../../barbearia-frontend/public/painel-sw.js'), 'utf8'), { self, URL });
  let pendente;
  handlers.push({
    data: { text: () => 'Lembrete de retorno\nCliente Ficticio · 15 dias' },
    waitUntil: p => pendente = p
  });
  await pendente;
  assert.equal(notificacoes.length, 1);
  assert.equal(notificacoes[0].title, 'Lembrete de retorno');
  assert.equal(notificacoes[0].options.body, 'Cliente Ficticio · 15 dias');
  assert.equal(notificacoes[0].options.data.url, '/admin/painel');
  handlers.push({data: {text: () => 'Lembrete de fidelização\nCliente Ficticio · Completou 25 dias'}, waitUntil: p => pendente = p});
  await pendente;
  assert.equal(notificacoes[1].title, 'Lembrete de fidelização');
  assert.equal(notificacoes[1].options.body, 'Cliente Ficticio · Completou 25 dias');
  let fechado = false;
  handlers.notificationclick({
    notification: { close: () => fechado = true },
    waitUntil: p => pendente = p
  });
  await pendente;
  assert.equal(fechado, true);
  assert.deepEqual(abertos, ['https://example.invalid/admin/painel']);
});
