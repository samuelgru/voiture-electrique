import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { ImportResult, LieuPerso, Parametres, PrixEssence, Recharge, RechargeRequest, ReleveKm, SourceSynchro, StatutSynchro, Synthese, Tarif } from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private base = '/api';

  synthese(): Observable<Synthese> {
    return this.http.get<Synthese>(`${this.base}/synthese`);
  }

  recharges(): Observable<Recharge[]> {
    return this.http.get<Recharge[]>(`${this.base}/recharges`);
  }
  creerRecharge(r: RechargeRequest): Observable<Recharge> {
    return this.http.post<Recharge>(`${this.base}/recharges`, r);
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
    return this.http.get<ReleveKm[]>(`${this.base}/releves`);
  }
  enregistrerReleve(r: ReleveKm): Observable<ReleveKm> {
    return r.id
      ? this.http.put<ReleveKm>(`${this.base}/releves/${r.id}`, r)
      : this.http.post<ReleveKm>(`${this.base}/releves`, r);
  }
  supprimerReleve(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/releves/${id}`);
  }

  parametres(): Observable<Parametres> {
    return this.http.get<Parametres>(`${this.base}/parametres`);
  }
  enregistrerParametres(p: Parametres): Observable<Parametres> {
    return this.http.put<Parametres>(`${this.base}/parametres`, p);
  }

  statutSynchro(source: SourceSynchro): Observable<StatutSynchro> {
    return this.http.get<StatutSynchro[]>(`${this.base}/synchro`).pipe(map((l) => l.find((s) => s.source === source)!));
  }
  forcerSynchro(source: SourceSynchro): Observable<StatutSynchro> {
    return this.http.post<StatutSynchro>(`${this.base}/synchro/${source}`, null);
  }

  exporter(): Observable<Blob> {
    return this.http.get(`${this.base}/export`, { responseType: 'blob' });
  }

  importer(fichier: File): Observable<ImportResult> {
    const form = new FormData();
    form.append('fichier', fichier);
    return this.http.post<ImportResult>(`${this.base}/import`, form);
  }
}

/** Extrait un message lisible d'une erreur HTTP Spring. */
export function messageErreur(e: any): string {
  return e?.error?.detail || e?.error?.message || e?.message || 'Erreur inattendue';
}
