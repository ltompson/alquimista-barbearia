import { describe, expect, it } from 'vitest';
import { chaveContato, lerContatos, linkRetorno } from './contatos-retorno';
import { ciclosRetorno, painelRetorno } from './fidelizacao-utils';
const reserva={id:1,cliente:{nome:'Cliente Demo',telefone:'86999990000'},ultimoAgendamento:'2026-11-24',frequenciaRetornoDias:null,proximoLembrete:null};
const ciclo=(hoje:string)=>painelRetorno(ciclosRetorno([reserva],hoje),hoje)[0];
describe('Contato manual',()=>{
  it('identifica cada marco sem alterar as regras da fidelização',()=>{
    expect(chaveContato(ciclo('2026-12-09'))).toBe('1:2026-11-24:m15');
    expect(chaveContato(ciclo('2026-12-14'))).toBe('1:2026-11-24:m20');
    expect(chaveContato(ciclo('2026-12-10'))).toBeNull();
    expect(chaveContato({...ciclo('2026-12-09'),agendamentoFuturo:true})).toBeNull();
  });
  it('prepara mensagem manual apenas para ação elegível',()=>{
    const url=new URL(linkRetorno(ciclo('2026-12-09'),'https://example.invalid/')!);
    expect(url.origin).toBe('https://wa.me');
    expect(url.searchParams.get('text')).toContain('Olá, Cliente!');
    expect(url.searchParams.get('text')).toContain('Se preferir não receber');
    expect(linkRetorno(ciclo('2026-12-10'),'https://example.invalid/')).toBe(ciclo('2026-12-10').whatsapp);
  });
  it('ignora armazenamento inválido, antigo ou arbitrário',()=>{
    const agora=Date.parse('2026-12-09T12:00:00Z');
    expect(lerContatos('invalid',agora)).toEqual({});
    expect(lerContatos(JSON.stringify({'1:2026-11-24:m15':'2026-12-09T10:00:00Z','2:2026-01-01:m15':'2026-01-16T10:00:00Z','__proto__':'2026-12-09'}),agora)).toEqual({'1:2026-11-24:m15':'2026-12-09T10:00:00Z'});
  });
  it('separa novo agendamento e nova recorrência do contato anterior',()=>{
    const c=ciclo('2026-12-09');
    expect(chaveContato({...c,id:2})).not.toBe(chaveContato(c));
    expect(chaveContato({...c,marcoHoje:null,frequencia:15,proximo:'2026-12-09'})).toBe('1:2026-11-24:2026-12-09');
  });
});