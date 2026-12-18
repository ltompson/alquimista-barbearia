import { inject } from '@angular/core';
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { defer, mergeMap, retry, takeUntil, throwError, timer } from 'rxjs';
import { ReativacaoService } from './reativacao.service';

export const disponibilidadeInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) return next(req);
  const reativacao = inject(ReativacaoService);
  if (req.method !== 'GET') return next(req.clone({ timeout: 90000 }));
  const leitura = defer(() => next(req.clone({ timeout: 15000 }))).pipe(
    retry({ count: 2, delay: (erro: unknown) =>
      erro instanceof HttpErrorResponse && [0, 502, 503, 504, 200].includes(erro.status)
        ? reativacao.aguardar() : throwError(() => erro) }),
    takeUntil(timer(180000).pipe(mergeMap(() =>
      throwError(() => new HttpErrorResponse({ status: 0, statusText: 'Tempo limite da API' })))))
  );
  return leitura;
};
