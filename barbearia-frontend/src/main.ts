import { bootstrapApplication } from '@angular/platform-browser';
import { NavigationEnd, NavigationError, Router } from '@angular/router';
import { appConfig } from './app/app.config';
import { App } from './app/app';

function finishStartup(): void {
  const splash = document.getElementById('alquimista-startup');
  if (!splash) return;
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const started = performance.getEntriesByName('alquimista-startup-visible')[0]?.startTime ?? performance.now();
  const remaining = reduced ? 0 : Math.max(0, 1300 - (performance.now() - started));
  requestAnimationFrame(() => requestAnimationFrame(() => {
    setTimeout(() => {
      if (reduced) {
        splash.remove();
        return;
      }
      splash.setAttribute('data-ready', '');
      splash.addEventListener('transitionend', () => splash.remove(), { once: true });
      // Fallback caso o navegador suspenda ou não dispare a transição.
      setTimeout(() => splash.remove(), 350);
    }, remaining);
  }));
}

function startupError(): void {
  document.getElementById('alquimista-startup')?.setAttribute('data-failed', '');
  const status = document.getElementById('alquimista-startup-status');
  if (status) status.textContent = 'Não foi possível carregar a aplicação.';
}

bootstrapApplication(App, appConfig)
  .then(app => {
    const router = app.injector.get(Router);
    if (router.navigated) {
      finishStartup();
      return;
    }
    const subscription = router.events.subscribe(event => {
      if (event instanceof NavigationEnd) {
        subscription.unsubscribe();
        finishStartup();
      } else if (event instanceof NavigationError) {
        subscription.unsubscribe();
        startupError();
      }
    });
  })
  .catch(err => {
    startupError();
    console.error(err);
  });
