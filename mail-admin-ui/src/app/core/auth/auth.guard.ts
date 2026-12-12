import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Route guard: unauthenticated → /login; optional per-route roles via data.roles. */
export const authGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isLoggedIn()) {
    return router.createUrlTree(['/login']);
  }
  const roles = route.data['roles'] as string[] | undefined;
  if (roles && !auth.hasAnyRole(...roles)) {
    return router.createUrlTree(['/inbox']);
  }
  return true;
};
