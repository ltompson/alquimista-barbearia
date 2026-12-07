import { provideHttpClient, withInterceptors, HttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { disponibilidadeInterceptor } from './disponibilidade.interceptor';

describe('Disponibilidade da API', () => {
  let http: HttpClient;
  let controle: HttpTestingController;
  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptors([disponibilidadeInterceptor])),
      provideHttpClientTesting()
    ] });
    http = TestBed.inject(HttpClient);
    controle = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { controle.verify(); vi.useRealTimers(); });

  it('repete GET uma vez após 503 e devolve a resposta recuperada', async () => {
    const recebido = vi.fn();
    http.get('/api/servicos').subscribe(recebido);
    const inicial = controle.expectOne('/api/servicos');
    expect(inicial.request.timeout).toBe(90000);
    inicial.flush({}, { status: 503, statusText: 'Unavailable' });
    await vi.advanceTimersByTimeAsync(1000);
    controle.expectOne('/api/servicos').flush([{ id: 1 }]);
    expect(recebido).toHaveBeenCalledWith([{ id: 1 }]);
  });
  it('não repete uma reserva POST mesmo após falha de rede', async () => {
    const erro = vi.fn();
    http.post('/api/agendamentos', {}).subscribe({ error: erro });
    controle.expectOne('/api/agendamentos').flush({}, { status: 503, statusText: 'Unavailable' });
    await vi.advanceTimersByTimeAsync(2000);
    controle.expectNone('/api/agendamentos');
    expect(erro).toHaveBeenCalledTimes(1);
  });
  it('não repete um GET com erro de autorização', async () => {
    const erro = vi.fn();
    http.get('/api/agendamentos').subscribe({ error: erro });
    controle.expectOne('/api/agendamentos').flush({}, { status: 403, statusText: 'Forbidden' });
    await vi.advanceTimersByTimeAsync(2000);
    controle.expectNone('/api/agendamentos');
    expect(erro).toHaveBeenCalledTimes(1);
  });
  it('recupera catálogo após sucessivos erros de inicialização', async () => {
    const recebido = vi.fn();
    http.get('/api/barbeiros').subscribe(recebido);
    for (const atraso of [1000, 2000, 2000, 3000, 5000, 20000]) {
      controle.expectOne('/api/barbeiros').flush({}, { status: 503, statusText: 'Unavailable' });
      await vi.advanceTimersByTimeAsync(atraso - 1);
      controle.expectNone('/api/barbeiros');
      await vi.advanceTimersByTimeAsync(1);
    }
    controle.expectOne('/api/barbeiros').flush([{ id: 1 }]);
    expect(recebido).toHaveBeenCalledWith([{ id: 1 }]);
  });
  it('cancela consulta de catálogo ao atingir o prazo global', async () => {
    const erro = vi.fn();
    http.get('/api/servicos').subscribe({error: erro});
    const inicial = controle.expectOne('/api/servicos');
    await vi.advanceTimersByTimeAsync(180000);
    expect(inicial.cancelled).toBe(true);
    expect(erro).toHaveBeenCalledTimes(1);
  });
});
