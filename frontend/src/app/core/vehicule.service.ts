import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Vehicule } from './models';

const CLE_CHOIX = 'zoe.vehicule';

function lireChoix(): number | null {
  try {
    const v = localStorage.getItem(CLE_CHOIX);
    return v ? Number(v) : null;
  } catch {
    return null; // stockage indisponible (navigation privée…) : on retombe sur le premier véhicule
  }
}

/** Liste des véhicules et véhicule affiché. Le choix est mémorisé dans le navigateur. */
@Injectable({ providedIn: 'root' })
export class VehiculeService {
  private http = inject(HttpClient);

  readonly vehicules = signal<Vehicule[]>([]);
  private choix = signal<number | null>(lireChoix());
  /** Véhicule affiché : celui choisi (s'il existe encore), à défaut le premier. */
  readonly courant = computed(() => {
    const l = this.vehicules();
    return l.find((v) => v.id === this.choix()) ?? l[0] ?? null;
  });
  private chargement?: Promise<void>;

  /** Charge la liste une seule fois ; {@link rafraichir} la recharge après une modification. */
  charger(): Promise<void> {
    this.chargement ??= this.rafraichir().catch((e) => {
      this.chargement = undefined;
      throw e;
    });
    return this.chargement;
  }

  async rafraichir(): Promise<void> {
    this.vehicules.set(await firstValueFrom(this.http.get<Vehicule[]>('/api/vehicules')));
  }

  choisir(id: number): void {
    this.choix.set(id);
    try {
      localStorage.setItem(CLE_CHOIX, String(id));
    } catch {
      /* le choix reste valable pour la session */
    }
  }

  creer(v: Vehicule): Observable<Vehicule> {
    return this.http.post<Vehicule>('/api/vehicules', v);
  }

  modifier(id: number, v: Vehicule): Observable<Vehicule> {
    return this.http.put<Vehicule>(`/api/vehicules/${id}`, v);
  }
}
