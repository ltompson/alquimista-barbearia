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
const reviews = process.env.MAPS_REVIEWS_SUMMARY?.trim();
if (reviews) {
  const match = /^(0(?:\.\d)?|[1-4](?:\.\d)?|5(?:\.0)?)[|]([1-9]\d{0,8})[|](\d{4}-\d{2}-\d{2})$/.exec(reviews);
  if (!maps || !match || Number.isNaN(Date.parse(match[3])) || new Date(match[3]).toISOString().slice(0, 10) !== match[3])
    throw new Error('MAPS_REVIEWS_SUMMARY deve conter nota|quantidade|AAAA-MM-DD, com MAPS_URL configurado.');
  const marcador = /<meta\s+name="alquimista-maps-reviews-summary"\s+content(?:=""|='')?\s*\/?\s*>/;
  if (!marcador.test(resultado)) throw new Error('Marcador de avaliações não encontrado.');
  resultado = resultado.replace(marcador, '<meta name="alquimista-maps-reviews-summary" content="' + reviews + '">');
}
const address = process.env.BUSINESS_ADDRESS?.trim();
const site = process.env.SITE_URL?.trim();
const htmlEscape = v => v.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
if (address) {
  if (!maps || address.length > 250 || /[\r\n]/.test(address)) throw new Error('BUSINESS_ADDRESS deve ser um endereço comercial de uma linha.');
  const marcador = /<meta\s+name="alquimista-business-address"\s+content(?:=""|='')?\s*\/?\s*>/;
  if (!marcador.test(resultado)) throw new Error('Marcador de endereço não encontrado.');
  resultado = resultado.replace(marcador, () => '<meta name="alquimista-business-address" content="' + htmlEscape(address) + '">');
}
if (site) {
  const url = new URL(site);
  if (url.protocol !== 'https:' || url.pathname !== '/' || url.username || url.password || url.search || url.hash) throw new Error('SITE_URL deve ser uma origem pública HTTPS.');
  const jsonld = {'@context':'https://schema.org','@type':'HairSalon',name:'Alquimista Barbearia',url:url.href};
  if (address) jsonld.address = {'@type':'PostalAddress',streetAddress:address,addressCountry:'BR'};
  resultado = resultado.replace('</head>', () => '<link rel="canonical" href="' + htmlEscape(url.href) + '"><meta property="og:url" content="' + htmlEscape(url.href) + '"><script type="application/ld+json">' + JSON.stringify(jsonld).replace(/</g, '\\u003c') + '</script></head>');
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
// O agendamento público abre como página web, sem associar seu link ao app do painel.
fs.writeFileSync(file, resultado.replace(/<link\s+rel="manifest"[^>]*>/gi, ''));
// Compartilhadores de links leem o HTML inicial, sem executar Angular.
const tituloAdmin = 'Alquimista Barbearia | Painel Administrativo';
const descricaoAdmin = 'Acesso ao painel administrativo da Alquimista Barbearia.';
let adminHtml = resultado
  .replace(/<title>[^<]*<\/title>/, '<title>' + tituloAdmin + '</title>')
  .replace(/<meta\s+property="og:title"\s+content="[^"]*"\s*\/?\s*>/, '<meta property="og:title" content="' + tituloAdmin + '">')
  .replace(/<meta\s+property="og:description"\s+content="[^"]*"\s*\/?\s*>/, '<meta property="og:description" content="' + descricaoAdmin + '">')
  .replace(/<meta\s+name="description"\s+content="[^"]*"\s*\/?\s*>/, '<meta name="description" content="' + descricaoAdmin + '">')
  .replace(/<link\s+rel="canonical"[^>]*>/g, '')
  .replace(/<meta\s+property="og:url"[^>]*>/g, '')
  .replace(/<script type="application\/ld\+json">[\s\S]*?<\/script>/g, '')
  .replace('id="alquimista-startup-area">Agendamento online', 'id="alquimista-startup-area">Painel administrativo')
  .replace('</head>', '<meta name="robots" content="noindex, nofollow"></head>');
for (const rota of ['login', 'painel']) {
  const destino = path.join(path.dirname(file), 'admin', rota);
  fs.mkdirSync(destino, { recursive: true });
  const pagina = site
    ? adminHtml.replace('</head>', '<meta property="og:url" content="' + htmlEscape(new URL('/admin/' + rota, site).href) + '"></head>')
    : adminHtml;
  fs.writeFileSync(path.join(destino, 'index.html'), pagina);
  // Fallback explícito para regras de rewrite em hospedagem estática.
  fs.writeFileSync(path.join(path.dirname(file), 'admin-' + rota + '.html'), pagina);
}
console.log('Configuração estática da API e metadados administrativos aplicados.');
