import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export type ModalidadeBloqueio = 'HORARIO' | 'TURNO' | 'DIA_INTEIRO';
export type StatusContatoBloqueio = 'PENDENTE_CONTATO' | 'WHATSAPP_ABERTO' | 'REAGENDADO' | 'CANCELADO';

export interface AgendamentoAfetado {
  agendamentoId: number;
  nomeCliente: string;
  telefoneCliente: string;
  dataHoraOriginal: string;
  servico: string;
  statusContato: StatusContatoBloqueio;
}

export interface Bloqueio {
  id?: number;
  data: string;
  horario?: string | null;
  fimHorario?: string | null;
  modalidade?: ModalidadeBloqueio;
  turno?: 'MANHA' | 'TARDE' | null;
  barbeiroId: number;
  motivo?: string;
  agendamentosAfetados?: AgendamentoAfetado[];
}

export interface BloqueioRequest {
  data: string;
  barbeiroId: number;
  modalidade: ModalidadeBloqueio;
  inicio?: string;
  fim?: string;
  turno?: 'MANHA' | 'TARDE';
  motivo?: string;
}

@Injectable({ providedIn: 'root' })
export class BloqueioService {
  private apiUrl = '/api/bloqueios';

  constructor(private http: HttpClient) { }

  previa(request: BloqueioRequest): Observable<AgendamentoAfetado[]> {
    return this.http.post<AgendamentoAfetado[]>(`${this.apiUrl}/previa`, request);
  }

  criar(bloqueio: BloqueioRequest): Observable<Bloqueio> {
    return this.http.post<Bloqueio>(this.apiUrl, bloqueio);
  }

  listarPorData(data: string): Observable<Bloqueio[]> {
    return this.http.get<Bloqueio[]>(`${this.apiUrl}?data=${data}`);
  }

  listarTodos(): Observable<Bloqueio[]> {
    return this.http.get<Bloqueio[]>(`${this.apiUrl}/todos`);
  }

  listarAfetados(id: number): Observable<AgendamentoAfetado[]> {
    return this.http.get<AgendamentoAfetado[]>(`${this.apiUrl}/${id}/afetados`);
  }

  atualizarContato(id: number, agendamentoId: number, status: StatusContatoBloqueio): Observable<void> {
    return this.http.patch<void>(`${this.apiUrl}/${id}/agendamentos/${agendamentoId}/contato`, { status });
  }

  deletar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
