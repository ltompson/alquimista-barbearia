import { DOCUMENT } from '@angular/common';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { origemApiInterceptor } from './origem-api.interceptor';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from '../services/auth.service';

describe('Origem de API independente', () => {
  let http: HttpClient;
  let controle: HttpTestingController;
  let meta: HTMLMetaElement;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptors([authInterceptor, origemApiInterceptor])),
      provideHttpClientTesting(),
      { provide: AuthService, useValue: { getToken: () => 'token-ficticio' } }
    ] });
    http = TestBed.inject(HttpClient);
    controle = TestBed.inject(HttpTestingController);
    const doc = TestBed.inject(DOCUMENT);
    meta = doc.createElement('meta');
    meta.name = 'alquimista-api-origin';
    doc.head.appendChild(meta);
  });
  afterEach(() => { controle.verify(); meta.remove(); });
  it('preserva API relativa em desenvolvimento e no Docker integrado', () => {
    http.get('/api/servicos').subscribe();
    controle.expectOne('/api/servicos').flush([]);
  });
  it('redireciona catálogo público para origem HTTPS sem enviar token', () => {
    meta.content = 'https://api.exemplo.invalid';
    http.get('/api/servicos').subscribe();
    const req = controle.expectOne('https://api.exemplo.invalid/api/servicos');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush([]);
  });
  it('mantém autenticação na API administrativa configurada, não em recursos externos', () => {
    meta.content = 'https://api.exemplo.invalid';
    http.get('/api/agendamentos').subscribe();
    const req = controle.expectOne('https://api.exemplo.invalid/api/agendamentos');
    expect(req.request.headers.get('Authorization')).toBe('Bearer token-ficticio');
    req.flush([]);
    http.get('https://outro.exemplo.invalid/recurso').subscribe();
    const externo = controle.expectOne('https://outro.exemplo.invalid/recurso');
    expect(externo.request.headers.has('Authorization')).toBe(false);
    externo.flush({});
  });
  it('rejeita origem HTTP ou URL com caminho antes de enviar', () => {
    const erro = vi.fn();
    meta.content = 'http://api.exemplo.invalid';
    http.get('/api/agendamentos').subscribe({error: erro});
    meta.content = 'https://api.exemplo.invalid/caminho';
    http.get('/api/agendamentos').subscribe({error: erro});
    controle.expectNone(r => true);
    expect(erro).toHaveBeenCalledTimes(2);
  });
});
