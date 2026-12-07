import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { mergeMap, retry, takeUntil, throwError, timer } from 'rxjs';

export const disponibilidadeInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) return next(req);

  const resposta = next(req.clone({ timeout: 90000 }));
  if (req.method !== 'GET') return resposta;

  // Apenas o catálogo público de uma visita real tem recuperação estendida.
  // 200 com erro de parsing pode ser a página HTML de inicialização do host.
  const catalogo = ['/api/servicos', '/api/barbeiros'].includes(req.url);
  const leitura = resposta.pipe(retry({
    count: catalogo ? 12 : 1,
    delay: (erro: unknown, tentativa: number) => {
      const transitorio = erro instanceof HttpErrorResponse &&
        ([0, 502, 503, 504].includes(erro.status) || (catalogo && erro.status === 200));
      return transitorio
        ? timer(catalogo ? ([1000, 2000, 2000, 3000, 5000][tentativa - 1] ?? 20000) : 1000)
        : throwError(() => erro);
    }
  }));
  // Prazo global: encerra também tentativas ainda pendentes.
  if (!catalogo) return leitura;
  return leitura.pipe(takeUntil(timer(180000).pipe(mergeMap(() =>
    throwError(() => new HttpErrorResponse({ status: 0, statusText: 'Tempo limite da agenda' }))
  ))));
};
