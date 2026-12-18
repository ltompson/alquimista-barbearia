import { Injectable, inject, DOCUMENT } from '@angular/core';
import { HttpBackend, HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, defer, finalize, mergeMap, retry, shareReplay, takeUntil, throwError, timer } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ReativacaoService {
  private readonly http = new HttpClient(inject(HttpBackend));
  private readonly document = inject(DOCUMENT);
  private pendente?: Observable<string>;

  aguardar(): Observable<string> {
    if (this.pendente) return this.pendente;
    const origem = this.document.querySelector('meta[name="alquimista-api-origin"]')?.getAttribute('content')?.trim();
    let url: string;
    try {
      const parsed = origem ? new URL(origem) : undefined;
      if (parsed && (parsed.protocol !== 'https:' || parsed.username || parsed.password || parsed.pathname !== '/' || parsed.search || parsed.hash)) throw new Error('Origem inválida');
      url = (parsed?.origin ?? '') + '/healthz';
    } catch (erro) { return throwError(() => erro); }
    this.pendente = defer(() => this.http.get(url, { responseType: 'text', timeout: 15000 })).pipe(
      mergeMap(body => body.trim() === 'ok' ? [body] : throwError(() => new HttpErrorResponse({ status: 503, statusText: 'Backend ainda indisponível' }))),
      retry({ count: 20, delay: (erro, tentativa) =>
        erro instanceof HttpErrorResponse && [0, 502, 503, 504].includes(erro.status)
          ? timer(Math.min(tentativa * 2000, 10000)) : throwError(() => erro) }),
      takeUntil(timer(180000).pipe(mergeMap(() => throwError(() => new HttpErrorResponse({ status: 0, statusText: 'Tempo limite de reativação' }))))),
      finalize(() => { this.pendente = undefined; }),
      shareReplay({ bufferSize: 1, refCount: true })
    );
    return this.pendente;
  }
}
