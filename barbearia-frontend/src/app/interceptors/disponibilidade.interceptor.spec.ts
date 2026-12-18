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
  const falha = { status: 502, statusText: 'Bad Gateway' };
  it('recupera GET após healthz confirmar disponibilidade', () => {
    const recebido = vi.fn();
    http.get('/api/servicos').subscribe(recebido);
    const inicial = controle.expectOne('/api/servicos');
    expect(inicial.request.timeout).toBe(15000);
    inicial.flush({}, falha);
    controle.expectOne('/healthz').flush('ok');
    controle.expectOne('/api/servicos').flush([{ id: 1 }]);
    expect(recebido).toHaveBeenCalledWith([{ id: 1 }]);
  });
  it('compartilha uma reativação entre consultas simultâneas', () => {
    const a = vi.fn(), b = vi.fn();
    http.get('/api/servicos').subscribe(a);
    http.get('/api/barbeiros').subscribe(b);
    controle.expectOne('/api/servicos').flush({}, falha);
    controle.expectOne('/api/barbeiros').flush({}, falha);
    controle.expectOne('/healthz').flush('ok');
    controle.expectOne('/api/servicos').flush([]);
    controle.expectOne('/api/barbeiros').flush([]);
    expect(a).toHaveBeenCalledWith([]);
    expect(b).toHaveBeenCalledWith([]);
  });
  it('rejeita HTML e tenta novamente após dois segundos', async () => {
    const recebido = vi.fn();
    http.get('/api/agendamentos').subscribe(recebido);
    controle.expectOne('/api/agendamentos').flush({}, falha);
    controle.expectOne('/healthz').flush('<html>loading</html>');
    await vi.advanceTimersByTimeAsync(2000);
    controle.expectOne('/healthz').flush('ok');
    controle.expectOne('/api/agendamentos').flush([]);
    expect(recebido).toHaveBeenCalledWith([]);
  });
  it('não repete POST nem PATCH', () => {
    for (const metodo of ['POST', 'PATCH']) {
      const erro = vi.fn();
      http.request(metodo, '/api/agendamentos').subscribe({error: erro});
      controle.expectOne('/api/agendamentos').flush({}, falha);
      controle.expectNone('/healthz');
      controle.expectNone('/api/agendamentos');
      expect(erro).toHaveBeenCalledTimes(1);
    }
  });
  it('não repete GET proibido', () => {
    const erro = vi.fn();
    http.get('/api/agendamentos').subscribe({error: erro});
    controle.expectOne('/api/agendamentos').flush({}, {status:403,statusText:'Forbidden'});
    controle.expectNone('/healthz');
    expect(erro).toHaveBeenCalledTimes(1);
  });
  it('cancela recuperação no prazo global', async () => {
    const erro = vi.fn();
    http.get('/api/servicos').subscribe({error: erro});
    controle.expectOne('/api/servicos').flush({}, falha);
    const health = controle.expectOne('/healthz');
    await vi.advanceTimersByTimeAsync(180000);
    expect(health.cancelled).toBe(true);
    expect(erro).toHaveBeenCalledTimes(1);
  });
});
