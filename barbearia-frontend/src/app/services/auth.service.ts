import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class AuthService {

  private apiUrl = '/api/auth';

  constructor(private http: HttpClient) { }

  login(usuario: string, senha: string): Observable<any> {
    return this.http.post(`${this.apiUrl}/login`, { usuario, senha });
  }

  alterarSenha(senhaAtual: string, novaSenha: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/conta/senha`, { senhaAtual, novaSenha });
  }

  gerarCodigoRecuperacao(senhaAtual: string): Observable<{codigo: string}> {
    return this.http.post<{codigo: string}>(`${this.apiUrl}/conta/recuperacao`, { senhaAtual });
  }

  recuperarSenha(usuario: string, codigo: string, novaSenha: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/recuperar-senha`, { usuario, codigo, novaSenha });
  }

  criarAdministrador(dados: {nome: string; usuario: string; senha: string; senhaAtual: string}): Observable<unknown> {
    return this.http.post(`${this.apiUrl}/conta/administradores`, dados);
  }

  logout(): void {
    localStorage.removeItem('jwt');
    localStorage.removeItem('role');
  }

  getToken(): string | null {
    return localStorage.getItem('jwt');
  }

  isLogado(): boolean {
    return !!this.getToken();
  }

  getUsuario(): string {
    const token = this.getToken();
    if (!token) return '';
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return payload.sub || '';
    } catch {
      return '';
    }
  }

  getRole(): string {
    return localStorage.getItem('role') || 'FUNCIONARIO';
  }

  getBarbeiroId(): number | null {
    const token = this.getToken();
    if (!token) return null;
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return payload.barbeiroId || null;
    } catch {
      return null;
    }
  }

  isAdmin(): boolean {
    return this.getRole() === 'ADMIN';
  }
}
