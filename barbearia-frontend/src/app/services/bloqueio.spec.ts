import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { BloqueioRequest, BloqueioService } from './bloqueio';

describe('BloqueioService', () => {
  let service: BloqueioService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(BloqueioService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta afetados enviando a modalidade e intervalo específicos', () => {
    const payload: BloqueioRequest = {
      data: '2026-11-20', barbeiroId: 7, modalidade: 'HORARIO', inicio: '10:00:00', fim: '11:00:00'
    };
    service.previa(payload).subscribe((afetados) => expect(afetados).toEqual([]));
    const request = http.expectOne('/api/bloqueios/previa');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(payload);
    request.flush([]);
  });

  it('atualiza o acompanhamento para WhatsApp aberto sem estado de envio', () => {
    service.atualizarContato(3, 9, 'WHATSAPP_ABERTO').subscribe();
    const request = http.expectOne('/api/bloqueios/3/agendamentos/9/contato');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'WHATSAPP_ABERTO' });
    request.flush(null);
  });
});
