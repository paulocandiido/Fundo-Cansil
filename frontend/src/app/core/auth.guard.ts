import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Sessao } from './sessao';

// A autorização real continua no backend; o guard organiza apenas a navegação.
export const autenticado: CanActivateFn = () => inject(Sessao).usuario() ? true : inject(Router).createUrlTree(['/login']);
export const visitante: CanActivateFn = () => inject(Sessao).usuario() ? inject(Router).createUrlTree(['/carteira']) : true;
export const administrador: CanActivateFn = () => {
  const usuario = inject(Sessao).usuario(), router = inject(Router);
  return !usuario ? router.createUrlTree(['/login']) : usuario.papel === 'ADMIN' ? true : router.createUrlTree(['/carteira']);
};
