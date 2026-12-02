import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ApiService, messageErreur } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { SourceSynchro, StatutSynchro } from '../core/models';

/** Date de la dernière récupération automatique d'une source, avec un bouton pour la forcer. */
@Component({
  selector: 'app-synchro',
  imports: [DatePipe],
  template: `
    @if (statut(); as s) {
      @if (s.actif) {
        <div class="synchro">
          <span class="muted">
            @if (s.derniereExecution) {
              Dernière mise à jour : {{ s.derniereExecution | date: 'dd/MM/yyyy HH:mm' }}
            } @else {
              Jamais mis à jour
            }
          </span>
          @if (auth.peutSaisir()) {
            <button type="button" (click)="forcer()" [disabled]="enCours()">
              {{ enCours() ? 'Actualisation…' : '↻ Actualiser' }}
            </button>
          }
        </div>
        @if (erreur()) {
          <div class="alert error">{{ erreur() }}</div>
        } @else if (s.message && s.derniereExecution) {
          <div class="synchro-message" [class.echec]="s.succes === false">{{ s.message }}</div>
        }
      }
    }
  `,
  styles: `
    .synchro { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; font-size: 13px; margin-bottom: 4px; }
    .synchro-message { font-size: 12px; color: var(--muted); margin-bottom: 12px; }
    .synchro-message.echec { color: var(--danger); }
    :host { display: block; margin-bottom: 12px; }
  `,
})
export class SynchroComponent implements OnInit {
  private api = inject(ApiService);
  auth = inject(AuthService);

  source = input.required<SourceSynchro>();
  /** Émis après une récupération forcée, pour que l'écran recharge ses données */
  misAJour = output<void>();

  statut = signal<StatutSynchro | null>(null);
  enCours = signal(false);
  erreur = signal<string | null>(null);

  ngOnInit(): void {
    this.api.statutSynchro(this.source()).subscribe({
      next: (s) => this.statut.set(s),
      error: () => this.statut.set(null),
    });
  }

  forcer(): void {
    this.enCours.set(true);
    this.erreur.set(null);
    this.api.forcerSynchro(this.source()).subscribe({
      next: (s) => {
        this.statut.set(s);
        this.enCours.set(false);
        this.misAJour.emit();
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.enCours.set(false);
      },
    });
  }
}
