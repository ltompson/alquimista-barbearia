import { describe, expect, it } from 'vitest';
import { ciclosRetorno, hojeFortaleza, ReservaFidelizacao } from './fidelizacao-utils';

const base: ReservaFidelizacao = { id: 1, cliente: { nome: 'Teste', telefone: '(86) 99999-0000' }, ultimoAgendamento: '2026-11-23', proximoLembrete: '2026-12-08', frequenciaRetornoDias: 15 };
describe('Ciclos de fidelização', () => {
  it('classifica vencimentos e usa fuso da barbearia', () => {
    expect(hojeFortaleza(new Date('2026-12-09T01:00:00Z'))).toBe('2026-12-08');
    expect(ciclosRetorno([base], '2026-12-08')[0]).toMatchObject({ proximo: '2026-12-08', status: 'HOJE', whatsapp: 'https://wa.me/5586999990000' });
    expect(ciclosRetorno([base], '2026-12-09')[0].status).toBe('ATRASADO');
    expect(ciclosRetorno([base], '2026-12-02')[0].status).toBe('PROXIMO');
  });
  it('ordena os ciclos retornados pelo servidor sem agrupar clientes por nome', () => {
    const nova = { ...base, id: 2, proximoLembrete: '2027-01-01', frequenciaRetornoDias: 20 };
    expect(ciclosRetorno([nova, base], '2026-12-08').map(c => c.id)).toEqual([1, 2]);
    expect(ciclosRetorno([nova], '2026-12-08')[0].status).toBe('PREVISTO');
  });
  it('inclui os antigos sem frequência e conta dias corridos desde a data agendada', () => {
    const antigo = { ...base, id: 3, ultimoAgendamento: '2026-11-25', ultimoAgendamentoDecorrido: '2026-11-25', frequenciaRetornoDias: null, proximoLembrete: null };
    const ciclos = ciclosRetorno([antigo, base], '2026-12-08');
    expect(ciclos.map(c => c.id)).toEqual([1, 3]);
    expect(ciclos[1]).toMatchObject({ status: 'SEM_FREQUENCIA', diasDesdeUltimo: 13, proximo: null, frequencia: null });
    expect(ciclosRetorno([{ ...antigo, ultimoAgendamento: '2026-12-31', ultimoAgendamentoDecorrido: '2026-12-31' }], '2027-01-01')[0].diasDesdeUltimo).toBe(1);
  });
  it('não conta dias negativos em reservas futuras e preserva a data passada', () => {
    const futuro = { ...base, ultimoAgendamento: '2026-12-12', ultimoAgendamentoDecorrido: '2026-12-03', frequenciaRetornoDias: null, proximoLembrete: null };
    expect(ciclosRetorno([futuro], '2026-12-08')[0]).toMatchObject({ agendamentoFuturo: true, diasDesdeUltimo: 5 });
    expect(ciclosRetorno([{ ...futuro, ultimoAgendamentoDecorrido: null }], '2026-12-08')[0].diasDesdeUltimo).toBeNull();
    expect(ciclosRetorno([{ ...futuro, ultimoAgendamento: '2026-12-08', ultimoAgendamentoDecorrido: '2026-12-08' }], '2026-12-08')[0].diasDesdeUltimo).toBe(0);
  });
  it('calcula os quatro marcos, pula datas perdidas e encerra após 30 dias', () => {
    const sem = { ...base, frequenciaRetornoDias: null, proximoLembrete: null, ultimoAgendamento: '2026-11-23' };
    for (const [hoje, dias] of [['2026-12-08', 15], ['2026-12-13', 20], ['2026-12-18', 25], ['2026-12-23', 30]] as const) {
      expect(ciclosRetorno([sem], hoje)[0].proximoMarco).toEqual({ dias, data: hoje });
    }
    expect(ciclosRetorno([{ ...sem, ultimoAvisoAceito: '2026-12-08' }], '2026-12-08')[0].proximoMarco?.dias).toBe(20);
    expect(ciclosRetorno([sem], '2026-12-09')[0].proximoMarco?.dias).toBe(20);
    expect(ciclosRetorno([sem], '2026-12-24')[0].proximoMarco).toBeNull();
    expect(ciclosRetorno([{ ...sem, ultimoAgendamento: '2026-12-12', ultimoAgendamentoDecorrido: '2026-11-23' }], '2026-12-08')[0].proximoMarco).toEqual({ dias: 15, data: '2026-12-27' });
    expect(ciclosRetorno([base], '2026-12-08')[0].proximoMarco).toBeNull();
  });
  it('mantém a data calculada pelo servidor e ignora registros inválidos', () => {
    expect(ciclosRetorno([{ ...base, ultimoAvisoAceito: '2026-12-08', proximoLembrete: '2026-12-23' }], '2026-12-08')[0].proximo).toBe('2026-12-23');
    expect(ciclosRetorno([{ ...base, proximoLembrete: '2026-02-30' }, { ...base, id: 2, frequenciaRetornoDias: 17 }], '2026-12-08')).toEqual([]);
  });
});
