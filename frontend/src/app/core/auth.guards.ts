import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { VehiculeService } from './vehicule.service';

/** Charge les véhicules avant d'afficher une page, pour que ses requêtes portent sur le véhicule choisi. */
async function chargerVehicules(vehicules: VehiculeService): Promise<void> {
  try {
    await vehicules.charger();
  } catch {
    /* la page affichera l'erreur de ses propres requêtes */
  }
}

/** Page réservée aux utilisateurs connectés. */
export const connecteGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const vehicules = inject(VehiculeService);
  if (!(await auth.verifier())) return router.createUrlTree(['/login']);
  await chargerVehicules(vehicules);
  return true;
};

/** Page réservée à l'administrateur (tarifs, paramètres). */
export const adminGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const vehicules = inject(VehiculeService);
  const u = await auth.verifier();
  if (!u) return router.createUrlTree(['/login']);
  if (u.role !== 'ADMIN') return router.createUrlTree(['/']);
  await chargerVehicules(vehicules);
  return true;
};

/** Renvoie vers la page de connexion si la session a expiré. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  return next(req).pipe(
    catchError((e: HttpErrorResponse) => {
      if (e.status === 401 && !req.url.startsWith('/api/auth/')) {
        auth.sessionExpiree();
      }
      return throwError(() => e);
    }),
  );
};
