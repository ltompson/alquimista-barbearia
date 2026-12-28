import type { CartaoFidelidade } from '../../services/agendamento';

/** Gera uma cópia local do cartão, sem enviar dados ou imagens a servidores. */
export async function gerarImagemCartao(cartao: CartaoFidelidade, nome: string): Promise<File> {
  const logo = new Image();
  const carregou = new Promise<void>((resolve, reject) => {
    logo.onload = () => resolve();
    logo.onerror = () => reject(new Error('Logo indisponível'));
  });
  logo.src = '/alquimista-marca-escura.svg';
  await carregou;
  const canvas = document.createElement('canvas');
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas indisponível');
  canvas.width = 1200;
  // Nomes longos são quebrados; não há truncamento de caracteres.
  ctx.font = '600 34px Arial, sans-serif';
  const linhas: string[] = [];
  let linha = '';
  for (const caractere of Array.from(nome.trim() || 'Cliente Alquimista')) {
    if (ctx.measureText(linha + caractere).width > 920 && linha) {
      linhas.push(linha); linha = '';
    }
    linha += caractere;
  }
  linhas.push(linha);
  canvas.height = 882 + (linhas.length - 1) * 43;
  const dourado = '#c79b50', creme = '#f8f1df';
  function retangulo(x: number, y: number, w: number, h: number, raio: number, cor: string, borda?: string) {
    ctx!.beginPath(); ctx!.roundRect(x, y, w, h, raio); ctx!.fillStyle = cor; ctx!.fill();
    if (borda) { ctx!.strokeStyle = borda; ctx!.lineWidth = 3; ctx!.stroke(); }
  }
  function texto(t: string, x: number, y: number, fonte: string, cor: string, alinhamento: CanvasTextAlign = 'center') {
    ctx!.font = fonte; ctx!.fillStyle = cor; ctx!.textAlign = alinhamento; ctx!.textBaseline = 'middle';
    ctx!.fillText(t, x, y);
  }
  ctx.fillStyle = '#181614'; ctx.fillRect(0, 0, canvas.width, canvas.height);
  retangulo(8, 8, 1184, canvas.height - 16, 42, '#181614', dourado);
  const proporcao = Math.min(270 / logo.naturalWidth, 200 / logo.naturalHeight);
  const w = logo.naturalWidth * proporcao, h = logo.naturalHeight * proporcao;
  ctx.drawImage(logo, 213 - w / 2, 143 - h / 2, w, h);
  ctx.fillStyle = dourado; ctx.fillRect(390, 67, 3, 151);
  texto('Sua fidelidade', 447, 104, 'bold 68px Georgia, serif', '#ffffff', 'left');
  texto('vale um corte.', 447, 179, 'bold 68px Georgia, serif', '#ffffff', 'left');
  const progresso = Math.min(10, Math.max(0, cartao.carimbos));
  for (let n = 1; n <= 11; n++) {
    const x = n <= 6 ? 150 + (n - 1) * 180 : 240 + (n - 7) * 180, y = n <= 6 ? 364 : 584;
    const concluido = n <= progresso, recompensa = n === 11;
    ctx.beginPath(); ctx.arc(x, y, 77, 0, 2 * Math.PI);
    ctx.fillStyle = concluido || recompensa ? dourado : creme; ctx.fill();
    ctx.strokeStyle = recompensa ? dourado : concluido ? '#f7e6bc' : '#fffdf4';
    ctx.lineWidth = 4; ctx.stroke();
    if (recompensa) {
      texto('11', x, y - 13, 'bold 60px Georgia, serif', '#342b20');
      texto('GRÁTIS', x, y + 37, 'bold 23px Arial, sans-serif', '#342b20');
    } else {
      texto(String(n).padStart(2, '0'), x, y - 38, 'bold 31px Arial, sans-serif', concluido ? '#231a0c' : '#716e69');
      if (concluido) {
        ctx.beginPath(); ctx.moveTo(x - 27, y + 7); ctx.lineTo(x - 7, y + 30); ctx.lineTo(x + 35, y - 22);
        ctx.lineWidth = 10; ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.strokeStyle = '#231a0c'; ctx.stroke();
      }
    }
  }
  texto('A cada 10 cortes, o 11º é por nossa conta.', 600, 724, 'bold 36px Arial, sans-serif', '#ffffff');
  retangulo(56, 776, 1088, 65 + (linhas.length - 1) * 43, 14, creme);
  texto('Nome:', 79, 809, 'bold 34px Arial, sans-serif', '#352e28', 'left');
  linhas.forEach((l, i) => texto(l, 196, 809 + i * 43, '600 34px Arial, sans-serif', '#352e28', 'left'));
  const blob = await new Promise<Blob>((resolve, reject) => canvas.toBlob(b => b ? resolve(b) : reject(new Error('PNG indisponível')), 'image/png'));
  return new File([blob], 'cartao-fidelidade-alquimista.png', {type: 'image/png'});
}
