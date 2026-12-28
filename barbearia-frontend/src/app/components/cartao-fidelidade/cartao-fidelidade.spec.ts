import { CartaoFidelidadeComponent } from './cartao-fidelidade';

describe('CartaoFidelidadeComponent', () => {
  it('mantém dez carimbos e a décima primeira posição de recompensa', () => {
    const c = new CartaoFidelidadeComponent();
    expect(c.posicoes).toEqual([1,2,3,4,5,6,7,8,9,10,11]);
    expect(c.progresso).toBe(0);
    c.cartao = { carimbos: 6, totalRealizados: 6, recompensasDisponiveis: 0, faltam: 4, ultimosServicos: [] };
    expect(c.progresso).toBe(6);
    expect(c.dataBR('2026-12-20')).toBe('20/12/2026');
  });
});
