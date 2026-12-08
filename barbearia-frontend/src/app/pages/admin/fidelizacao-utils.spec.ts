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
  it('mantém a data calculada pelo servidor e ignora registros inválidos', () => {
    expect(ciclosRetorno([{ ...base, ultimoAvisoAceito: '2026-12-08', proximoLembrete: '2026-12-23' }], '2026-12-08')[0].proximo).toBe('2026-12-23');
    expect(ciclosRetorno([{ ...base, proximoLembrete: '2026-02-30' }, { ...base, id: 2, frequenciaRetornoDias: 17 }], '2026-12-08')).toEqual([]);
  });
});
