/** Prepara um link oficial sem enviar mensagem ou alterar a reserva. */
export function linkConfirmacaoWhatsApp(base: string | null, texto: string): {url:string;preenchido:boolean}|null {
  if (!base) return null;
  try {
    const url = new URL(base);
    if (url.username || url.password || url.hash) return null;
    if (url.origin === 'https://wa.me' && /^\/message\/[A-Za-z0-9]+$/.test(url.pathname) && !url.search)
      return {url:url.href,preenchido:false};
    if (url.origin === 'https://wa.me' && /^\/55\d{10,11}$/.test(url.pathname) && !url.search) {
      url.searchParams.set('text',texto);
      return {url:url.href,preenchido:true};
    }
    if (url.origin === 'https://api.whatsapp.com' && url.pathname === '/send/' &&
      /^55\d{10,11}$/.test(url.searchParams.get('phone') ?? '') &&
      url.searchParams.getAll('phone').length===1 &&
      [...url.searchParams.keys()].every(k=>['phone','text','type','app_absent'].includes(k)) &&
      !url.searchParams.get('text')) {
      url.searchParams.set('text',texto);
      return {url:url.href,preenchido:true};
    }
  } catch {}
  return null;
}

export function mensagemComprovante(servico:string, profissional:string, dia:string, horario:string):string {
  return 'Olá! Tenho um agendamento na Alquimista Barbearia.\nServiço: '+servico+
    '\nBarbeiro: '+profissional+'\nData: '+dia+'\nHorário: '+horario+'.';
}
