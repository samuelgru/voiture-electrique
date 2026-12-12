import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, messageErreur } from '../../core/api.service';
import { ImportResult, Parametres } from '../../core/models';

@Component({
  selector: 'app-parametres',
  imports: [FormsModule],
  template: `
    <h1>Paramètres</h1>

    @if (erreur()) {
      <div class="alert error">{{ erreur() }}</div>
    }
    @if (message()) {
      <div class="alert success">{{ message() }}</div>
    }

    @if (params(); as p) {
      <form class="card" (ngSubmit)="enregistrer()">
        <h2>Suivi, contrat &amp; comparaison essence</h2>
        <p class="muted">
          Le contrat est facultatif (véhicule acheté, par exemple) : sans durée ni kilométrage de contrat, seuls
          le suivi kilométrique, les coûts et la comparaison avec l'essence sont calculés. Le kilométrage et la
          durée vont ensemble, et la pénalité n'a de sens qu'avec eux.
        </p>
        <div class="form-grid">
          <label>Début du suivi / du contrat <input type="date" name="debut" [(ngModel)]="p.contratDebut" required /></label>
          <label>Compteur au début <input type="number" name="kmDebut" [(ngModel)]="p.kmDebut" min="0" required /></label>
          <label>Durée du contrat (ans, facultatif) <input type="number" name="duree" [(ngModel)]="p.contratDureeAns" min="1" /></label>
          <label>Kilométrage du contrat (facultatif) <input type="number" name="km" [(ngModel)]="p.contratKm" min="1" /></label>
          <label>
            Pénalité (€/km en trop)
            <input type="number" name="pen" [(ngModel)]="p.penaliteParKm" step="0.0001" min="0"
                   [disabled]="p.contratKm == null || p.contratDureeAns == null" />
          </label>
          <label>Conso essence (L/100 km) <input type="number" name="conso" [(ngModel)]="p.consoEssenceL100" step="0.1" min="0" /></label>
        </div>
        <div class="actions" style="margin-top: 14px">
          <button type="submit" class="primary">Enregistrer</button>
        </div>
      </form>
    }

    <div class="card">
      <h2>Export Excel</h2>
      <p class="muted">
        Télécharge toutes les données (recharges, tarifs, relevés, paramètres) dans un fichier Excel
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
        Importe un fichier Excel (onglets « Zoe », « Prix Electricité » et « Synthèse ») : le classeur
        <code>electricite.xlsx</code> ou un fichier exporté ci-dessus.
        <strong>Toutes les recharges, tarifs et relevés existants sont remplacés.</strong>
      </p>
      <div class="actions">
        <input type="file" accept=".xlsx" (change)="choisir($event)" />
        <button class="primary" [disabled]="!fichier() || enCours()" (click)="importer()">
          {{ enCours() ? 'Import…' : 'Importer' }}
        </button>
      </div>
      @if (resultat(); as r) {
        <div class="alert success" style="margin-top: 14px">
          {{ r.recharges }} recharges, {{ r.tarifs }} tarifs et {{ r.releves }} relevés importés.
        </div>
        @for (a of r.avertissements; track a) {
          <div class="muted">⚠ {{ a }}</div>
        }
      }
    </div>
  `,
})
export class ParametresComponent implements OnInit {
  private api = inject(ApiService);

  params = signal<Parametres | null>(null);
  erreur = signal<string | null>(null);
  message = signal<string | null>(null);
  fichier = signal<File | null>(null);
  enCours = signal(false);
  exportEnCours = signal(false);
  resultat = signal<ImportResult | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.api.parametres().subscribe({
      next: (p) => this.params.set(p),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }

  enregistrer(): void {
    const p = this.params();
    if (!p) return;
    // Pas de forfait kilométrique : pas de pénalité (le serveur la refuserait)
    if (p.contratKm == null || p.contratDureeAns == null) p.penaliteParKm = null;
    this.api.enregistrerParametres(p).subscribe({
      next: (r) => {
        this.params.set(r);
        this.erreur.set(null);
        this.message.set('Paramètres enregistrés.');
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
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
        a.download = `zoe-${new Date().toISOString().slice(0, 10)}.xlsx`;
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
    if (!f || !confirm('Remplacer toutes les données par le contenu du fichier ?')) return;
    this.enCours.set(true);
    this.resultat.set(null);
    this.api.importer(f).subscribe({
      next: (r) => {
        this.enCours.set(false);
        this.erreur.set(null);
        this.resultat.set(r);
        this.charger();
      },
      error: (e) => {
        this.enCours.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
