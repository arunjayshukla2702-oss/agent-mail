import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { ToastService } from '../../shared/toast.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { ModeConfig, Readiness } from '../../core/models/ticket';

/** Operation-mode automation console (§11A) — ADMIN/COMPLIANCE/TECH screen. */
@Component({
  selector: 'app-automation',
  standalone: true,
  imports: [CommonModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-5 overflow-y-auto h-full">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 class="heading">Automation (Operation Mode)</h2>
          <p class="text-xs muted mt-0.5">
            Manual → Semi-Auto → Auto per category. Fraud / Legal / Complaint are ceiling-locked to Manual.
          </p>
        </div>
        <button class="btn btn-ghost text-xs" (click)="runSelfLearning()">Run self-learning cycle</button>
      </div>

      <div class="card p-4 overflow-x-auto">
        <table class="table-base">
          <thead>
            <tr><th>Category</th><th>Current mode</th><th>Set</th><th>Readiness</th></tr>
          </thead>
          <tbody>
            @for (m of modes(); track m.categoryCode) {
              <tr>
                <td class="pr-2">{{ m.categoryCode | formatEnum }}</td>
                <td>
                  <span class="pill" [ngClass]="modeClass(m.mode)">{{ m.mode | formatEnum }}</span>
                  @if (m.shadowUntil) { <span class="pill pill-warn ml-1">Shadow</span> }
                </td>
                <td>
                  <div class="flex flex-wrap gap-2">
                    <button class="btn btn-ghost text-xs" (click)="setMode(m, 'MANUAL')">{{ 'MANUAL' | formatEnum }}</button>
                    <button class="btn btn-ghost text-xs" (click)="promote(m, 'SEMI_AUTO')">{{ 'SEMI_AUTO' | formatEnum }}</button>
                    <button class="btn btn-ghost text-xs" (click)="promote(m, 'AUTO')">{{ 'AUTO' | formatEnum }}</button>
                  </div>
                </td>
                <td>
                  <button class="link text-xs" (click)="checkReadiness(m.categoryCode)">check</button>
                  @if (readiness()[m.categoryCode]; as r) {
                    <span class="ml-2 text-xs"
                          [style.color]="r.eligibleForPromotion ? 'var(--success)' : 'var(--warn)'">
                      {{ r.eligibleForPromotion ? 'eligible' : 'not eligible' }}
                      · inc {{ r.hallucinationIncidents + r.wrongSendIncidents + r.piiLeakIncidents }}
                    </span>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="4" class="muted">Loading…</td></tr>
            }
          </tbody>
        </table>
      </div>

      <div class="card p-4 text-xs muted leading-relaxed">
        <strong style="color:var(--ink);">How it works:</strong> in Semi-Auto/Auto the pipeline auto-sends when
        confidence ≥ the category threshold and no safety net fires (§11A.7); otherwise a human reviews.
        Promotion starts a 7-day shadow run and is written to the append-only mode history.
      </div>
    </div>
  `
})
export class AutomationComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly toast = inject(ToastService);

  readonly modes = signal<ModeConfig[]>([]);
  readonly readiness = signal<Record<string, Readiness>>({});

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.modes().subscribe((m) => this.modes.set(m.sort((a, b) => a.categoryCode.localeCompare(b.categoryCode))));
  }

  setMode(m: ModeConfig, mode: string): void {
    this.api.setMode(m.categoryCode, mode).subscribe({
      next: () => { this.toast.show(`${m.categoryCode} → ${mode}`, 'success'); this.load(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  promote(m: ModeConfig, mode: string): void {
    this.api.promote(m.categoryCode, mode, 'promoted from console').subscribe({
      next: () => { this.toast.show(`${m.categoryCode} promoted to ${mode} (shadow)`, 'success'); this.load(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  checkReadiness(category: string): void {
    this.api.readiness(category).subscribe((r) => this.readiness.update((map) => ({ ...map, [category]: r })));
  }

  runSelfLearning(): void {
    this.api.runSelfLearning().subscribe({
      next: (r) => this.toast.show(`Promoted ${r.promoted} training example(s)`, 'success'),
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  modeClass(mode: string): string {
    switch (mode) {
      case 'AUTO': return 'pill-success';
      case 'SEMI_AUTO': return 'pill-primary';
      default: return '';
    }
  }

  private err(e: unknown): string {
    return (e as { error?: { detail?: string } })?.error?.detail ?? 'Not permitted for your role';
  }
}
