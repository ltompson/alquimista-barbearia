import type { ClientePainel } from './fidelizacao-utils';

export type ContatosLocais = Record<string, string>;
const validade = 120 * 86400000;

export function chaveContato(c: ClientePainel): string | null {
  if (c.agendamentoFuturo || !c.acaoHoje || !c.whatsapp) return null;
  const marco = c.marcoHoje !== null ? 'm'+c.marcoHoje : c.proximo;
  return marco ? c.id+':'+c.ultimo+':'+marco : null;
}

/** Não guarda nome, telefone, mensagem ou token de sessão. */
export function lerContatos(raw: string | null, agora = Date.now()): ContatosLocais {
  try {
    const dados: unknown = JSON.parse(raw ?? '{}');
    if (!dados || typeof dados !== 'object' || Array.isArray(dados)) return {};
    return Object.fromEntries(Object.entries(dados).filter(([k,v]) =>
      /^\d+:\d{4}-\d{2}-\d{2}:(?:m(?:15|20|25|30)|\d{4}-\d{2}-\d{2})$/.test(k)
      && typeof v === 'string' && Number.isFinite(Date.parse(v))
      && Date.parse(v) <= agora && agora-Date.parse(v) < validade).slice(-2000));
  } catch { return {}; }
}

export function linkRetorno(c: ClientePainel, site: string): string | null {
  if (!c.whatsapp) return null;
  if (!chaveContato(c)) return c.whatsapp;
  const nome = c.cliente.trim().split(/\s+/)[0] || 'cliente';
  const url = new URL(c.whatsapp);
  if (url.origin !== 'https://wa.me' || !/^\/55\d{10,11}$/.test(url.pathname)) return null;
  url.searchParams.set('text', 'Olá, '+nome+'! Tudo bem? Aqui é da Alquimista Barbearia. Que tal reservar seu próximo horário? '+site+'\nSe preferir não receber lembretes, avise-nos.');
  return url.href;
}
