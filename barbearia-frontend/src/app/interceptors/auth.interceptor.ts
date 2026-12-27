import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const token = authService.getToken();

  // Não envie JWT para recursos externos ou endpoints que não exigem autenticação.
  const publico = req.url === '/api/auth/login' || req.url === '/api/auth/recuperar-senha' ||
    (req.method === 'POST' && ['/api/agendamentos', '/api/fidelidade/cartao'].includes(req.url)) ||
    (req.method === 'GET' && (
      ['/api/barbeiros', '/api/servicos', '/api/agendamentos/disponiveis',
        '/api/agendamentos/dia-disponivel', '/api/agendamentos/dias-bloqueados',
        '/api/dias-disponiveis'].includes(req.url) ||
      /^\/api\/dias-disponiveis\/barbeiro\/\d+$/.test(req.url)
    ));
  if (token && req.url.startsWith('/api/') && !publico) {
    const cloned = req.clone({
      headers: req.headers.set('Authorization', `Bearer ${token}`)
    });
    return next(cloned);
  }

  return next(req);
};
