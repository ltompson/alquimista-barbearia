import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AgendamentoService } from './agendamento';

describe('AgendamentoService', () => {
  let service: AgendamentoService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });

    service = TestBed.inject(AgendamentoService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('envia serviço e data local ao consultar horários', () => {
    const dataLocal = new Date(2026, 10, 17, 0, 0, 0);
    let horarios: string[] | undefined;

    service.getHorariosDisponiveis(dataLocal, 4, 9).subscribe((resultado) => {
      horarios = resultado;
    });

    const requisicao = httpTestingController.expectOne(
      '/api/agendamentos/disponiveis?data=2026-11-17&barbeiroId=4&servicoId=9'
    );

    expect(requisicao.request.method).toBe('GET');
    requisicao.flush(['08:00', '08:30']);
    expect(horarios).toEqual(['08:00', '08:30']);
  });
});
