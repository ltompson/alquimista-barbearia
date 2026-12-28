import { describe, expect, it } from 'vitest';
import { destinatarioFila, elegiveisFila, lerFila } from './fila-cartoes-utils';
import type { ClientePainel } from './fidelizacao-utils';

const c = (id: number, whatsapp: string | null) => ({ id, whatsapp } as ClientePainel);
describe('fila de cartões', () => {
  it('valida o destino e ignora a mensagem embutida', () => {
    expect(destinatarioFila('https://wa.me/5586999990000?text=QA')).toBe('https://wa.me/5586999990000');
    for (const invalido of [null, 'https://wa.me.evil.test/5586999990000', 'http://wa.me/5586999990000',
      'https://user@wa.me/5586999990000', 'https://wa.me/123', 'https://wa.me/5586999990000/outro']) {
      expect(destinatarioFila(invalido)).toBeNull();
    }
  });
  it('exclui telefones compartilhados mesmo quando o outro registro está fora do filtro', () => {
    const todos = [c(1, 'https://wa.me/5586999990000'), c(2, 'https://wa.me/5586999990000?text=QA'),
      c(3, 'https://wa.me/5586999990001'), c(4, null)];
    expect(elegiveisFila(todos, [todos[0], todos[2], todos[3]]).map(x => x.id)).toEqual([3]);
  });
  it('restaura somente identificadores e estados válidos', () => {
    const itens = [{ id: 1, estado: 'CONFIRMADO', token: 'nao-persistir' }, { id: 2, estado: 'AGUARDANDO', nome: 'QA' }, { id: 3, estado: 'PENDENTE' }];
    expect(lerFila(JSON.stringify({ itens, pausada: true, atualizadoEm: 100 }), 101)).toEqual({
      itens: [{ id: 1, estado: 'CONFIRMADO' }, { id: 2, estado: 'AGUARDANDO' }, { id: 3, estado: 'PENDENTE' }], pausada: true
    });
    for (const invalidos of [[{ id: 1, estado: 'PENDENTE' }, { id: 1, estado: 'AGUARDANDO' }],
      [{ id: 1, estado: 'PENDENTE' }, { id: 2, estado: 'AGUARDANDO' }], [{ id: -1, estado: 'PENDENTE' }],
      [{ id: 1, estado: 'ENVIADO_AUTOMATICAMENTE' }]]) {
      expect(lerFila(JSON.stringify({ itens: invalidos, pausada: false, atualizadoEm: 100 }), 101).itens).toEqual([]);
    }
    expect(lerFila(JSON.stringify({ itens, pausada: false, atualizadoEm: 100 }), 100 + 24 * 60 * 60 * 1000).itens).toEqual([]);
  });
});
