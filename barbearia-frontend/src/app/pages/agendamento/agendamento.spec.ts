import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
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

  function selecionar() {
    catalogo();
    component.form.get('barbeiroId')!.setValue(27);
    http.expectOne(api + '/dias-disponiveis/barbeiro/27').flush([]);
    http.expectOne(api + '/agendamentos/dias-bloqueados?barbeiroId=27').flush([]);
    component.form.get('servicoId')!.setValue(7);
    component.form.get('data')!.setValue(segunda());
    return http.expectOne(r => r.url === api + '/agendamentos/disponiveis' && r.params.get('barbeiroId') === '27');
  }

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
    req.flush({ status: 'AGENDADO' });
    expect(component.enviando).toBe(false);
    expect(component.form.get('horario')!.value).toBeNull();
    expect(component.horariosDisponiveis).toEqual([]);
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
