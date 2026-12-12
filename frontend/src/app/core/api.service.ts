import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { VehiculeService } from './vehicule.service';
import { Consolidation, ImportResult, LieuPerso, PrixEssence, Recharge, RechargeRequest, ReleveKm, SourceSynchro, StatutSynchro, Synthese, Tarif } from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private vehicules = inject(VehiculeService);
  private base = '/api';

  /** Les écrans par véhicule (synthèse, recharges, relevés…) portent sur le véhicule affiché. */
  private options(): { params?: HttpParams } {
    const id = this.vehicules.courant()?.id;
    return id != null ? { params: new HttpParams().set('vehiculeId', id) } : {};
  }

  synthese(): Observable<Synthese> {
    return this.http.get<Synthese>(`${this.base}/synthese`, this.options());
  }

  /** Tous les véhicules, indépendamment du véhicule affiché. */
  consolidation(): Observable<Consolidation> {
    return this.http.get<Consolidation>(`${this.base}/consolidation`);
  }

  recharges(): Observable<Recharge[]> {
    return this.http.get<Recharge[]>(`${this.base}/recharges`, this.options());
  }
  creerRecharge(r: RechargeRequest): Observable<Recharge> {
    return this.http.post<Recharge>(`${this.base}/recharges`, r, this.options());
  }
  modifierRecharge(id: number, r: RechargeRequest): Observable<Recharge> {
    return this.http.put<Recharge>(`${this.base}/recharges/${id}`, r);
  }
  supprimerRecharge(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/recharges/${id}`);
  }

  tarifs(): Observable<Tarif[]> {
    return this.http.get<Tarif[]>(`${this.base}/tarifs`);
  }
  enregistrerTarif(t: Tarif): Observable<Tarif> {
    return t.id
      ? this.http.put<Tarif>(`${this.base}/tarifs/${t.id}`, t)
      : this.http.post<Tarif>(`${this.base}/tarifs`, t);
  }
  supprimerTarif(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/tarifs/${id}`);
  }

  prixEssence(): Observable<PrixEssence[]> {
    return this.http.get<PrixEssence[]>(`${this.base}/prix-essence`);
  }
  enregistrerPrixEssence(p: PrixEssence): Observable<PrixEssence> {
    return p.id
      ? this.http.put<PrixEssence>(`${this.base}/prix-essence/${p.id}`, p)
      : this.http.post<PrixEssence>(`${this.base}/prix-essence`, p);
  }
  supprimerPrixEssence(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/prix-essence/${id}`);
  }

  lieux(): Observable<LieuPerso[]> {
    return this.http.get<LieuPerso[]>(`${this.base}/lieux`);
  }
  enregistrerLieu(l: LieuPerso): Observable<LieuPerso> {
    return l.id
      ? this.http.put<LieuPerso>(`${this.base}/lieux/${l.id}`, l)
      : this.http.post<LieuPerso>(`${this.base}/lieux`, l);
  }
  supprimerLieu(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/lieux/${id}`);
  }

  releves(): Observable<ReleveKm[]> {
    return this.http.get<ReleveKm[]>(`${this.base}/releves`, this.options());
  }
  enregistrerReleve(r: ReleveKm): Observable<ReleveKm> {
    return r.id
      ? this.http.put<ReleveKm>(`${this.base}/releves/${r.id}`, r)
      : this.http.post<ReleveKm>(`${this.base}/releves`, r, this.options());
  }
  supprimerReleve(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/releves/${id}`);
  }

  statutSynchro(source: SourceSynchro): Observable<StatutSynchro> {
    return this.http.get<StatutSynchro[]>(`${this.base}/synchro`, this.options()).pipe(map((l) => l.find((s) => s.source === source)!));
  }
  forcerSynchro(source: SourceSynchro): Observable<StatutSynchro> {
    return this.http.post<StatutSynchro>(`${this.base}/synchro/${source}`, null, this.options());
  }

  exporter(): Observable<Blob> {
    return this.http.get(`${this.base}/export`, { responseType: 'blob', ...this.options() });
  }

  importer(fichier: File): Observable<ImportResult> {
    const form = new FormData();
    form.append('fichier', fichier);
    return this.http.post<ImportResult>(`${this.base}/import`, form, this.options());
  }
}

/** Extrait un message lisible d'une erreur HTTP Spring. */
export function messageErreur(e: any): string {
  return e?.error?.detail || e?.error?.message || e?.message || 'Erreur inattendue';
}
