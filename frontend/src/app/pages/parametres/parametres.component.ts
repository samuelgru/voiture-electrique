import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, messageErreur } from '../../core/api.service';
import { ImportResult, Vehicule } from '../../core/models';
import { VehiculeService } from '../../core/vehicule.service';

@Component({
  selector: 'app-parametres',
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <h1>Paramètres</h1>

    @if (erreur()) {
      <div class="alert error">{{ erreur() }}</div>
    }
    @if (message()) {
      <div class="alert success">{{ message() }}</div>
    }

    <div class="card">
      <div class="toolbar">
        <h2>Véhicules</h2>
        @if (!edition()) {
          <button class="primary" (click)="ajouter()">+ Ajouter un véhicule</button>
        }
      </div>
      <p class="muted">
        Les véhicules du compte MyRenault sont ajoutés automatiquement (relevés du kilométrage et des recharges) :
        il reste à compléter leur nom et leur contrat. Un véhicule sans VIN n'est pas relevé automatiquement.
      </p>
      <div class="table-wrap">
        <table>
          <thead>
            <tr><th>Nom</th><th>VIN</th><th>Suivi depuis</th><th>Contrat</th><th></th></tr>
          </thead>
          <tbody>
            @for (v of vehicules.vehicules(); track v.id) {
              <tr [class.current]="v.id === vehicules.courant()?.id">
                <td>
                  {{ v.nom }}
                  @if (v.id === vehicules.courant()?.id) { <span class="badge">affiché</span> }
                </td>
                <td>{{ v.vin ?? '—' }}</td>
                <td>{{ v.contratDebut | date: 'dd/MM/yyyy' }}</td>
                <td>
                  @if (v.contratKm != null) {
                    {{ v.contratKm | number: '1.0-0' }} km sur {{ v.contratDureeAns }} an(s)
                  } @else {
                    Sans contrat
                  }
                </td>
                <td><button class="icon" (click)="modifier(v)" title="Modifier">✎</button></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>

    @if (edition(); as v) {
      <form class="card" (ngSubmit)="enregistrer()">
        <h2>{{ v.id ? 'Modifier ' + v.nom : 'Nouveau véhicule' }}</h2>
        <p class="muted">
          Le contrat est facultatif (véhicule acheté, par exemple) : sans durée ni kilométrage de contrat, seuls
          le suivi kilométrique, les coûts et la comparaison avec l'essence sont calculés. Le kilométrage et la
          durée vont ensemble, et la pénalité n'a de sens qu'avec eux.
        </p>
        <div class="form-grid">
          <label>Nom <input type="text" name="nom" [(ngModel)]="v.nom" maxlength="100" required /></label>
          <label>VIN (facultatif) <input type="text" name="vin" [(ngModel)]="v.vin" maxlength="17" placeholder="17 caractères" /></label>
          <label>Début du suivi / du contrat <input type="date" name="debut" [(ngModel)]="v.contratDebut" required /></label>
          <label>Compteur au début <input type="number" name="kmDebut" [(ngModel)]="v.kmDebut" min="0" required /></label>
          <label>Durée du contrat (ans, facultatif) <input type="number" name="duree" [(ngModel)]="v.contratDureeAns" min="1" /></label>
          <label>Kilométrage du contrat (facultatif) <input type="number" name="km" [(ngModel)]="v.contratKm" min="1" /></label>
          <label>
            Pénalité (€/km en trop)
            <input type="number" name="pen" [(ngModel)]="v.penaliteParKm" step="0.0001" min="0"
                   [disabled]="v.contratKm == null || v.contratDureeAns == null" />
          </label>
          <label>Conso essence (L/100 km) <input type="number" name="conso" [(ngModel)]="v.consoEssenceL100" step="0.1" min="0" /></label>
        </div>
        <div class="actions" style="margin-top: 14px">
          <button type="submit" class="primary">Enregistrer</button>
          <button type="button" (click)="edition.set(null)">Annuler</button>
        </div>
      </form>
    }

    <div class="card">
      <h2>Export Excel</h2>
      <p class="muted">
        Télécharge les données du véhicule affiché
        @if (vehicules.courant(); as c) { (<strong>{{ c.nom }}</strong>) }
        — recharges, tarifs, relevés, paramètres — dans un fichier Excel
        au format de l'import : il peut être réimporté tel quel, et sert de modèle (voir l'onglet « Lisez-moi »).
      </p>
      <div class="actions">
        <button class="primary" [disabled]="exportEnCours()" (click)="exporter()">
          {{ exportEnCours() ? 'Export…' : 'Exporter' }}
        </button>
      </div>
    </div>

    <div class="card">
      <h2>Import du fichier Excel</h2>
      <p class="muted">
        Importe un fichier Excel (onglets « Zoe », « Prix Electricité » et « Synthèse ») pour le véhicule affiché
        @if (vehicules.courant(); as c) { (<strong>{{ c.nom }}</strong>) } : le classeur
        <code>electricite.xlsx</code> ou un fichier exporté ci-dessus.
        <strong>Ses recharges, relevés et paramètres existants sont remplacés.</strong>
      </p>
      @if (plusieursVehicules()) {
        <p class="muted">
          Les tarifs, prix de l'essence et lieux de recharge sont communs à tous les véhicules : avec plusieurs
          véhicules, ceux du fichier sont seulement ajoutés s'ils n'existent pas, sans jamais modifier ni supprimer
          l'existant (les différences sont signalées après l'import).
        </p>
      }
      <div class="actions">
        <input type="file" accept=".xlsx" (change)="choisir($event)" />
        <button class="primary" [disabled]="!fichier() || enCours()" (click)="importer()">
          {{ enCours() ? 'Import…' : 'Importer' }}
        </button>
      </div>
      @if (resultat(); as r) {
        <div class="alert success" style="margin-top: 14px">
          {{ r.recharges }} recharges, {{ r.tarifs }} tarifs {{ plusieursVehicules() ? 'ajoutés' : 'importés' }} et {{ r.releves }} relevés importés.
        </div>
        @for (a of r.avertissements; track a) {
          <div class="muted">⚠ {{ a }}</div>
        }
      }
    </div>
  `,
})
export class ParametresComponent {
  private api = inject(ApiService);
  vehicules = inject(VehiculeService);

  edition = signal<Vehicule | null>(null);
  erreur = signal<string | null>(null);
  message = signal<string | null>(null);
  fichier = signal<File | null>(null);
  enCours = signal(false);
  exportEnCours = signal(false);
  resultat = signal<ImportResult | null>(null);

  /** « Dacia Spring » → « dacia-spring » : même règle que le serveur pour le nom du fichier exporté. */
  private nomDeFichier(): string {
    const simple = (this.vehicules.courant()?.nom ?? '')
      .normalize('NFD')
      .replace(/\p{M}/gu, '')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '');
    return simple || 'zoe';
  }

  plusieursVehicules(): boolean {
    return this.vehicules.vehicules().length > 1;
  }

  ajouter(): void {
    this.message.set(null);
    this.edition.set({
      nom: '',
      vin: null,
      contratDebut: new Date().toISOString().slice(0, 10),
      contratDureeAns: null,
      contratKm: null,
      kmDebut: 0,
      penaliteParKm: null,
      consoEssenceL100: 5,
    });
  }

  modifier(v: Vehicule): void {
    this.message.set(null);
    this.edition.set({ ...v });
  }

  async enregistrer(): Promise<void> {
    const v = this.edition();
    if (!v) return;
    // Pas de forfait kilométrique : pas de pénalité (le serveur la refuserait)
    if (v.contratKm == null || v.contratDureeAns == null) v.penaliteParKm = null;
    try {
      await firstValueFrom(v.id != null ? this.vehicules.modifier(v.id, v) : this.vehicules.creer(v));
      // Le véhicule affiché ne change pas (le nouveau est dans le sélecteur) : l'écran garde son message
      await this.vehicules.rafraichir();
      this.edition.set(null);
      this.erreur.set(null);
      this.message.set(v.id != null ? 'Véhicule enregistré.' : 'Véhicule ajouté.');
    } catch (e) {
      this.erreur.set(messageErreur(e));
    }
  }

  exporter(): void {
    this.exportEnCours.set(true);
    this.api.exporter().subscribe({
      next: (blob) => {
        this.exportEnCours.set(false);
        this.erreur.set(null);
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${this.nomDeFichier()}-${new Date().toISOString().slice(0, 10)}.xlsx`;
        a.click();
        URL.revokeObjectURL(url);
      },
      error: (e) => {
        this.exportEnCours.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }

  choisir(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    this.fichier.set(input.files?.[0] ?? null);
  }

  importer(): void {
    const f = this.fichier();
    const nom = this.vehicules.courant()?.nom ?? 'ce véhicule';
    if (!f || !confirm(`Remplacer les recharges, relevés et paramètres de ${nom} par le contenu du fichier ?`)) return;
    this.enCours.set(true);
    this.resultat.set(null);
    this.api.importer(f).subscribe({
      next: async (r) => {
        this.enCours.set(false);
        this.erreur.set(null);
        this.resultat.set(r);
        await this.vehicules.rafraichir(); // le contrat du véhicule a pu changer
      },
      error: (e) => {
        this.enCours.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
