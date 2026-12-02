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
    await TestBed.configureTestingModule({
      imports: [Agendamento],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatSnackBar, useValue: { open: vi.fn() } }]
    }).compileComponents();
    fixture = TestBed.createComponent(Agendamento);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => { http.verify(); fixture.destroy(); });

  function catalogo() {
    http.expectOne(api + '/barbeiros').flush([{ id: 27, nome: 'Profissional fictício' }]);
    http.expectOne(api + '/servicos').flush([{ id: 7, nome: 'Corte', preco: 40, duracaoMinutos: 45 }]);
  }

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

  function selecionar() {
    catalogo();
    component.form.get('barbeiroId')!.setValue(27);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    component.form.get('servicoId')!.setValue(7);
    component.form.get('data')!.setValue(segunda());
    return http.expectOne(r => r.url === api + '/agendamentos/disponiveis' && r.params.get('barbeiroId') === '27');
  }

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
    expect(component.enviando).toBe(true);
    expect(component.ultimaReserva).toBeNull();
    expect(component.prontoParaReservar).toBe(false);
    req.flush({ status: 'AGENDADO' });
    expect(component.enviando).toBe(false);
    expect(component.ultimaReserva).toEqual({ profissional: 'Profissional fictício', servico: 'Corte', data: segunda(), horario: '09:00' });
    expect(component.form.get('horario')!.value).toBeNull();
    expect(component.horariosDisponiveis).toEqual([]);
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
