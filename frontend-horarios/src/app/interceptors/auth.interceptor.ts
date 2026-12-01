import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const token = authService.getToken();
  const esLogin = req.url.includes('/api/auth/login');
  const esApi = req.url.includes('/api/');

  const request = token && esApi && !esLogin
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(request).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && !esLogin) {
        if (err.status === 401) {
          authService.logout('Su sesión ha expirado o las credenciales ya no son válidas. Inicie sesión nuevamente.');
          if (!router.url.startsWith('/login')) {
            router.navigate(['/login']);
          }
        } else if (err.status === 403) {
          const detalle =
            err.error && typeof err.error === 'object' && ('message' in err.error || 'mensaje' in err.error)
              ? String((err.error as { message?: string; mensaje?: string }).message ?? (err.error as { mensaje?: string }).mensaje ?? 'No cuenta con permisos suficientes para ejecutar esta acción.')
              : 'No cuenta con permisos suficientes para ejecutar esta acción.';
          authService.notificarAvisoSeguridad({
            tipo: 'danger',
            titulo: 'Permisos insuficientes (403)',
            mensaje: detalle
          });
        }
      }
      return throwError(() => err);
    })
  );
};
