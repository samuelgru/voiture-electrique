import { Component, ElementRef, OnDestroy, OnInit, afterRenderEffect, inject, signal, viewChild } from '@angular/core';
import { CurrencyPipe, DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { Chart, registerables } from 'chart.js';
import { ApiService, messageErreur } from '../../core/api.service';
import { Consolidation } from '../../core/models';

Chart.register(...registerables);

/** Couleurs de secours au-delà des deux couleurs du thème, pour distinguer plusieurs véhicules. */
const COULEURS_SUPPLEMENTAIRES = ['#5b7db1', '#a35f8e', '#8a6d3b', '#7f8c8d', '#c0504d', '#4f9d69'];

/** Vue d'ensemble de tous les véhicules : une ligne par véhicule, un total, et le coût mensuel d'électricité. */
@Component({
  selector: 'app-consolidation',
  imports: [CurrencyPipe, DatePipe, DecimalPipe, NgClass],
  template: `
    @if (erreur()) {
      <div class="alert error">{{ erreur() }}</div>
    }

    @if (c(); as c) {
      <div class="toolbar">
        <h1>Consolidation</h1>
        <span class="muted">{{ c.vehicules.length }} véhicules · chacun compté depuis son début de suivi</span>
      </div>

      <div class="grid">
        <div class="card">
          <h2>Gain vs essence</h2>
          <div class="stat" [ngClass]="c.total.gain >= 0 ? 'positive' : 'negative'">{{ c.total.gain | currency: 'EUR' }}</div>
          <div class="stat-sub">tous véhicules confondus</div>
          <div class="kpi-list" style="margin-top: 12px">
            <span class="label">Électricité</span><span class="value">{{ c.total.coutElectricite | currency: 'EUR' }}</span>
            <span class="label">Essence (simulation)</span><span class="value">{{ c.total.coutEssence | currency: 'EUR' }}</span>
          </div>
        </div>
        <div class="card">
          <h2>Kilométrage</h2>
          <div class="stat">{{ c.total.kmParcourus | number: '1.0-0' }} km</div>
          <div class="stat-sub">parcourus depuis le début de suivi de chaque véhicule</div>
        </div>
        <div class="card">
          <h2>Consommation</h2>
          <div class="stat">{{ c.total.kwh | number: '1.0-0' }} kWh</div>
          <div class="stat-sub">{{ c.total.coutElectricite | currency: 'EUR' }} au total</div>
          <div class="kpi-list" style="margin-top: 12px">
            <span class="label">Prix aux 100 km</span><span class="value">{{ c.total.coutAu100km | currency: 'EUR' }}</span>
          </div>
        </div>
      </div>

      <div class="card">
        <h2>Par véhicule</h2>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Véhicule</th>
                <th>Suivi depuis</th>
                <th class="num">Km</th>
                <th class="num">kWh</th>
                <th class="num">Coût élec.</th>
                <th class="num">€ / 100 km</th>
                <th class="num">Coût essence</th>
                <th class="num">Gain</th>
                <th class="num">Écart contrat</th>
                <th class="num">Pénalité</th>
              </tr>
            </thead>
            <tbody>
              @for (v of c.vehicules; track v.vehiculeId) {
                <tr>
                  <td>{{ v.nom }} @if (v.contratTermine) { <span class="badge hors">contrat terminé</span> }</td>
                  <td>{{ v.debutSuivi | date: 'dd/MM/yyyy' }}</td>
                  <td class="num">{{ v.kmParcourus != null ? (v.kmParcourus | number: '1.0-0') : '—' }}</td>
                  <td class="num">{{ v.kwh | number: '1.1-1' }}</td>
                  <td class="num">{{ v.coutElectricite | currency: 'EUR' }}</td>
                  <td class="num">{{ v.coutAu100km != null ? (v.coutAu100km | currency: 'EUR') : '—' }}</td>
                  <td class="num">{{ v.coutEssence | currency: 'EUR' }}</td>
                  <td class="num" [ngClass]="v.gain >= 0 ? 'positive' : 'negative'">{{ v.gain | currency: 'EUR' }}</td>
                  <td class="num" [ngClass]="(v.ecartContrat ?? 0) > 0 ? 'negative' : 'positive'">
                    {{ v.contratDefini && v.ecartContrat != null ? (v.ecartContrat | number: '1.0-0') + ' km' : '—' }}
                  </td>
                  <td class="num">{{ v.penalite != null ? (v.penalite | currency: 'EUR') : '—' }}</td>
                </tr>
              }
            </tbody>
            <tfoot>
              <tr>
                <td>Total</td>
                <td></td>
                <td class="num">{{ c.total.kmParcourus | number: '1.0-0' }}</td>
                <td class="num">{{ c.total.kwh | number: '1.1-1' }}</td>
                <td class="num">{{ c.total.coutElectricite | currency: 'EUR' }}</td>
                <td class="num">{{ c.total.coutAu100km != null ? (c.total.coutAu100km | currency: 'EUR') : '—' }}</td>
                <td class="num">{{ c.total.coutEssence | currency: 'EUR' }}</td>
                <td class="num">{{ c.total.gain | currency: 'EUR' }}</td>
                <td></td>
                <td></td>
              </tr>
            </tfoot>
          </table>
        </div>
        <p class="muted" style="margin-top: 10px">
          L'écart au contrat et la pénalité sont propres à chaque contrat : ils ne sont pas additionnés. Le prix aux 100 km
          du total est calculé sur les kilomètres et les coûts des véhicules qui ont un relevé du compteur.
        </p>
      </div>

      <div class="card">
        <h2>Coût mensuel d'électricité par véhicule</h2>
        <div class="chart-box"><canvas #chartCout></canvas></div>
      </div>
    }
  `,
})
export class ConsolidationComponent implements OnInit, OnDestroy {
  private api = inject(ApiService);

  c = signal<Consolidation | null>(null);
  erreur = signal<string | null>(null);

  private chartCout = viewChild<ElementRef<HTMLCanvasElement>>('chartCout');
  private graphique?: Chart;

  constructor() {
    afterRenderEffect(() => {
      const c = this.c();
      const canvas = this.chartCout()?.nativeElement;
      if (c && canvas && !this.graphique) this.dessiner(c, canvas);
    });
  }

  ngOnInit(): void {
    this.api.consolidation().subscribe({
      next: (c) => this.c.set(c),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }

  ngOnDestroy(): void {
    this.graphique?.destroy();
  }

  private dessiner(c: Consolidation, canvas: HTMLCanvasElement): void {
    const style = getComputedStyle(document.documentElement);
    const couleurs = [
      style.getPropertyValue('--primary').trim(),
      style.getPropertyValue('--accent').trim(),
      ...COULEURS_SUPPLEMENTAIRES,
    ];
    Chart.defaults.color = style.getPropertyValue('--muted').trim();
    Chart.defaults.borderColor = style.getPropertyValue('--border').trim();
    this.graphique = new Chart(canvas, {
      type: 'bar',
      data: {
        labels: c.mois.map((m) => new Date(m).toLocaleDateString('fr-FR', { month: 'short', year: '2-digit' })),
        datasets: c.series.map((s, i) => ({
          label: s.nom,
          data: s.couts.map((v) => Math.round(v * 100) / 100),
          backgroundColor: couleurs[i % couleurs.length],
          borderRadius: 2,
        })),
      },
      options: {
        locale: 'fr-FR',
        maintainAspectRatio: false,
        scales: { x: { stacked: true }, y: { stacked: true, title: { display: true, text: '€' } } },
        plugins: { legend: { position: 'bottom' } },
      },
    });
  }
}
