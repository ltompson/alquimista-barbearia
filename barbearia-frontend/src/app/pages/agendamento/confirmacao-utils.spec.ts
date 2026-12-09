import { describe, expect, it } from 'vitest';
import { linkConfirmacaoWhatsApp, mensagemComprovante } from './confirmacao-utils';
describe('Comprovante e WhatsApp',()=>{
  it('preenche os detalhes no número configurado, sem telefone ou nome do cliente',()=>{
    const texto=mensagemComprovante('Corte & barba','Profissional Demo','12/12/2026','09:00');
    const link=linkConfirmacaoWhatsApp('https://wa.me/5586999990000',texto)!;
    expect(link.preenchido).toBe(true);
    expect(new URL(link.url).searchParams.get('text')).toBe(texto);
    expect(texto).toContain('12/12/2026');
  });
  it('preserva o link comercial curto e oferece cópia separada',()=>{
    expect(linkConfirmacaoWhatsApp('https://wa.me/message/DEMO','texto')).toEqual({url:'https://wa.me/message/DEMO',preenchido:false});
  });
  it('rejeita destinos não oficiais, credenciais e link ausente',()=>{
    for(const url of [null,'https://example.invalid/5586999990000','https://wa.me@evil.invalid/5586999990000','https://wa.me/5586999990000?text=outro'])
      expect(linkConfirmacaoWhatsApp(url,'texto')).toBeNull();
  });
  it('preenche link oficial api.whatsapp.com',()=>{
    const link=linkConfirmacaoWhatsApp('https://api.whatsapp.com/send/?phone=5586999990000','Olá')!;
    expect(new URL(link.url).searchParams.get('text')).toBe('Olá');
  });
});