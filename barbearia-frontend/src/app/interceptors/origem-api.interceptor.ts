import { DOCUMENT } from '@angular/common';
import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { throwError } from 'rxjs';

// A autenticação e o retry são tratados antes deste interceptor.
// O valor público de configuração nunca contém credenciais.
export const origemApiInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) return next(req);
  const origem = inject(DOCUMENT).querySelector('meta[name="alquimista-api-origin"]')?.getAttribute('content')?.trim();
  if (!origem) return next(req);
  try {
    const url = new URL(origem);
    if (url.protocol !== 'https:' || url.username || url.password ||
        url.pathname !== '/' || url.search || url.hash) {
      throw new Error('Origem inválida');
    }
    return next(req.clone({ url: url.origin + req.url }));
  } catch {
    return throwError(() => new Error('Configuração da API inválida.'));
  }
};
