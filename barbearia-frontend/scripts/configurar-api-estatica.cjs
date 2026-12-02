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
fs.writeFileSync(file, html.replace(tag, '<meta name="alquimista-api-origin" content="' + url.origin + '">'));
console.log('Configuração estática da API aplicada.');
