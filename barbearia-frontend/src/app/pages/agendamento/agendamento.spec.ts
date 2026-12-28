import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Agendamento } from './agendamento';

describe('Agendamento público', () => {
  let fixture: ComponentFixture<Agendamento>;
  let component: Agendamento;
  let http: HttpTestingController;
  const api = '/api';
  const segunda = () => {
    const data = new Date();
    data.setDate(data.getDate() + ((8 - data.getDay()) % 7 || 7));
    data.setHours(0, 0, 0, 0);
    return data;
  };

  beforeEach(async () => {
    localStorage.removeItem('alquimista.reservas.v1');
    await TestBed.configureTestingModule({
      imports: [Agendamento],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatSnackBar, useValue: { open: vi.fn() } }]
    }).compileComponents();
    fixture = TestBed.createComponent(Agendamento);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => { http.verify(); fixture.destroy(); localStorage.removeItem('alquimista.reservas.v1'); vi.restoreAllMocks(); });

  function catalogo() {
    http.expectOne(api + '/barbeiros').flush([{ id: 27, nome: 'Profissional fictício' }]);
    http.expectOne(api + '/servicos').flush([{ id: 7, nome: 'Corte', preco: 40, duracaoMinutos: 45 }]);
  }

  it('desabilita dias lotados e não permite escolher enquanto o mês não foi confirmado', () => {
    catalogo();
    component.selecionarServico(7);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    const dia = segunda();
    dia.setDate(1);
    dia.setMonth(dia.getMonth()+1);
    while (dia.getDay() !== 1) dia.setDate(dia.getDate()+1);
    const livre = new Date(dia); livre.setDate(livre.getDate()+1);
    component.abrirCalendario();
    component.consultarLotacao(dia);
    expect(component.filtroDataFn(livre)).toBe(false);
    const req = http.expectOne(r => r.url === api + '/agendamentos/dias-sem-horarios');
    expect(req.request.params.get('barbeiroId')).toBe('27');
    expect(req.request.params.get('servicoId')).toBe('7');
    const iso = [dia.getFullYear(), String(dia.getMonth()+1).padStart(2,'0'), String(dia.getDate()).padStart(2,'0')].join('-');
    req.flush([iso]);
    expect(component.classeLotacao(dia, 'month')).toBe('dia-sem-horarios');
    expect(component.filtroDataFn(dia)).toBe(false);
    expect(component.filtroDataFn(livre)).toBe(true);
    component.form.get('data')!.setValue(dia);
    http.expectNone(r => r.url === api + '/agendamentos/disponiveis');
    expect(component.mensagemHorarios).toContain('Agenda sem horários');
    component.consultarLotacao(dia);
    http.expectOne(r => r.url === api + '/agendamentos/dias-sem-horarios').flush({}, {status: 500, statusText: 'Erro'});
    expect(component.classeLotacao(dia, 'month')).toBe('');
    expect(component.erroLotacao).toBe(true);
    expect(component.filtroDataFn(livre)).toBe(false);
    component.consultarLotacao(dia);
    http.expectOne(r => r.url === api + '/agendamentos/dias-sem-horarios').flush([]);
    expect(component.filtroDataFn(dia)).toBe(true);
    expect(component.erroLotacao).toBe(false);
    component.fecharCalendario();
  });

  it('aceita somente a incorporação oficial do Google Maps e mantém o link de rotas', () => {
    catalogo();
    const doc = document.implementation.createHTMLDocument();
    const mapa = doc.createElement('meta');
    mapa.name = 'alquimista-maps-embed-url';
    doc.head.appendChild(mapa);
    const sanitizer = TestBed.inject(DomSanitizer);
    const leitor = component as unknown as {
      mapsUrl: string | null;
      lerMapaIncorporado(doc: Document, sanitizer: DomSanitizer): SafeResourceUrl | null;
    };
    mapa.content = 'https://www.google.com/maps/embed?pb=!1m18!2sDEMO';
    expect(leitor.lerMapaIncorporado(doc, sanitizer)).toBeNull();
    Object.defineProperty(component, 'mapsUrl', { value: 'https://maps.app.goo.gl/DEMO' });
    expect(leitor.lerMapaIncorporado(doc, sanitizer)).not.toBeNull();
    for (const invalido of ['https://example.com/maps/embed?pb=!1m18', 'https://www.google.com/maps?q=DEMO', 'https://www.google.com/maps/embed?pb=!1m18&pb=!2m3', 'javascript:alert(1)']) {
      mapa.content = invalido;
      expect(leitor.lerMapaIncorporado(doc, sanitizer)).toBeNull();
    }
  });

  it('valida o resumo datado e não aceita avaliações inventadas ou configuração inválida', () => {
    catalogo();
    const doc = document.implementation.createHTMLDocument();
    const meta = doc.createElement('meta');
    meta.name = 'alquimista-maps-reviews-summary';
    doc.head.appendChild(meta);
    const leitor = component as unknown as {
      lerResumoAvaliacoes(doc: Document): { nota: number; quantidade: number; data: string } | null;
    };
    meta.content = '4.8|25|2026-01-01';
    expect(leitor.lerResumoAvaliacoes(doc)).toBeNull();
    Object.defineProperty(component, 'mapsUrl', { value: 'https://maps.app.goo.gl/DEMO' });
    expect(leitor.lerResumoAvaliacoes(doc)).toEqual({ nota: 4.8, quantidade: 25, data: '01/01/2026' });
    for (const invalido of ['6|25|2026-01-01', '5|0|2026-01-01', '4.8|25|2026-02-30', '5|25|x']) {
      meta.content = invalido;
      expect(leitor.lerResumoAvaliacoes(doc)).toBeNull();
    }
  });

  it('seleciona automaticamente o único profissional ao escolher serviço e aceita apenas horário retornado', () => {
    catalogo();
    component.selecionarServico(7);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    expect(component.form.get('barbeiroId')?.value).toBe(27);
    expect(component.form.get('servicoId')?.value).toBe(7);
    component.form.get('data')!.setValue(segunda());
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['11:15:00','18:15:00']);
    component.selecionarHorario('11:30:00');
    expect(component.form.get('horario')?.value).toBe('');
    component.selecionarHorario('11:15:00');
    expect(component.form.get('horario')?.value).toBe('11:15:00');
    expect(component.horariosTurno(18,24)).toEqual(['18:15:00']);
  });

  it('separa serviços por profissional e limpa horário e serviço quando troca o barbeiro', () => {
    http.expectOne(api + '/barbeiros').flush([{ id: 27, nome: 'A' }, { id: 28, nome: 'B' }]);
    http.expectOne(api + '/servicos').flush([
      { id: 7, barbeiroId: 27, nome: 'Corte A', preco: 40, duracaoMinutos: 45 },
      { id: 8, barbeiroId: 28, nome: 'Corte B', preco: 50, duracaoMinutos: 30 }
    ]);
    expect(component.servicosVisiveis).toEqual([]);
    component.form.get('barbeiroId')!.setValue(27);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    expect(component.servicosVisiveis.map(s => s.id)).toEqual([7]);
    component.selecionarServico(8);
    expect(component.form.get('servicoId')!.value).toBe('');
    component.selecionarServico(7);
    component.form.get('data')!.setValue(segunda());
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['09:00:00']);
    component.form.get('horario')!.setValue('09:00:00');
    component.form.get('barbeiroId')!.setValue(28);
    http.expectOne(api + '/dias-disponiveis/barbeiro/28').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=28').flush([]);
    expect(component.servicosVisiveis.map(s => s.id)).toEqual([8]);
    expect(component.form.get('servicoId')!.value).toBe('');
    expect(component.form.get('data')!.value).toBeNull();
    expect(component.form.get('horario')!.value).toBe('');
    expect(component.horariosDisponiveis).toEqual([]);
  });

  it('rola para os horários somente após escolha explícita de data e fechamento do calendário', () => {
    selecionar().flush(['09:00:00']);
    fixture.detectChanges();
    const alvo = fixture.nativeElement.querySelector('.horarios-opcoes') as HTMLElement;
    const scroll = vi.fn();
    Object.defineProperty(alvo, 'scrollIntoView', { value: scroll });
    const focus = vi.spyOn(alvo, 'focus');
    let cb: FrameRequestCallback | undefined;
    vi.stubGlobal('requestAnimationFrame', (next: FrameRequestCallback) => { cb = next; return 1; });
    vi.stubGlobal('matchMedia', () => ({ matches: false }));
    try {
      component.rolarParaHorariosAposCalendario();
      expect(cb).toBeUndefined();
      component.registrarEscolhaData(segunda());
      expect(scroll).not.toHaveBeenCalled();
      component.rolarParaHorariosAposCalendario();
      cb?.(0);
      expect(scroll).toHaveBeenCalledWith({ block: 'start', behavior: 'smooth' });
      expect(focus).toHaveBeenCalledWith({ preventScroll: true });
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it('mantém a escolha visível no catálogo compacto e exibe todos os serviços ao expandir', () => {
    catalogo();
    component.servicos = Array.from({ length: 14 }, (_, i) => ({ id: i + 1, nome: 'Serviço ' + (i + 1), preco: 35, duracaoMinutos: 30, ativo: true }));
    expect(component.servicosVisiveis.length).toBe(4);
    component.form.get('servicoId')!.setValue(14);
    expect(component.servicosVisiveis.map(s => s.id)).toContain(14);
    component.catalogoExpandido = true;
    expect(component.servicosVisiveis.length).toBe(14);
  });

  it('restaura a grade de horários por turno, sem numeração ou FAQ, e seleciona por botão', () => {
    catalogo();
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(Array.from(el.querySelectorAll('.booking-step')).map(h => h.textContent?.trim())).toEqual(['Escolha seu serviço', 'Barbeiro', 'Data e horário', 'Seus dados']);
    expect(el.querySelector('.faq-comercial')).toBeNull();
    expect(el.querySelector('.horarios-opcoes')).not.toBeNull();
    expect(el.querySelectorAll('.horarios-grid button').length).toBe(0);
    expect(el.querySelector('.horario-campo')).toBeNull();
    component.selecionarServico(7);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    component.form.get('data')!.setValue(segunda());
    expect(component.mensagemHorarios).toContain('Consultando');
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['11:15:00','18:15:00']);
    fixture.detectChanges();
    const botoes = Array.from(el.querySelectorAll<HTMLButtonElement>('.horarios-grid button'));
    expect(botoes.map(b => b.textContent?.trim())).toEqual(['11:15', '18:15']);
    expect(Array.from(el.querySelectorAll('.horario-turno h5')).map(h => h.textContent?.trim())).toEqual(['Manhã', 'Noite']);
    botoes[0].click();
    fixture.detectChanges();
    expect(botoes[0].getAttribute('aria-pressed')).toBe('true');
    expect(component.form.get('horario')!.value).toBe('11:15:00');
    expect(component.mensagemHorarios).toBe('Horário selecionado.');
  });

  it('rola suavemente ao formulário pelo CTA, sem salto de foco, e respeita movimento reduzido', () => {
    catalogo();
    fixture.detectChanges();
    const titulo = fixture.nativeElement.querySelector('.booking-intro h3') as HTMLElement;
    const scroll = vi.fn();
    Object.defineProperty(titulo, 'scrollIntoView', { value: scroll });
    const foco = vi.spyOn(titulo, 'focus');
    const media = vi.fn(() => ({ matches: false }));
    vi.stubGlobal('matchMedia', media);
    try {
      component.iniciarAgendamento();
      expect(foco).toHaveBeenCalledWith({ preventScroll: true });
      expect(scroll).toHaveBeenCalledWith({ block: 'start', behavior: 'smooth' });
      media.mockReturnValue({ matches: true });
      component.iniciarAgendamento();
      expect(scroll).toHaveBeenLastCalledWith({ block: 'start', behavior: 'instant' });
      scroll.mockClear();
      component.activeTab = 2;
      component.iniciarAgendamento();
      expect(component.activeTab).toBe(0);
      expect(scroll).not.toHaveBeenCalled();
      component.concluirAnimacaoAbas();
      expect(scroll).toHaveBeenCalledTimes(1);
      component.concluirAnimacaoAbas();
      expect(scroll).toHaveBeenCalledTimes(1);
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it('rola para os dados no desktop e celular somente após seleção válida e respeita movimento reduzido', () => {
    selecionar().flush(['09:00:00', '09:05:00']);
    fixture.detectChanges();
    const titulo = fixture.nativeElement.querySelector('.booking-dados-title') as HTMLElement;
    const scroll = vi.fn();
    Object.defineProperty(titulo, 'scrollIntoView', { value: scroll });
    const media = vi.fn((query: string) => ({ matches: query.includes('850px') }));
    vi.stubGlobal('matchMedia', media);
    try {
      component.selecionarHorario('08:00:00');
      fixture.detectChanges();
      expect(scroll).not.toHaveBeenCalled();
      component.selecionarHorario('09:00:00');
      fixture.detectChanges();
      expect(scroll).toHaveBeenCalledWith({ block: 'start', behavior: 'smooth' });
      component.form.patchValue({ nomeCliente: 'Cliente fictício' });
      media.mockReturnValue({ matches: true });
      component.selecionarHorario('09:05:00');
      fixture.detectChanges();
      expect(scroll).toHaveBeenLastCalledWith({ block: 'start', behavior: 'instant' });
      expect(component.form.get('nomeCliente')?.value).toBe('Cliente fictício');
      scroll.mockClear();
      media.mockReturnValue({ matches: false });
      component.selecionarHorario('09:00:00');
      fixture.detectChanges();
      expect(scroll).toHaveBeenCalledWith({ block: 'start', behavior: 'smooth' });
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it('consulta a disponibilidade quando calendário termina de carregar com data já selecionada', () => {
    catalogo();
    component.selecionarServico(7);
    const liberacoes = http.expectOne(api + '/dias-disponiveis/barbeiro/27');
    const bloqueios = http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27');
    component.form.get('data')!.setValue(segunda());
    http.expectNone(r => r.url === api + '/agendamentos/disponiveis');
    liberacoes.flush([]);
    bloqueios.flush([]);
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush([]);
    expect(component.mensagemHorarios).toContain('Agenda sem horários');
    expect(component.form.get('horario')!.value).toBe('');
  });

  it('exibe a nota e quantidade no banner sem data da consulta ou legenda da foto', () => {
    catalogo();
    Object.defineProperty(component, 'resumoAvaliacoes', { value: { nota: 4.8, quantidade: 25, data: '01/01/2026' } });
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.hero-rating')?.textContent).toContain('4,8 · 25 avaliações no Google');
    expect(el.querySelector('.hero-rating')?.textContent).not.toContain('Consulta em');
    expect(el.querySelector('.foto-ilustrativa')).toBeNull();
  });

  function selecionar() {
    catalogo();
    component.form.get('barbeiroId')!.setValue(27);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    component.form.get('servicoId')!.setValue(7);
    component.form.get('data')!.setValue(segunda());
    return http.expectOne(r => r.url === api + '/agendamentos/disponiveis' && r.params.get('barbeiroId') === '27');
  }

  it('exibe contato flutuante único com link comercial configurado', () => {
    catalogo();
    Object.defineProperty(component, 'whatsappUrl', { value: 'https://wa.me/message/DEMO' });
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.whatsapp-flutuante').length).toBe(1);
    expect(el.querySelector('.whatsapp-flutuante')?.getAttribute('href')).toBe('https://wa.me/message/DEMO');
    expect(el.querySelector('.hero-contato')).toBeNull();
  });

  it('não exibe contato quando não há configuração', () => {
    catalogo();
    fixture.detectChanges();
    expect(component.whatsappUrl).toBeNull();
    expect(fixture.nativeElement.querySelector('.whatsapp-flutuante')).toBeNull();
  });

  it('carrega catálogo real, aceita sábado e impede datas passadas e domingo sem exceção', () => {
    catalogo();
    expect(component.barbeiros[0].id).toBe(27);
    expect(component.servicos[0].id).toBe(7);
    component.form.get('barbeiroId')!.setValue(27);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    const data = segunda();
    const sabado = new Date(data); sabado.setDate(data.getDate() + 5);
    const domingo = new Date(data); domingo.setDate(data.getDate() + 6);
    expect(component.filtroDataFn(sabado)).toBe(true);
    expect(component.filtroDataFn(domingo)).toBe(false);
    expect(component.filtroDataFn(new Date(2000, 0, 1))).toBe(false);
  });

  it('cancela consulta anterior e limpa horário selecionado ao mudar a data', () => {
    const primeira = selecionar();
    const outra = segunda(); outra.setDate(outra.getDate() + 1);
    component.form.get('data')!.setValue(outra);
    expect(primeira.cancelled).toBe(true);
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['14:00:00']);
    expect(component.horariosDisponiveis).toEqual(['14:00:00']);
    expect(component.form.get('horario')!.value).toBe('');
  });

  it('envia uma única reserva e limpa os campos após sucesso', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '09:00:00' });
    component.confirmar();
    component.confirmar();
    const req = http.expectOne(r => r.url === api + '/agendamentos' && r.method === 'POST');
    expect(req.request.body.barbeiroId).toBe(27);
    expect(req.request.body).not.toHaveProperty('frequenciaRetornoDias');
    expect(component.enviando).toBe(true);
    expect(component.ultimaReserva).toBeNull();
    expect(component.prontoParaReservar).toBe(false);
    req.flush({ status: 'AGENDADO', duracaoMinutos: 45 });
    expect(component.enviando).toBe(false);
    expect(component.ultimaReserva).toEqual({ profissional: 'Profissional fictício', servico: 'Corte', data: segunda(), horario: '09:00', duracaoMinutos: 45 });
    expect(component.nomeClienteCartao).toBe(component.cartaoAtivo ? 'Cliente fictício' : '');
    fixture.detectChanges();
    const resultado = fixture.nativeElement.querySelector('.resultado-reserva');
    if (component.cartaoAtivo) expect(resultado.querySelector('.nome-cliente').textContent).toContain('Cliente fictício');
    else {
      expect(resultado.querySelector('app-cartao-fidelidade')).toBeNull();
      expect(component.cartaoVisivel).toBe(false);
      http.expectNone(req => req.url.includes('/api/fidelidade/'));
    }
    expect(resultado.querySelector('.reserva-feedback').textContent).toContain('Agendamento confirmado');
    expect(resultado.querySelectorAll('.carimbo.concluido').length).toBe(0);
    if (component.cartaoAtivo) expect(resultado.querySelector('.cartao-detalhes').textContent).toContain('Seu progresso é privado');
    expect(localStorage.getItem(component.chaveReservas)).not.toContain('Cliente fictício');
    expect(component.form.get('horario')!.value).toBeNull();
    expect(component.horariosDisponiveis).toEqual([]);
  });

  it('envia a frequência de corte opcional escolhida e limpa a opção após sucesso', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '09:00:00', frequenciaRetornoDias: 20 });
    component.confirmar();
    const req = http.expectOne(r => r.url === api + '/agendamentos' && r.method === 'POST');
    expect(req.request.body.frequenciaRetornoDias).toBe(20);
    req.flush({ status: 'AGENDADO', duracaoMinutos: 45 });
    expect(component.form.get('frequenciaRetornoDias')!.value).toBeNull();
  });

  it('recupera comprovante após recriar a página e não armazena nome nem telefone do cliente', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '09:00:00' });
    component.confirmar();
    expect(localStorage.getItem(component.chaveReservas)).toBeNull();
    http.expectOne(r => r.url === api + '/agendamentos' && r.method === 'POST').flush({ status: 'AGENDADO' });
    const salvo = localStorage.getItem(component.chaveReservas)!;
    expect(salvo).not.toContain('Cliente fictício');
    expect(salvo).not.toContain('99999');
    fixture.destroy();
    fixture = TestBed.createComponent(Agendamento);
    component = fixture.componentInstance;
    catalogo();
    fixture.detectChanges();
    expect(component.reservasSalvas.length).toBe(1);
    expect(component.ultimaReserva?.horario).toBe('09:00');
    expect(component.ultimaReserva?.duracaoMinutos).toBe(30); // comprovante legado
    expect(fixture.nativeElement.querySelector('.comprovantes-reservas')?.textContent).toContain('Agendamento confirmado');
    component.removerComprovante(component.ultimaReserva!);
    expect(localStorage.getItem(component.chaveReservas)).toBeNull();
  });

  it('preserva comprovantes até o final do dia seguinte em Teresina e elimina os vencidos', () => {
    catalogo();
    const dados = { profissional: 'Barbeiro fictício', servico: 'Corte', horario: '11:15' };
    localStorage.setItem(component.chaveReservas, JSON.stringify([
      { ...dados, data: '2026-12-06' }, { ...dados, data: '2026-12-07' }, { ...dados, data: '2026-12-09' },
      { ...dados, data: '2026-02-30' }, { ...dados, data: '2026-12-09', horario: '99:99' }
    ]));
    vi.spyOn(Date, 'now').mockReturnValue(Date.parse('2026-12-09T02:59:59Z'));
    fixture.destroy();
    fixture = TestBed.createComponent(Agendamento);
    component = fixture.componentInstance;
    catalogo();
    expect(component.reservasSalvas.length).toBe(2);
    expect(JSON.parse(localStorage.getItem(component.chaveReservas)!).map((r: {data: string}) => r.data)).toEqual(['2026-12-07','2026-12-09']);
    vi.mocked(Date.now).mockReturnValue(Date.parse('2026-12-09T03:00:00Z'));
    window.dispatchEvent(new Event('focus'));
    expect(component.reservasSalvas.length).toBe(1);
    expect(JSON.parse(localStorage.getItem(component.chaveReservas)!).map((r: {data: string}) => r.data)).toEqual(['2026-12-09']);
  });

  it('ignora armazenamento corrompido sem impedir novo agendamento', () => {
    catalogo();
    localStorage.setItem(component.chaveReservas, '{inválido');
    fixture.destroy();
    fixture = TestBed.createComponent(Agendamento);
    component = fixture.componentInstance;
    catalogo();
    expect(component.reservasSalvas).toEqual([]);
    expect(localStorage.getItem(component.chaveReservas)).toBeNull();
  });

  it('não cria comprovante quando a reserva falha', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '09:00:00' });
    component.confirmar();
    http.expectOne(r => r.url === api + '/agendamentos' && r.method === 'POST').flush({ erro: 'Ocupado' }, { status: 409, statusText: 'Conflict' });
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush([]);
    expect(component.reservasSalvas).toEqual([]);
    expect(localStorage.getItem(component.chaveReservas)).toBeNull();
  });

  it('mantém confirmação em memória mesmo se o armazenamento falhar', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '09:00:00' });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('Armazenamento bloqueado'); });
    component.confirmar();
    http.expectOne(r => r.url === api + '/agendamentos' && r.method === 'POST').flush({ status: 'AGENDADO' });
    expect(component.ultimaReserva?.horario).toBe('09:00');
    expect(component.armazenamentoDisponivel).toBe(false);
  });

  it('não habilita reserva com horário fora dos retornados pela API', () => {
    selecionar().flush(['09:00:00']);
    component.form.patchValue({ nomeCliente: 'Cliente fictício', telefoneCliente: '(86) 99999-0000', horario: '11:00:00' });
    expect(component.prontoParaReservar).toBe(false);
    component.confirmar();
    http.expectNone(r => r.url === api + '/agendamentos' && r.method === 'POST');
    expect(component.ultimaReserva).toBeNull();
    component.form.get('horario')!.setValue('09:00:00');
    expect(component.prontoParaReservar).toBe(true);
  });

  it('limpa horários quando consulta falha e permite tentar novamente', () => {
    selecionar().flush({ erro: 'Falha' }, { status: 500, statusText: 'Erro' });
    expect(component.erroHorarios).toBe(true);
    expect(component.horariosDisponiveis).toEqual([]);
    component.onDataOuBarbeiroChange();
    http.expectOne(r => r.url === api + '/agendamentos/disponiveis').flush(['09:30:00']);
    expect(component.erroHorarios).toBe(false);
    expect(component.horariosDisponiveis).toEqual(['09:30:00']);
  });
});
