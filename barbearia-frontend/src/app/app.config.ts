import {
  ApplicationConfig,
  provideZoneChangeDetection,
  LOCALE_ID,
} from "@angular/core";
import { provideRouter } from "@angular/router";
import {
  provideHttpClient,
  withInterceptors,
  withXhr,
} from "@angular/common/http";
import { provideAnimationsAsync } from "@angular/platform-browser/animations/async";
import { MAT_DATE_LOCALE } from "@angular/material/core";
import { registerLocaleData } from "@angular/common";
import localePt from "@angular/common/locales/pt";
import { authInterceptor } from "./interceptors/auth.interceptor";
import { disponibilidadeInterceptor } from "./interceptors/disponibilidade.interceptor";

import { origemApiInterceptor } from "./interceptors/origem-api.interceptor";

registerLocaleData(localePt);

import { routes } from "./app.routes";

export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideRouter(routes),
    provideHttpClient(
      withXhr(),
      withInterceptors([
        authInterceptor,
        disponibilidadeInterceptor,
        origemApiInterceptor,
      ]),
    ), // 👈 registra o interceptor
    provideAnimationsAsync(),
    { provide: LOCALE_ID, useValue: "pt-BR" },
    { provide: MAT_DATE_LOCALE, useValue: "pt-BR" },
  ],
};
