// Executado após ng build somente na hospedagem estática.
// Não escrever segredos: API_ORIGIN é a URL pública HTTPS do backend.
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const value = process.env.API_ORIGIN;
if (!value) throw new Error('Defina API_ORIGIN com a origem HTTPS pública do backend.');
const url = new URL(value);
if (url.protocol !== 'https:' || url.username || url.password ||
    url.pathname !== '/' || url.search || url.hash)
  throw new Error('API_ORIGIN deve ser uma origem HTTPS, sem caminho, credenciais ou parâmetros.');
const file = path.resolve(__dirname, '../dist/barbearia-frontend/browser/index.html');
const html = fs.readFileSync(file, 'utf8');
const tag = /<meta\s+name="alquimista-api-origin"\s+content(?:=""|='')?\s*\/?\s*>/;
if (!tag.test(html)) throw new Error('Marcador de configuração não encontrado no index.html.');
let resultado = html.replace(tag, '<meta name="alquimista-api-origin" content="' + url.origin + '">');
const maps = process.env.MAPS_URL?.trim();
if (maps) {
  const destino = new URL(maps);
  if (destino.origin !== 'https://maps.app.goo.gl' ||
      !/^\/[a-zA-Z0-9]+$/.test(destino.pathname) || destino.search || destino.hash ||
      destino.username || destino.password)
    throw new Error('MAPS_URL deve ser um link HTTPS compartilhado pelo Google Maps.');
  const marcador = /<meta\s+name="alquimista-maps-url"\s+content(?:=""|='')?\s*\/?\s*>/;
  if (!marcador.test(resultado)) throw new Error('Marcador de localização não encontrado.');
  resultado = resultado.replace(marcador, '<meta name="alquimista-maps-url" content="' + destino.href + '">');
}
const embed = process.env.MAPS_EMBED_URL?.trim();
if (embed) {
  const destino = new URL(embed);
  if (!maps || destino.origin !== 'https://www.google.com' ||
      destino.pathname !== '/maps/embed' || destino.username || destino.password || destino.hash ||
      destino.searchParams.getAll('pb').length !== 1 ||
      [...destino.searchParams.keys()].some(k => k !== 'pb') ||
      !/^![A-Za-z0-9]/.test(destino.searchParams.get('pb') ?? ''))
    throw new Error('MAPS_EMBED_URL deve ser o src HTTPS oficial de Incorporar um mapa, com MAPS_URL configurado.');
  const marcador = /<meta\s+name="alquimista-maps-embed-url"\s+content(?:=""|='')?\s*\/?\s*>/;
  if (!marcador.test(resultado)) throw new Error('Marcador de mapa incorporado não encontrado.');
  resultado = resultado.replace(marcador, '<meta name="alquimista-maps-embed-url" content="' + destino.href.replace(/&/g, '&amp;').replace(/"/g, '&quot;') + '">');
}
const whatsapp = process.env.WHATSAPP_URL?.trim();
if (whatsapp) {
  const destino = new URL(whatsapp);
  const curto = destino.origin === 'https://wa.me' &&
    /^\/(?:[1-9]\d{7,14}|message\/[A-Za-z0-9]+)$/.test(destino.pathname) && !destino.search;
  const compartilhado = destino.origin === 'https://api.whatsapp.com' && destino.pathname === '/send/' &&
    /^[1-9]\d{7,14}$/.test(destino.searchParams.get('phone') ?? '') &&
    [...destino.searchParams.keys()].every(k => ['phone', 'text', 'type', 'app_absent'].includes(k)) &&
    destino.searchParams.getAll('phone').length === 1 && !destino.searchParams.get('text');
  if (destino.username || destino.password || destino.hash || !(curto || compartilhado))
    throw new Error('WHATSAPP_URL deve ser um link HTTPS oficial do WhatsApp sem mensagem automática.');
  const marcador = /<meta\s+name="alquimista-whatsapp-url"\s+content(?:=""|='')?\s*\/?\s*>/;
  if (!marcador.test(resultado)) throw new Error('Marcador de WhatsApp não encontrado.');
  resultado = resultado.replace(marcador, '<meta name="alquimista-whatsapp-url" content="' + destino.href.replace(/&/g, '&amp;').replace(/"/g, '&quot;') + '">');
}
fs.writeFileSync(file, resultado);
console.log('Configuração estática da API aplicada.');
