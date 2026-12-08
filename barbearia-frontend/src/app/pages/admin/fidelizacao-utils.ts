import { linkClienteWhatsApp } from './agenda-utils';

import type { ReservaFidelizacao } from '../../services/agendamento';
export type { ReservaFidelizacao } from '../../services/agendamento';
export type StatusRetorno = 'ATRASADO' | 'HOJE' | 'PROXIMO' | 'PREVISTO' | 'SEM_FREQUENCIA';
export interface CicloRetorno {
  id: number;
  cliente: string;
  profissional: string;
  ultimo: string;
  ultimoDecorrido: string | null;
  diasDesdeUltimo: number | null;
  agendamentoFuturo: boolean;
  frequencia: number | null;
  proximo: string | null;
  ultimoAviso: string | null;
  proximoMarco: { dias: number; data: string } | null;
  status: StatusRetorno;
  whatsapp: string | null;
}

export function hojeFortaleza(agora = new Date()): string {
  const partes = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Fortaleza', year: 'numeric', month: '2-digit', day: '2-digit'
  }).formatToParts(agora);
  const valor = (tipo: string) => partes.find(p => p.type === tipo)?.value ?? '';
  return valor('year') + '-' + valor('month') + '-' + valor('day');
}

function diaISO(valor: string | null | undefined): string | null {
  if (!valor || !/^\d{4}-\d{2}-\d{2}$/.test(valor)) return null;
  const data = new Date(valor + 'T00:00:00Z');
  return Number.isNaN(data.getTime()) || data.toISOString().slice(0, 10) !== valor ? null : valor;
}

function somarDias(dia: string, dias: number): string {
  const data = new Date(dia + 'T00:00:00Z');
  data.setUTCDate(data.getUTCDate() + dias);
  return data.toISOString().slice(0, 10);
}

export function ciclosRetorno(reservas: readonly ReservaFidelizacao[], hoje = hojeFortaleza()): CicloRetorno[] {
  const limite = somarDias(hoje, 7);
  return reservas.flatMap(reserva => {
    const frequencia = reserva.frequenciaRetornoDias;
    const ultimo = diaISO(reserva.ultimoAgendamento);
    const proximo = diaISO(reserva.proximoLembrete);
    if (!ultimo) return [];
    // Compatível com o DTO anterior durante publicação coordenada.
    const decorrido = reserva.ultimoAgendamentoDecorrido === undefined
      ? (ultimo <= hoje ? ultimo : null) : diaISO(reserva.ultimoAgendamentoDecorrido);
    const ultimoDecorrido = decorrido && decorrido <= hoje ? decorrido : null;
    const diasDesdeUltimo = ultimoDecorrido === null ? null :
      Math.round((Date.parse(hoje + 'T00:00:00Z') - Date.parse(ultimoDecorrido + 'T00:00:00Z')) / 86400000);
    if (frequencia !== null && (![15, 20, 30].includes(frequencia) || !proximo)) return [];
    if (frequencia === null && reserva.proximoLembrete !== null) return [];
    const ultimoAviso = diaISO(reserva.ultimoAvisoAceito);
    // O marco usa a última reserva válida, inclusive futura, nunca uma anterior substituída.
    const proximoMarco = frequencia === null
      ? [15, 20, 25, 30].map(dias => ({ dias, data: somarDias(ultimo, dias) }))
        .find(m => m.data >= hoje && (!ultimoAviso || m.data > ultimoAviso)) ?? null
      : null;
    const status: StatusRetorno = proximo === null ? 'SEM_FREQUENCIA' : proximo < hoje ? 'ATRASADO' : proximo === hoje ? 'HOJE' : proximo <= limite ? 'PROXIMO' : 'PREVISTO';
    return [{
      id: reserva.id, cliente: reserva.cliente?.nome || 'Cliente',
      profissional: reserva.barbeiro?.nome || 'Barbeiro', ultimo, ultimoDecorrido,
      diasDesdeUltimo, agendamentoFuturo: ultimo > hoje, frequencia, proximo,
      ultimoAviso, proximoMarco, status, whatsapp: linkClienteWhatsApp(reserva.cliente?.telefone)
    }];
  }).sort((a, b) => (a.proximo ?? '9999-12-31').localeCompare(b.proximo ?? '9999-12-31')
    || (a.ultimoDecorrido ?? '9999-12-31').localeCompare(b.ultimoDecorrido ?? '9999-12-31') || a.id - b.id);
}

export type FiltroFidelizacao = 'ACAO' | 'TODOS' | 'PROXIMO' | 'ATRASADO' | 'COM_FREQUENCIA' | 'SEM_FREQUENCIA' | 'ENCERRADOS' | 'REAGENDADOS' | 'M15' | 'M20' | 'M25' | 'M30';
export const MARCOS = [15, 20, 25, 30] as const;

export interface ClientePainel extends CicloRetorno {
  marcoHoje: number | null;
  diasAteProximo: number | null;
  acaoHoje: boolean;
  proximo7: boolean;
  encerrado: boolean;
  prioridade: number;
}

export function painelRetorno(ciclos: readonly CicloRetorno[], hoje: string): ClientePainel[] {
  return ciclos.map(c => {
    const marcoHoje = !c.agendamentoFuturo && c.frequencia === null &&
      MARCOS.some(d => d === c.diasDesdeUltimo) ? c.diasDesdeUltimo : null;
    const dataProxima = c.frequencia === null ? c.proximoMarco?.data : c.proximo;
    const diasAteProximo = dataProxima ? Math.round((Date.parse(dataProxima + 'T00:00:00Z') - Date.parse(hoje + 'T00:00:00Z')) / 86400000) : null;
    const acaoHoje = !c.agendamentoFuturo && (marcoHoje !== null || c.status === 'ATRASADO' || c.status === 'HOJE');
    const proximo7 = !c.agendamentoFuturo && !acaoHoje && diasAteProximo !== null && diasAteProximo >= 1 && diasAteProximo <= 7;
    const encerrado = !c.agendamentoFuturo && c.frequencia === null && c.proximoMarco === null && marcoHoje === null;
    const prioridade = marcoHoje !== null ? 30 - marcoHoje : acaoHoje ? (c.status === 'ATRASADO' ? 20 : 21) : proximo7 ? 30 : c.agendamentoFuturo ? 60 : encerrado ? 50 : 40;
    return { ...c, marcoHoje, diasAteProximo, acaoHoje, proximo7, encerrado, prioridade };
  }).sort((a,b) => a.prioridade - b.prioridade
    || (a.diasAteProximo ?? Infinity) - (b.diasAteProximo ?? Infinity)
    || (b.diasDesdeUltimo ?? -1) - (a.diasDesdeUltimo ?? -1) || a.id - b.id);
}

export function correspondeFiltro(c: ClientePainel, filtro: FiltroFidelizacao): boolean {
  switch(filtro) {
    case 'TODOS': return true;
    case 'ACAO': return c.acaoHoje;
    case 'PROXIMO': return c.proximo7;
    case 'ATRASADO': return !c.agendamentoFuturo && c.status === 'ATRASADO';
    case 'COM_FREQUENCIA': return c.frequencia !== null;
    case 'SEM_FREQUENCIA': return c.frequencia === null;
    case 'ENCERRADOS': return c.encerrado;
    case 'REAGENDADOS': return c.agendamentoFuturo;
    default: return c.marcoHoje !== null && filtro === 'M' + c.marcoHoje;
  }
}

export function dataRetornoBR(dia: string): string {
  return dia.split('-').reverse().join('/');
}
