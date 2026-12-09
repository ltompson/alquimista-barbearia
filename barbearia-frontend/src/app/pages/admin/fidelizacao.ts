import { Component, ChangeDetectionStrategy, computed, signal, inject, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AgendamentoService } from '../../services/agendamento';
import { AuthService } from '../../services/auth.service';
import { chaveContato, lerContatos, linkRetorno, ContatosLocais } from './contatos-retorno';
import { ciclosRetorno, dataRetornoBR, ReservaFidelizacao, FiltroFidelizacao, ClientePainel, painelRetorno, correspondeFiltro, hojeFortaleza } from './fidelizacao-utils';

@Component({
  selector: 'app-fidelizacao',
  imports: [CommonModule, FormsModule],
  templateUrl: './fidelizacao.html',
  styleUrl: './fidelizacao.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class Fidelizacao implements OnInit {
  private agenda = inject(AgendamentoService);
  private destroyRef = inject(DestroyRef);
  private auth = inject(AuthService);
  private contatos = signal<ContatosLocais>({});
  avisoContatos = signal('');
  private get chaveArmazenamento(): string | null {
    const usuario = this.auth.getUsuario();
    return usuario ? 'alquimista.fidelizacao.contatos.v1.'+encodeURIComponent(usuario) : null;
  }
  private carregarContatos(): void {
    try {
      const chave=this.chaveArmazenamento;
      this.contatos.set(chave ? lerContatos(localStorage.getItem(chave)) : {});
    } catch { this.contatos.set({}); this.avisoContatos.set('Controle local indisponível neste navegador.'); }
  }
  contatoRegistrado(c: ClientePainel): boolean {
    const chave=chaveContato(c);
    return !!chave && !!this.contatos()[chave];
  }
  podeRegistrar(c: ClientePainel): boolean { return chaveContato(c)!==null && this.chaveArmazenamento!==null; }
  linkContato(c: ClientePainel): string|null { return linkRetorno(c,location.origin+'/'); }
  alternarContato(c: ClientePainel): void {
    const id=chaveContato(c), chave=this.chaveArmazenamento;
    if(!id || !chave)return;
    try {
      const atual=lerContatos(localStorage.getItem(chave));
      if(atual[id])delete atual[id]; else atual[id]=new Date().toISOString();
      localStorage.setItem(chave,JSON.stringify(atual));
      this.contatos.set(atual);
      this.avisoContatos.set(atual[id]?'Contato marcado neste navegador.':'Marcação removida.');
    } catch { this.avisoContatos.set('Não foi possível salvar a marcação neste navegador.'); }
  }
  agendamentos = signal<readonly ReservaFidelizacao[]>([]);
  carregando = signal(false);
  erro = signal('');
  busca = signal('');
  filtro = signal<FiltroFidelizacao>('ACAO');
  dataHoje = signal(hojeFortaleza());
  ciclos = computed(() => painelRetorno(ciclosRetorno(this.agendamentos(), this.dataHoje()), this.dataHoje()));
  principais: readonly { id: FiltroFidelizacao; nome: string; detalhe: string }[] = [
    { id: 'ACAO', nome: 'Ação hoje', detalhe: 'Marcos e vencimentos' },
    { id: 'PROXIMO', nome: 'Próximos 7 dias', detalhe: 'Prepare os próximos contatos' },
    { id: 'TODOS', nome: 'Todos os clientes', detalhe: 'Carteira completa por profissional' }
  ];
  marcos: readonly { id: FiltroFidelizacao; nome: string }[] = [
    {id:'M15',nome:'15 dias'}, {id:'M20',nome:'20 dias'}, {id:'M25',nome:'25 dias'}, {id:'M30',nome:'30 dias'}
  ];
  categorias: readonly { id: FiltroFidelizacao; nome: string }[] = [
    {id:'COM_FREQUENCIA',nome:'Com frequência'}, {id:'SEM_FREQUENCIA',nome:'Sem frequência'},
    {id:'ATRASADO',nome:'Atrasados'}, {id:'REAGENDADOS',nome:'Reserva futura'}, {id:'ENCERRADOS',nome:'Marcos encerrados'}
  ];
  totais = computed(() => Object.fromEntries([...this.principais,...this.marcos,...this.categorias]
    .map(f => [f.id, this.ciclos().filter(c => correspondeFiltro(c,f.id)).length])) as Record<FiltroFidelizacao,number>);
  tituloLista = computed(() => [...this.principais,...this.marcos,...this.categorias].find(f => f.id === this.filtro())?.nome ?? 'Clientes');
  visiveis = computed(() => {
    const normalizar = (s: string) => s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase('pt-BR');
    const busca = normalizar(this.busca().trim());
    return this.ciclos().filter(c => correspondeFiltro(c,this.filtro())
      && (!busca || normalizar(c.cliente + ' ' + c.profissional).includes(busca)));
  });
  selecionar(filtro: FiltroFidelizacao): void { this.filtro.set(filtro); this.busca.set(''); }
  ngOnInit(): void { this.carregarContatos(); this.atualizar(); }
  atualizar(): void {
    if (this.carregando()) return;
    this.carregando.set(true);
    this.erro.set('');
    this.agenda.listarFidelizacao().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: dados => { this.dataHoje.set(hojeFortaleza()); this.agendamentos.set(dados); this.carregando.set(false); },
      error: () => { this.agendamentos.set([]); this.erro.set('Não foi possível consultar a fidelização. Tente atualizar a lista.'); this.carregando.set(false); }
    });
  }
  data = dataRetornoBR;
  rotulo(c: ClientePainel): string {
    if (c.agendamentoFuturo) return 'Já tem reserva futura';
    if (c.marcoHoje !== null) return 'Marco de hoje · ' + c.marcoHoje + ' dias';
    if (c.status === 'ATRASADO') return 'Lembrete atrasado';
    if (c.status === 'HOJE') return 'Lembrete de hoje';
    if (c.encerrado) return 'Marcos encerrados';
    return c.proximo7 ? 'Próximo nos 7 dias' : 'Dentro do prazo';
  }
  prazo(c: ClientePainel): string {
    const d = c.diasAteProximo;
    if (d === null) return 'Sem novo marco';
    if (d === 0) return 'Hoje';
    if (d < 0) return 'Há ' + Math.abs(d) + (d === -1 ? ' dia' : ' dias') + ' de atraso';
    return 'Faltam ' + d + (d === 1 ? ' dia' : ' dias');
  }
}
