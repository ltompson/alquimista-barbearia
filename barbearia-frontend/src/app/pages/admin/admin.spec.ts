import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Admin } from './admin';
import { hojeFortaleza } from './fidelizacao-utils';
import { AuthService } from '../../services/auth.service';

describe('Reagendamento administrativo', () => {
  let fixture: ComponentFixture<Admin>;
  let component: Admin;
  let http: HttpTestingController;
  let administrador: boolean;
  let barbeiroVinculado: number | null;
  const api = '/api';
  const reserva = { id: 42, cliente: { nome: 'Cliente fictício', telefone: '(86) 99999-0000' }, barbeiro: { nome: 'Profissional A' },
    servico: { nome: 'Corte' }, dataHora: '2026-12-02T09:00:00', status: 'AGENDADO' };
  const dataFutura = () => { const d = new Date(); d.setDate(d.getDate() + 2); return d; };

  beforeEach(async () => {
    administrador = true;
    barbeiroVinculado = null;
    await TestBed.configureTestingModule({
      imports: [Admin],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: AuthService, useValue: {
          isAdmin: () => administrador, getBarbeiroId: () => barbeiroVinculado,
          getRole: () => administrador ? 'ADMIN' : 'FUNCIONARIO',
          getUsuario: () => 'teste', logout: vi.fn()
        }}]
    }).compileComponents();
    fixture = TestBed.createComponent(Admin);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => { http.verify(); fixture.destroy(); localStorage.removeItem('alquimista.fidelizacao.contatos.v1.teste'); });

  it('exibe as oito seções administrativas incluindo Fidelização, Notificações e Minha conta', () => {
    vi.spyOn(component, 'isMobile').mockReturnValue(false);
    fixture.detectChanges();
    for (const url of ['/agendamentos', '/barbeiros/todos', '/servicos/todos', '/admin', '/bloqueios/todos']) {
      http.expectOne(api + url).flush([]);
    }
    fixture.detectChanges();
    const menu = Array.from(fixture.nativeElement.querySelectorAll('.menu-item span:last-child')) as HTMLElement[];
    expect(menu.map(item => item.textContent?.trim())).toEqual(['Agendamentos', 'Fidelização', 'Serviços', 'Profissionais', 'Bloquear', 'Liberar', 'Notificações', 'Minha conta']);
    expect(fixture.nativeElement.textContent).not.toContain('FUNCIONAMENTO');
  });

  it('abre a fidelização com consulta própria e sem alterar agendamentos', () => {
    vi.spyOn(component, 'isMobile').mockReturnValue(false);
    fixture.detectChanges();
    for (const url of ['/agendamentos', '/barbeiros/todos', '/servicos/todos', '/admin', '/bloqueios/todos']) {
      http.expectOne(api + url).flush([]);
    }
    component.navegarPara('fidelizacao');
    fixture.detectChanges();
    const req = http.expectOne(api + '/agendamentos/fidelizacao');
    expect(req.request.method).toBe('GET');
    const hoje = hojeFortaleza();
    const dia = (offset:number) => {const d=new Date(hoje+'T00:00:00Z');d.setUTCDate(d.getUTCDate()+offset);return d.toISOString().slice(0,10);};
    req.flush([
      {id: 1, cliente: {nome: 'Cliente de QA', telefone: '(86) 99999-0000'}, barbeiro: {nome: 'Profissional A'}, ultimoAgendamento: dia(-15), frequenciaRetornoDias: 15, proximoLembrete: hoje},
      {id: 2, cliente: {nome: 'Cliente antigo de QA'}, barbeiro: {nome: 'Profissional A'}, ultimoAgendamento: dia(-31), ultimoAgendamentoDecorrido: dia(-31), frequenciaRetornoDias: null, proximoLembrete: null},
      {id: 3, cliente: {nome: 'Cliente marco de QA'}, barbeiro: {nome: 'Profissional A'}, ultimoAgendamento: dia(-25), ultimoAgendamentoDecorrido: dia(-25), frequenciaRetornoDias: null, proximoLembrete: null},
      {id: 4, cliente: {nome: 'Cliente recente de QA'}, barbeiro: {nome: 'Profissional A'}, ultimoAgendamento: dia(-1), frequenciaRetornoDias: null, proximoLembrete: null}
    ]);
    fixture.detectChanges();
    const painel = fixture.nativeElement.querySelector('app-fidelizacao');
    const nomes = () => Array.from(painel.querySelectorAll('.cliente h4')).map((e:any)=>e.textContent.trim());
    const botoes = Array.from(painel.querySelectorAll('.resumo button, .grade-marcos button, .categorias button')) as HTMLButtonElement[];
    const filtro = (nome:string) => botoes.find(b => b.textContent?.includes(nome))!;
    expect(filtro('Ação hoje').getAttribute('aria-pressed')).toBe('true');
    expect(nomes()).toEqual(['Cliente marco de QA','Cliente de QA']);
    const link = new URL(painel.querySelector('a').getAttribute('href'));
    expect(link.origin + link.pathname).toBe('https://wa.me/5586999990000');
    expect(link.searchParams.get('text')).toContain('Olá, Cliente!');
    const marcar = painel.querySelector('.contato-registro') as HTMLButtonElement;
    expect(marcar.getAttribute('aria-pressed')).toBe('false');
    marcar.click(); fixture.detectChanges();
    expect(marcar.getAttribute('aria-pressed')).toBe('true');
    expect(marcar.textContent).toContain('Contatado');
    expect(localStorage.getItem('alquimista.fidelizacao.contatos.v1.teste')).not.toContain('99999');
    marcar.click(); fixture.detectChanges();
    expect(marcar.getAttribute('aria-pressed')).toBe('false');
    if (component.cartaoAtivo) {
      const abrirCartao = painel.querySelector('.cartao-acao') as HTMLButtonElement;
      abrirCartao.click(); fixture.detectChanges();
      http.expectOne(api + '/fidelidade/atendimentos/3/cartao').flush({
        carimbos: 6, faltam: 4, recompensasDisponiveis: 0, totalRealizados: 6,
        ultimosServicos: [{nome: 'Corte QA', data: dia(-25), gratuito: false}]
      });
      fixture.detectChanges();
      expect(painel.querySelector('app-cartao-fidelidade').textContent).toContain('6 de 10');
      expect(painel.querySelector('app-cartao-fidelidade').textContent).toContain('Corte QA');
      abrirCartao.click(); fixture.detectChanges();
      expect(painel.querySelector('app-cartao-fidelidade')).toBeNull();
    } else {
      expect(painel.querySelector('.cartao-acao')).toBeNull();
      expect(painel.querySelector('app-cartao-fidelidade')).toBeNull();
      expect(painel.querySelector('app-fila-cartoes')).toBeNull();
      http.expectNone(req => req.url.includes('/api/fidelidade/'));
    }
    expect(filtro('Todos os clientes').querySelector('strong')?.textContent).toBe('4');
    filtro('25 dias').click(); fixture.detectChanges();
    expect(nomes()).toEqual(['Cliente marco de QA']);
    filtro('Sem frequência').click(); fixture.detectChanges();
    expect(nomes().length).toBe(3);
    expect(painel.textContent).toContain('Marcos encerrados');
    filtro('Todos os clientes').click(); fixture.detectChanges();
    expect(nomes().length).toBe(4);
    const busca=painel.querySelector('input[type=search]') as HTMLInputElement;
    busca.value='recente'; busca.dispatchEvent(new Event('input')); fixture.detectChanges();
    expect(nomes()).toEqual(['Cliente recente de QA']);
    http.expectNone(r => r.method !== 'GET');
  });

  it('gera links diretos para os telefones nacionais e internacionais', () => {
    expect(component.linkWhatsAppCliente('(86) 99999-0000')).toBe('https://wa.me/5586999990000');
    expect(component.linkWhatsAppCliente('+55 (86) 99999-0000')).toBe('https://wa.me/5586999990000');
    expect(component.linkWhatsAppCliente('5586999990000')).toBe('https://wa.me/5586999990000');
    expect(component.linkWhatsAppCliente('(86) 3222-0000')).toBe('https://wa.me/558632220000');
    expect(component.linkWhatsAppCliente(null)).toBeNull();
    expect(component.linkWhatsAppCliente('123')).toBeNull();
    expect(component.linkWhatsAppCliente('abc86999990000')).toBeNull();
    expect(component.linkWhatsAppCliente('+1 202 555 0100')).toBeNull();
  });

  it('exibe um link por cartão com telefone válido, sem mensagem automática', () => {
    fixture.detectChanges();
    for (const url of ['/agendamentos', '/barbeiros/todos', '/servicos/todos', '/admin', '/bloqueios/todos']) {
      http.expectOne(api + url).flush([]);
    }
    component.carregando = false;
    component.agendamentosFiltrados = [
      reserva,
      { ...reserva, id: 43, cliente: { nome: 'Outro cliente', telefone: '+55 (86) 98888-0000' }, status: 'CANCELADO' },
      { ...reserva, id: 44, cliente: { nome: 'Sem telefone', telefone: '' } }
    ];
    fixture.detectChanges();
    const cards = fixture.nativeElement.querySelectorAll('.agendamentos-list .agendamento-card');
    expect(cards.length).toBe(3);
    const links = fixture.nativeElement.querySelectorAll('.ag-whatsapp-cliente') as NodeListOf<HTMLAnchorElement>;
    expect(links.length).toBe(2);
    expect(links[0].getAttribute('href')).toBe('https://wa.me/5586999990000');
    expect(links[1].getAttribute('href')).toBe('https://wa.me/5586988880000');
    expect(links[0].target).toBe('_blank');
    expect(links[0].rel).toBe('noopener noreferrer');
    expect(links[0].getAttribute('aria-label')).toContain('Cliente fictício');
    expect(cards[2].querySelector('.ag-whatsapp-cliente')).toBeNull();
  });

  it('ordena a agenda sem modificar os registros originais', () => {
    const registros = [
      { ...reserva, id: 1, dataHora: '2026-12-07T14:00:00' },
      { ...reserva, id: 2, dataHora: '2026-12-07T09:05:00' },
      { ...reserva, id: 3, dataHora: '2026-12-07T08:00:00', status: 'CANCELADO' },
      { ...reserva, id: 4, dataHora: '2026-12-06T18:00:00' },
    ];
    component.agendamentos = registros;
    component.dataSelecionada = new Date(2026, 11, 7);
    component.filtrarPorData();
    expect(component.agendamentosFiltrados).toEqual([registros[2], registros[1], registros[0]]);
    expect(registros.map(r => r.id)).toEqual([1, 2, 3, 4]);
    expect(component.agendamentos).toBe(registros);
  });

  function abrirCatalogo() {
    component.reagendar(reserva);
    http.expectOne(api + '/barbeiros').flush([{ id: 27, nome: 'Profissional A' }, { id: 28, nome: 'Profissional B' }]);
    http.expectOne(api + '/servicos').flush([{ id: 7, nome: 'Corte', preco: 40, duracaoMinutos: 45 }]);
  }

  function selecionar() {
    abrirCatalogo();
    component.reagendamentoForm.barbeiroId = 27;
    component.reagendamentoForm.servicoId = 7;
    component.reagendamentoForm.data = dataFutura();
    component.consultarReagendamento();
    return http.expectOne(r => r.url === api + '/agendamentos/disponiveis');
  }

  it('prepara convite para combinar nova data sem alterar a reserva', () => {
    abrirCatalogo();
    const contato = component.propostaReagendamento!;
    const url = new URL(contato.url);
    expect(url.origin).toBe('https://wa.me');
    expect(url.pathname).toBe('/5586999990000');
    expect(url.searchParams.get('text')).toContain('02/12/2026 às 09:00');
    expect(contato.mensagem).toContain('Qual outra data e horário');
    http.expectNone(api + '/agendamentos/42/reagendar');
    component.reservaReagendada = { ...reserva, cliente: { nome: 'Teste', telefone: '123' } };
    expect(component.propostaReagendamento).toBeNull();
    component.reservaReagendada = { ...reserva, status: 'CANCELADO' };
    expect(component.propostaReagendamento).toBeNull();
  });

  it('administrador escolhe o destino e confirma uma única alteração', () => {
    const recarregar = vi.spyOn(component, 'carregarAgendamentos').mockImplementation(() => {});
    selecionar().flush(['14:00:00']);
    component.reagendamentoForm.horario = '14:00:00';
    component.confirmarReagendamento();
    component.confirmarReagendamento();
    const req = http.expectOne(api + '/agendamentos/42/reagendar');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ barbeiroId: 27, servicoId: 7, dataHora: expect.stringMatching(/T14:00:00$/) });
    expect(component.enviandoReagendamento).toBe(true);
    req.flush({ id: 43, status: 'AGENDADO' });
    expect(component.reservaReagendada).toBeNull();
    expect(component.mensagemAgenda).toContain('Reagendamento confirmado');
    expect(component.contatoReagendamento?.mensagem).toContain('Novo atendimento:');
    expect(component.contatoReagendamento?.mensagem).toContain('14:00');
    expect(component.contatoReagendamento?.mensagem).toContain('Profissional A');
    expect(component.contatoReagendamento?.mensagem).toContain('Se precisar de outra data');
    expect(new URL(component.contatoReagendamento!.url).pathname).toBe('/5586999990000');
    expect(recarregar).toHaveBeenCalledTimes(1);
  });

  it('funcionário só recebe o profissional vinculado e não envia destino alheio', () => {
    administrador = false;
    barbeiroVinculado = 27;
    abrirCatalogo();
    expect(component.profissionaisReagendamento.map(b => b.id)).toEqual([27]);
    expect(component.reagendamentoForm.barbeiroId).toBe(27);
    component.reagendamentoForm.barbeiroId = 28;
    component.reagendamentoForm.servicoId = 7;
    component.reagendamentoForm.data = dataFutura();
    component.reagendamentoForm.horario = '14:00';
    component.horariosReagendamento = ['14:00'];
    component.confirmarReagendamento();
    http.expectNone(api + '/agendamentos/42/reagendar');
  });

  it('conflito preserva formulário e recarrega horários', () => {
    selecionar().flush(['14:00:00']);
    component.reagendamentoForm.horario = '14:00:00';
    component.confirmarReagendamento();
    http.expectOne(api + '/agendamentos/42/reagendar').flush({ erro: 'Horário ocupado.' }, { status: 409, statusText: 'Conflict' });
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['14:30:00']);
    expect(component.reservaReagendada.id).toBe(42);
    expect(component.erroReagendamento).toBe('Horário ocupado.');
    expect(component.contatoReagendamento).toBeNull();
    expect(component.horariosReagendamento).toEqual(['14:30:00']);
    expect(component.reagendamentoForm.horario).toBe('');
  });

  it('troca de data e fechamento cancelam consultas obsoletas', () => {
    const primeira = selecionar();
    const d = dataFutura(); d.setDate(d.getDate()+1);
    component.reagendamentoForm.data = d;
    component.consultarReagendamento();
    expect(primeira.cancelled).toBe(true);
    const segunda = http.expectOne(r => r.url === api + '/agendamentos/disponiveis');
    component.fecharReagendamento();
    expect(segunda.cancelled).toBe(true);
    expect(component.reservaReagendada).toBeNull();
  });

  it('ADMIN vinculado consulta somente sua agenda e catálogo, preservando gestão de profissionais', () => {
    administrador = true;
    barbeiroVinculado = 27;
    fixture.detectChanges();
    http.expectOne(api + '/agendamentos/barbeiro/27').flush([reserva]);
    http.expectOne(api + '/barbeiros/todos').flush([{id:27,nome:'A',ativo:true},{id:28,nome:'B',ativo:true}]);
    http.expectOne(api + '/dias-disponiveis/gerenciar/barbeiro/27').flush([]);
    http.expectOne(api + '/bloqueios/todos').flush([]);
    http.expectOne(api + '/servicos/meus').flush([]);
    http.expectOne(api + '/admin').flush([]);
    expect(component.agendaGlobal()).toBe(false);
    expect(component.isAdmin()).toBe(true);
    expect(component.barbeiros.map(b => b.id)).toEqual([27]);
    expect(component.barbeirosAdmin.map(b => b.id)).toEqual([27,28]);
    http.expectNone(api + '/agendamentos');
    http.expectNone(api + '/servicos/todos');
  });

  it('mostra ao barbeiro vinculado Serviços, Bloquear e Liberar, sem gestão global', () => {
    administrador = false;
    barbeiroVinculado = 27;
    vi.spyOn(component, 'isMobile').mockReturnValue(false);
    fixture.detectChanges();
    http.expectOne(api + '/agendamentos/barbeiro/27').flush([]);
    http.expectOne(api + '/barbeiros/27').flush({ id: 27, nome: 'Profissional A', ativo: true });
    http.expectOne(api + '/dias-disponiveis/gerenciar/barbeiro/27').flush([]);
    http.expectOne(api + '/bloqueios/todos').flush([]);
    http.expectOne(api + '/servicos/meus').flush([]);
    fixture.detectChanges();
    const menu = Array.from(fixture.nativeElement.querySelectorAll('.menu-item span:last-child')) as HTMLElement[];
    expect(menu.map(item => item.textContent?.trim())).toEqual(['Agendamentos', 'Fidelização', 'Serviços', 'Bloquear', 'Liberar', 'Notificações', 'Minha conta']);
    expect(component.bloqueioForm.barbeiroId).toBe(27);
    expect(component.diaDisponivelForm.barbeiroId).toBe(27);
    http.expectNone(api + '/barbeiros/todos');
    http.expectNone(api + '/servicos/todos');
    http.expectNone(api + '/admin');
  });

  it('envia liberação e bloqueio com o vínculo autenticado, ignorando id editado no formulário', () => {
    administrador = false;
    barbeiroVinculado = 27;
    component.diaDisponivelForm.barbeiroId = 28;
    component.diaDisponivelForm.data = dataFutura();
    component.criarDiaDisponivel();
    const liberacao = http.expectOne(api + '/dias-disponiveis');
    expect(liberacao.request.body.barbeiroId).toBe(27);
    liberacao.flush({});
    http.expectOne(api + '/dias-disponiveis/gerenciar/barbeiro/27').flush([]);
    component.bloqueioForm.barbeiroId = 28;
    component.bloqueioForm.data = dataFutura();
    component.visualizarAfetados();
    const previa = http.expectOne(api + '/bloqueios/previa');
    expect(previa.request.body.barbeiroId).toBe(27);
    previa.flush([]);
    expect(component.previaConfirmada).toBe(true);
  });

  it('barbeiro cadastra serviço somente pelo endpoint próprio', () => {
    administrador = false;
    barbeiroVinculado = 27;
    vi.spyOn(component, 'mostrarNotificacao').mockImplementation(() => {});
    component.servicoForm = { barbeiroId: 28, nome: 'Corte QA', preco: 45, duracaoMinutos: 30 };
    component.salvarServico();
    const req = http.expectOne(api + '/servicos/meus');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.barbeiroId).toBe(27);
    req.flush({ id: 7, ...req.request.body });
    http.expectOne(api + '/servicos/meus').flush([]);
    http.expectNone(api + '/servicos');
  });

  it('funcionário sem vínculo não consulta toda a agenda nem altera liberações', () => {
    administrador = false;
    barbeiroVinculado = null;
    component.carregarAgendamentos();
    expect(component.erroAgenda).toContain('não possui profissional vinculado');
    component.criarDiaDisponivel();
    component.deletarDiaDisponivel(10);
    http.expectNone(api + '/agendamentos');
    http.expectNone(api + '/dias-disponiveis');
    http.expectNone(api + '/dias-disponiveis/10');
  });
  it('não confirma bloqueio com parâmetros diferentes da prévia', () => {
    component.bloqueioForm.barbeiroId = 27;
    component.bloqueioForm.data = dataFutura();
    component.visualizarAfetados();
    const previa = http.expectOne(api + '/bloqueios/previa');
    expect(previa.request.body.barbeiroId).toBe(27);
    previa.flush([]);
    expect(component.previaConfirmada).toBe(true);
    component.bloqueioForm.fim = '19:00';
    component.criarBloqueio();
    expect(component.previaConfirmada).toBe(false);
    http.expectNone(api + '/bloqueios');
  });

  it('bloqueio confirmado envia uma única criação e preserva afetados', () => {
    const dialogo = vi.spyOn(window, 'confirm').mockReturnValue(true);
    vi.spyOn(component, 'carregarBloqueios').mockImplementation(() => {});
    vi.spyOn(component, 'carregarHistoricoBloqueios').mockImplementation(() => {});
    try {
      component.bloqueioForm.barbeiroId = 27;
      component.bloqueioForm.data = dataFutura();
      component.bloqueioForm.inicio = '18:30';
      component.bloqueioForm.fim = '19:00';
      component.visualizarAfetados();
      http.expectOne(api + '/bloqueios/previa').flush([]);
      component.criarBloqueio();
      component.criarBloqueio();
      const req = http.expectOne(api + '/bloqueios');
      expect(req.request.body.fim).toBe('19:00:00');
      req.flush({ id: 19, agendamentosAfetados: [{ agendamentoId: 42, nomeCliente: 'Cliente fictício', statusContato: 'PENDENTE_CONTATO' }] });
      expect(component.bloqueioCriadoId).toBe(19);
      expect(component.contatosBloqueio.length).toBe(1);
      expect(component.ocupacaoBloqueio).toBe(false);
    } finally { dialogo.mockRestore(); }
  });

  it('recupera acompanhamento de um bloqueio anterior', () => {
    component.consultarContatosBloqueio(19);
    http.expectOne(api + '/bloqueios/19/afetados').flush([{ agendamentoId: 42, statusContato: 'PENDENTE_CONTATO' }]);
    expect(component.bloqueioCriadoId).toBe(19);
    expect(component.contatosBloqueio.length).toBe(1);
  });
});
