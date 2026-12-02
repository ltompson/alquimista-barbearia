
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface DiaDisponivel {
  id?: number;
  data: string;
  barbeiroId?: number;
  motivo?: string;
  horario?: string;
}

@Injectable({ providedIn: 'root' })
export class DiaDisponivelService {

  private apiUrl = '/api/dias-disponiveis';
  private agendamentoUrl = '/api/agendamentos';

  constructor(private http: HttpClient) { }

  criar(dia: DiaDisponivel): Observable<DiaDisponivel> {
    return this.http.post<DiaDisponivel>(this.apiUrl, dia);
  }

  listarPorData(data: string): Observable<DiaDisponivel[]> {
    return this.http.get<DiaDisponivel[]>(
      this.apiUrl,
      { params: { data } }
    );
  }

  deletar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  isDiaDisponivel(
    data: string,
    barbeiroId: number
  ): Observable<boolean> {
    return this.http.get<boolean>(
      `${this.agendamentoUrl}/dia-disponivel`,
      { params: { data, barbeiroId: barbeiroId.toString() } }
    );
  }

  // Consulta publica utilizada pelo agendamento dos clientes
  listarPorBarbeiro(
    barbeiroId: number
  ): Observable<DiaDisponivel[]> {
    return this.http.get<DiaDisponivel[]>(
      `${this.apiUrl}/barbeiro/${barbeiroId}`
    );
  }

  // Consulta autenticada utilizada no painel administrativo
  listarParaGerenciamento(
    barbeiroId: number
  ): Observable<DiaDisponivel[]> {
    return this.http.get<DiaDisponivel[]>(
      `${this.apiUrl}/gerenciar/barbeiro/${barbeiroId}`
    );
  }
}
