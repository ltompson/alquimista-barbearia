
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/**
 * Dados básicos retornados pela API.
 * Funcionários recebem somente ID e nome.
 */
export interface Barbeiro {
  id: number;
  nome: string;
  telefone?: string;
  ativo?: boolean;
}

/**
 * Dados completos retornados ao administrador.
 */
export interface BarbeiroAdmin extends Barbeiro {
  telefone: string;
  ativo: boolean;
}

/**
 * Dados obrigatórios para cadastro.
 */
export interface BarbeiroCadastro {
  nome: string;
  telefone: string;
  ativo: boolean;
}

/**
 * Dados obrigatórios para atualização.
 */
export type BarbeiroAtualizacao = BarbeiroCadastro;

@Injectable({
  providedIn: 'root'
})
export class BarbeiroService {

  private readonly apiUrl = '/api/barbeiros';

  constructor(private http: HttpClient) { }

  /**
   * Lista somente barbeiros ativos.
   * Endpoint público utilizado no agendamento.
   */
  listarAtivos(): Observable<Barbeiro[]> {
    return this.http.get<Barbeiro[]>(this.apiUrl);
  }

  /**
   * Lista todos os barbeiros, ativos e inativos.
   * Endpoint exclusivo do administrador.
   */
  listarTodos(): Observable<BarbeiroAdmin[]> {
    return this.http.get<BarbeiroAdmin[]>(`${this.apiUrl}/todos`);
  }

  /**
   * Busca um barbeiro específico.
   * A resposta depende da autorização:
   * ADMIN recebe dados administrativos;
   * FUNCIONARIO recebe somente dados públicos.
   */
  buscarPorId(id: number): Observable<Barbeiro> {
    return this.http.get<Barbeiro>(`${this.apiUrl}/${id}`);
  }

  /**
   * Cadastra um barbeiro.
   * Nome, telefone e ativo são obrigatórios.
   */
  criar(barbeiro: BarbeiroCadastro): Observable<BarbeiroAdmin> {
    return this.http.post<BarbeiroAdmin>(this.apiUrl, barbeiro);
  }

  /**
   * Atualiza os dados de um barbeiro.
   * O estado ativo precisa ser informado explicitamente.
   */
  atualizar(
    id: number,
    barbeiro: BarbeiroAtualizacao
  ): Observable<BarbeiroAdmin> {
    return this.http.put<BarbeiroAdmin>(
      `${this.apiUrl}/${id}`,
      barbeiro
    );
  }

  /**
   * Alterna o estado ativo/inativo.
   */
  toggleAtivo(id: number): Observable<BarbeiroAdmin> {
    return this.http.patch<BarbeiroAdmin>(
      `${this.apiUrl}/${id}/toggle`,
      {}
    );
  }

  /**
   * Realiza exclusão lógica no backend.
   */
  deletar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
