import { ChangeDetectionStrategy, Component, computed, DestroyRef, inject, input, OnInit, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AgendamentoService, type CartaoFidelidade } from '../../services/agendamento';
import { AuthService } from '../../services/auth.service';
import { CartaoFidelidadeComponent } from '../../components/cartao-fidelidade/cartao-fidelidade';
import { gerarImagemCartao } from '../../components/cartao-fidelidade/cartao-imagem';
import type { ClientePainel } from './fidelizacao-utils';
import { destinatarioFila, elegiveisFila, lerFila, type ItemFila, type EstadoFila } from './fila-cartoes-utils';

interface Preparado {
  id: number;
  nome: string;
  destino: string;
  cartao: CartaoFidelidade;
  arquivo: File;
  link: string;
  criadoEm: number;
}

@Component({
  selector: 'app-fila-cartoes',
  imports: [CartaoFidelidadeComponent],
  templateUrl: './fila-cartoes.html',
  styleUrl: './fila-cartoes.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class FilaCartoes implements OnInit {
  readonly clientes = input.required<readonly ClientePainel[]>();
  readonly visiveis = input.required<readonly ClientePainel[]>();
  readonly iniciada = output<void>();
  private readonly agenda = inject(AgendamentoService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private versao = 0;
  private chave: string | null = null;
  private usuario = '';
  private escopo(): string { return this.auth.getUsuario() + ':' + this.auth.getRole() + ':' + (this.auth.getBarbeiroId() ?? ''); }
  private sessao = '';
  private readonly ids = signal<readonly number[]>([]);
  readonly itens = signal<readonly ItemFila[]>([]);
  readonly pausada = signal(false);
  readonly preparado = signal<Preparado | null>(null);
  readonly ocupado = signal(false);
  readonly aviso = signal('');
  readonly ativa = computed(() => this.itens().length > 0);
  readonly elegiveis = computed(() => elegiveisFila(this.clientes(), this.visiveis()));
  readonly selecionados = computed(() => this.elegiveis().filter(c => this.ids().includes(c.id)));
  readonly todos = computed(() => this.elegiveis().length > 0 && this.selecionados().length === this.elegiveis().length);
  readonly atual = computed(() => this.itens().find(i => i.estado === 'PENDENTE' || i.estado === 'AGUARDANDO') ?? null);
  readonly clienteAtual = computed(() => {
    const item = this.atual();
    return item ? elegiveisFila(this.clientes(), this.clientes()).find(c => c.id === item.id) ?? null : null;
  });
  readonly confirmados = computed(() => this.itens().filter(i => i.estado === 'CONFIRMADO').length);
  readonly pulados = computed(() => this.itens().filter(i => i.estado === 'PULADO').length);
  readonly progresso = computed(() => this.confirmados() + this.pulados());

  ngOnInit(): void {
    this.usuario = this.auth.getUsuario();
    this.sessao = this.escopo();
    if (!this.usuario) return;
    this.chave = 'alquimista.fila-cartoes.v1.' + encodeURIComponent(this.usuario) + '.' + this.auth.getRole() + '.' + (this.auth.getBarbeiroId() ?? '');
    try {
      const recuperada = lerFila(sessionStorage.getItem(this.chave));
      this.itens.set(recuperada.itens);
      this.pausada.set(recuperada.pausada);
    } catch { this.aviso.set('Não foi possível recuperar a fila neste navegador.'); }
  }

  elegivel(c: ClientePainel): boolean { return this.elegiveis().some(item => item.id === c.id); }
  selecionado(id: number): boolean { return this.selecionados().some(c => c.id === id); }
  alternar(c: ClientePainel): void {
    if (this.ativa() || !this.elegivel(c)) return;
    const atuais = this.selecionados().map(item => item.id);
    this.ids.set(atuais.includes(c.id) ? atuais.filter(id => id !== c.id) : [...atuais, c.id]);
  }
  alternarTodos(): void {
    if (this.ativa()) return;
    this.ids.set(this.todos() ? [] : this.elegiveis().map(c => c.id));
  }
  limparSelecao(): void { if (!this.ativa()) this.ids.set([]); }

  private persistir(): void {
    if (!this.chave) return;
    try {
      if (!this.itens().length) sessionStorage.removeItem(this.chave);
      else sessionStorage.setItem(this.chave, JSON.stringify({ itens: this.itens(), pausada: this.pausada(), atualizadoEm: Date.now() }));
    } catch { this.aviso.set('A fila não pode ser salva neste navegador. Mantenha esta aba aberta até concluir.'); }
  }

  iniciar(): void {
    const clientes = this.selecionados();
    if (this.ativa() || !clientes.length || !this.usuario || this.escopo() !== this.sessao) return;
    if (!confirm('Confirme que os ' + clientes.length + ' clientes selecionados autorizaram o contato. Cada link privado anterior será invalidado somente quando o cartão daquele cliente for preparado.')) return;
    this.itens.set(clientes.map(c => ({ id: c.id, estado: 'PENDENTE' })));
    this.ids.set([]);
    this.pausada.set(false);
    this.aviso.set('');
    this.persistir();
    this.iniciada.emit();
  }

  private limparPreparado(): void {
    ++this.versao;
    this.preparado.set(null);
  }

  private coincide(c: ClientePainel, destino: string): boolean {
    const atual = this.clienteAtual();
    return !this.destroyRef.destroyed && this.escopo() === this.sessao && !!atual
      && atual.id === c.id && atual.cliente === c.cliente && destinatarioFila(atual.whatsapp) === destino && !this.pausada();
  }

  async preparar(): Promise<void> {
    const c = this.clienteAtual();
    const destino = c ? destinatarioFila(c.whatsapp) : null;
    if (!c || !destino || this.atual()?.estado !== 'PENDENTE' || this.ocupado() || this.pausada() || this.escopo() !== this.sessao) return;
    this.limparPreparado();
    const versao = this.versao;
    this.ocupado.set(true);
    this.aviso.set('');
    try {
      const { token, cartao } = await firstValueFrom(this.agenda.compartilharCartao(c.id).pipe(takeUntilDestroyed(this.destroyRef)));
      if (versao !== this.versao || !this.coincide(c, destino)) return;
      const url = new URL(destino);
      const nome = c.cliente.trim().split(/\s+/)[0] || 'cliente';
      const progresso = cartao.recompensasDisponiveis > 0
        ? 'Você já tem corte gratuito disponível!'
        : 'Você tem ' + cartao.carimbos + ' de 10 carimbos. Faltam ' + cartao.faltam + ' para ganhar seu corte gratuito.';
      url.searchParams.set('text', 'Olá, ' + nome + '! Seu cartão fidelidade da Alquimista Barbearia foi atualizado. ' +
        progresso + '\nVeja seu cartão privado: ' + location.origin + '/#cartao=' + encodeURIComponent(token) +
        '\nAlquimista Barbearia — Estilo em cada detalhe.');
      const arquivo = await gerarImagemCartao(cartao, c.cliente);
      if (versao === this.versao && this.coincide(c, destino)) {
        this.preparado.set({ id: c.id, nome: c.cliente, destino, cartao, arquivo, link: url.href, criadoEm: Date.now() });
      }
    } catch {
      if (!this.destroyRef.destroyed && versao === this.versao) this.aviso.set('Não foi possível preparar o cartão. Tente novamente ou pule este cliente.');
    } finally {
      if (!this.destroyRef.destroyed && versao === this.versao) this.ocupado.set(false);
    }
  }

  private valido(p: Preparado): boolean {
    const c = this.clienteAtual();
    return !!c && this.atual()?.estado === 'PENDENTE' && p === this.preparado() &&
      c.id === p.id && c.cliente === p.nome && this.coincide(c, p.destino) &&
      destinatarioFila(p.link) === p.destino && Date.now() - p.criadoEm < 120_000;
  }
  private pronto(): Preparado | null {
    const p = this.preparado();
    if (!p || this.ocupado()) return null;
    if (!this.valido(p)) {
      this.limparPreparado();
      this.aviso.set('O cartão precisa ser atualizado. Prepare novamente antes de enviar.');
      return null;
    }
    return p;
  }

  podeCopiar(): boolean {
    try {
      return typeof ClipboardItem !== 'undefined' && typeof navigator.clipboard?.write === 'function' &&
        (typeof ClipboardItem.supports !== 'function' || ClipboardItem.supports('image/png'));
    } catch { return false; }
  }

  async copiarEAbrir(): Promise<void> {
    const p = this.pronto();
    if (!p || !this.podeCopiar()) return;
    this.ocupado.set(true);
    this.aviso.set('');
    let janela: Window | null = null;
    try {
      // Inicie ambas operações durante o clique; preserve a fila na aba original.
      const copia = navigator.clipboard.write([new ClipboardItem({'image/png': p.arquivo})]);
      // Registre eventual rejeição mesmo que a abertura da aba falhe.
      void copia.catch(() => {});
      janela = window.open('about:blank', '_blank');
      if (!janela) {
        this.aviso.set('O navegador bloqueou a nova aba. Baixe o PNG e abra a conversa pelo link.');
        return;
      }
      janela.opener = null;
      await copia;
      if (!this.valido(p)) { janela.close(); return; }
      janela.location.replace(p.link);
      this.mudarEstado('AGUARDANDO');
      this.aviso.set('Cole a imagem na conversa correta, envie e volte aqui para confirmar.');
    } catch {
      janela?.close();
      if (!this.destroyRef.destroyed) this.aviso.set('Não foi possível copiar a imagem. Baixe o PNG e abra a conversa pelo link.');
    } finally {
      if (!this.destroyRef.destroyed) this.ocupado.set(false);
    }
  }

  baixar(): void {
    const p = this.pronto();
    if (!p) return;
    const url = URL.createObjectURL(p.arquivo);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'cartao-fidelidade-' + p.id + '.png';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 30_000);
    this.aviso.set('Anexe apenas o PNG deste cliente à conversa correta.');
  }

  abrirConversa(): void {
    const p = this.pronto();
    if (!p) return;
    const janela = window.open('about:blank', '_blank');
    if (!janela) { this.aviso.set('Permita a abertura da nova aba para continuar.'); return; }
    try {
      janela.opener = null;
      janela.location.replace(p.link);
      this.mudarEstado('AGUARDANDO');
      this.aviso.set('Anexe o PNG, envie e volte para confirmar.');
    } catch {
      janela.close();
      this.aviso.set('Não foi possível abrir a conversa. Tente novamente.');
    }
  }

  private mudarEstado(estado: EstadoFila): void {
    const item = this.atual();
    if (!item) return;
    this.itens.update(itens => itens.map(i => i.id === item.id ? { ...i, estado } : i));
    this.limparPreparado();
    this.persistir();
  }
  confirmarEnvio(): void {
    if (this.ocupado() || this.pausada() || this.atual()?.estado !== 'AGUARDANDO' || !this.clienteAtual()) return;
    this.aviso.set('');
    this.mudarEstado('CONFIRMADO');
  }
  tentarNovamente(): void {
    if (this.ocupado() || this.pausada() || this.atual()?.estado !== 'AGUARDANDO') return;
    this.aviso.set('');
    this.mudarEstado('PENDENTE');
  }
  pular(): void {
    if (this.ocupado() || this.pausada() || !this.atual()) return;
    this.aviso.set('');
    this.mudarEstado('PULADO');
  }
  alternarPausa(): void {
    if (this.ocupado()) return;
    this.pausada.update(v => !v);
    this.limparPreparado();
    this.aviso.set('');
    this.persistir();
  }
  encerrar(): void {
    if (this.ocupado() || (this.atual() && !confirm('Encerrar esta fila? Os cartões restantes não serão enviados.'))) return;
    this.limparPreparado();
    this.itens.set([]);
    this.ids.set([]);
    this.pausada.set(false);
    this.aviso.set('');
    this.persistir();
  }
}
