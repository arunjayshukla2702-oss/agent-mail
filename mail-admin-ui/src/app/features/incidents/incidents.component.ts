import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { Incident } from '../../core/models/ticket';

/** Open incidents (§15): hallucination / PII-leak / wrong-send / SLA-breach watchlist. */
@Component({
  selector: 'app-incidents',
  standalone: true,
  imports: [CommonModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex items-center justify-between">
        <div>
          <h2 class="heading">Incidents</h2>
          <p class="text-xs muted mt-0.5">Open safety events — the target state of this screen is empty.</p>
        </div>
        <button class="link text-xs" (click)="load()">refresh</button>
      </div>

      @if (incidents().length === 0) {
        <div class="card p-8 text-center">
          <div class="text-3xl mb-2">✅</div>
          <div class="font-semibold">No open incidents</div>
          <div class="text-xs muted mt-1">No hallucinations, PII leaks, wrong sends or SLA breaches on record.</div>
        </div>
      } @else {
        <div class="card p-4 overflow-x-auto">
          <table class="table-base">
            <thead><tr><th>Type</th><th>Severity</th><th>Detected</th><th>By</th><th>Description</th></tr></thead>
            <tbody>
              @for (i of incidents(); track i.id) {
                <tr>
                  <td class="mono text-xs">{{ i.type | formatEnum }}</td>
                  <td><span class="pill" [ngClass]="sevClass(i.severity)">{{ i.severity | formatEnum }}</span></td>
                  <td class="text-xs muted">{{ i.detectedAt | date:'MMM d, HH:mm' }}</td>
                  <td class="text-xs">{{ i.detectedBy | formatEnum }}</td>
                  <td class="text-xs">{{ i.description }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `
})
export class IncidentsComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  readonly incidents = signal<Incident[]>([]);

  ngOnInit(): void { this.load(); }
  load(): void { this.api.incidents().subscribe((i) => this.incidents.set(i)); }

  sevClass(severity: string): string {
    switch (severity) {
      case 'critical': case 'high': return 'pill-accent';
      case 'medium': return 'pill-warn';
      default: return '';
    }
  }
}
