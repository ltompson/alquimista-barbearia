import { bootstrapApplication } from '@angular/platform-browser';
import { NavigationEnd, NavigationError, Router } from '@angular/router';
import { appConfig } from './app/app.config';
import { App } from './app/app';

function finishStartup(): void {
  // Não manter a abertura por um tempo artificial: retire após a rota inicial renderizar.
  requestAnimationFrame(() => requestAnimationFrame(() =>
    document.getElementById('alquimista-startup')?.remove()
  ));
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
