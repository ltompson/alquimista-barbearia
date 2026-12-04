import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Servico {
  id?: number;
  barbeiroId?: number | null;
  nome: string;
  preco: number;
  duracaoMinutos: number;
  ativo?: boolean;
}

@Injectable({ providedIn: 'root' })
export class ServicoService {

  private apiUrl = '/api/servicos';

  constructor(private http: HttpClient) { }

  // Apenas ativos — tela de agendamento
  listarAtivos(): Observable<Servico[]> {
    return this.http.get<Servico[]>(this.apiUrl);
  }

  // Todos — painel admin
  listarTodos(): Observable<Servico[]> {
    return this.http.get<Servico[]>(`${this.apiUrl}/todos`);
  }

  listarMeus(): Observable<Servico[]> {
    return this.http.get<Servico[]>(this.apiUrl + '/meus');
  }

  criar(servico: Servico, proprio = false): Observable<Servico> {
    return this.http.post<Servico>(this.apiUrl + (proprio ? '/meus' : ''), servico);
  }

  atualizar(id: number, servico: Servico, proprio = false): Observable<Servico> {
    return this.http.put<Servico>(`${this.apiUrl}${proprio ? '/meus' : ''}/${id}`, servico);
  }

  toggleAtivo(id: number, proprio = false): Observable<Servico> {
    return this.http.patch<Servico>(`${this.apiUrl}${proprio ? '/meus' : ''}/${id}/toggle`, {});
  }

  deletar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
