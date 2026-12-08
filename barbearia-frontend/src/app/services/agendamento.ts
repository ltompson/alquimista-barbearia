import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';


// Define o formato dos dados que serão enviados para o backend
export interface AgendamentoRequest {
  nomeCliente: string;
  telefoneCliente: string;
  frequenciaRetornoDias?: number;
  barbeiroId: number;
  servicoId: number;
  dataHora: string;
}

export interface ReservaFidelizacao {
  id: number;
  cliente?: { nome?: string; telefone?: string } | null;
  barbeiro?: { nome?: string } | null;
  ultimoAgendamento: string;
  ultimoAgendamentoDecorrido?: string | null;
  frequenciaRetornoDias: number | null;
  proximoLembrete: string | null;
  ultimoAvisoAceito?: string | null;
}

export interface ReagendamentoRequest {
  barbeiroId: number;
  servicoId: number;
  dataHora: string;
}

@Injectable({
  providedIn: 'root'
})
export class AgendamentoService {

  // URL base do backend Spring Boot
  private apiUrl = '/api/agendamentos';

  constructor(private http: HttpClient) { }

  // Envia um novo agendamento para o backend
  criar(agendamento: AgendamentoRequest): Observable<any> {
    return this.http.post(this.apiUrl, agendamento);
  }

  // Busca todos os agendamentos (usado no painel admin)
  listar(): Observable<any[]> {
    return this.http.get<any[]>(this.apiUrl);
  }

  listarPorBarbeiro(barbeiroId: number): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/barbeiro/${barbeiroId}`);
  }

  listarFidelizacao(): Observable<ReservaFidelizacao[]> {
    return this.http.get<ReservaFidelizacao[]>(`${this.apiUrl}/fidelizacao`);
  }

  // Cancela um agendamento pelo ID
  cancelar(id: number): Observable<any> {
    return this.http.patch(`${this.apiUrl}/${id}/cancelar`, {});
  }

  reagendar(id: number, dados: ReagendamentoRequest): Observable<any> {
    return this.http.post(`${this.apiUrl}/${id}/reagendar`, dados);
  }

  getHorariosDisponiveis(data: Date, barbeiroId: number, servicoId: number): Observable<string[]> {
    const dataISO = [
      data.getFullYear(),
      String(data.getMonth() + 1).padStart(2, '0'),
      String(data.getDate()).padStart(2, '0')
    ].join('-');

    return this.http.get<string[]>(`${this.apiUrl}/disponiveis`, {
      params: {
        data: dataISO,
        barbeiroId: barbeiroId.toString(),
        servicoId: servicoId.toString()
      }
    });
  }

  getDiasBloqueados(barbeiroId: number): Observable<string[]> {
    return this.http.get<string[]>(`${this.apiUrl}/dias-bloqueados`, { params: { barbeiroId } });
  }

}
