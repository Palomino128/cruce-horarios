import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, RolCanonico, RolUsuario } from '../services/auth.service';

export const authGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);
  if (authService.isAuthenticated()) {
    return true;
  }
  return router.createUrlTree(['/login']);
};

export const roleGuard: CanActivateFn = route => {
  const authService = inject(AuthService);
  const router = inject(Router);
  if (!authService.isAuthenticated()) {
    return router.createUrlTree(['/login']);
  }
  const rolesPermitidos = route.data['roles'] as Array<RolCanonico | RolUsuario> | undefined;
  if (!rolesPermitidos || rolesPermitidos.length === 0 || authService.hasAnyRole(...rolesPermitidos)) {
    return true;
  }
  authService.notificarAvisoSeguridad({
    tipo: 'danger',
    titulo: 'Acceso restringido por rol',
    mensaje: 'Su perfil actual no tiene permisos para acceder a la sección solicitada.'
  });
  return router.createUrlTree(['/consulta-horario']);
};
