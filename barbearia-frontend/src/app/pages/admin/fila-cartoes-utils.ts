import type { ClientePainel } from './fidelizacao-utils';

export type EstadoFila = 'PENDENTE' | 'AGUARDANDO' | 'CONFIRMADO' | 'PULADO';
export interface ItemFila { id: number; estado: EstadoFila; }
export interface FilaSalva { itens: ItemFila[]; pausada: boolean; }

export function destinatarioFila(valor: string | null): string | null {
  if (!valor) return null;
  try {
    const u = new URL(valor);
    if (u.origin !== 'https://wa.me' || u.username || u.password || !/^\/55\d{10,11}$/.test(u.pathname)) return null;
    return u.origin + u.pathname;
  } catch { return null; }
}

/** Números compartilhados entre registros são tratados individualmente, fora do lote. */
export function elegiveisFila(todos: readonly ClientePainel[], visiveis: readonly ClientePainel[]): ClientePainel[] {
  const contagem = new Map<string, number>();
  const ids = new Map<number, number>();
  for (const c of todos) {
    ids.set(c.id, (ids.get(c.id) ?? 0) + 1);
    const destino = destinatarioFila(c.whatsapp);
    if (destino) contagem.set(destino, (contagem.get(destino) ?? 0) + 1);
  }
  return visiveis.filter(c => {
    const destino = destinatarioFila(c.whatsapp);
    return !!destino && contagem.get(destino) === 1 && ids.get(c.id) === 1 && Number.isSafeInteger(c.id) && c.id > 0;
  });
}

/** Armazena somente IDs e estados; nenhum nome, telefone, token, link ou PNG. */
export function lerFila(raw: string | null, agora = Date.now()): FilaSalva {
  const vazia: FilaSalva = { itens: [], pausada: false };
  try {
    const d = JSON.parse(raw ?? 'null');
    if (!d || !Array.isArray(d.itens) || typeof d.pausada !== 'boolean' || !Number.isFinite(d.atualizadoEm)
      || d.atualizadoEm > agora || agora - d.atualizadoEm >= 24 * 60 * 60 * 1000) return vazia;
    const ids = new Set<number>();
    const itens: ItemFila[] = [];
    for (const item of d.itens) {
      if (!item || !Number.isSafeInteger(item.id) || item.id <= 0 || ids.has(item.id)
        || !['PENDENTE', 'AGUARDANDO', 'CONFIRMADO', 'PULADO'].includes(item.estado)) return vazia;
      ids.add(item.id);
      itens.push({ id: item.id, estado: item.estado });
    }
    // Não retome uma fila ambígua/corrompida com mais de uma tentativa aberta.
    const primeiro = itens.find(i => i.estado === 'PENDENTE' || i.estado === 'AGUARDANDO');
    if (itens.filter(i => i.estado === 'AGUARDANDO').some(i => i !== primeiro)) return vazia;
    return { itens, pausada: d.pausada };
  } catch { return vazia; }
}
