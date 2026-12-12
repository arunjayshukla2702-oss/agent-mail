import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { AnalyticsOverview, CategoryCount } from '../../core/models/ticket';

/** Live KPI dashboard (§19.1 /analytics). */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-5 overflow-y-auto h-full">
      <div class="flex items-center justify-between">
        <h2 class="heading">Dashboard</h2>
        <button class="link text-xs" (click)="load()">refresh</button>
      </div>

      <div class="grid grid-cols-2 md:grid-cols-5 gap-4">
        <div class="card p-4">
          <div class="text-xs muted">Total tickets</div>
          <div class="text-3xl font-semibold mt-1">{{ overview()?.totalTickets ?? 0 }}</div>
        </div>
        <div class="card p-4">
          <div class="text-xs muted">Resolved</div>
          <div class="text-3xl font-semibold mt-1" style="color:var(--success);">{{ resolved() }}</div>
        </div>
        <div class="card p-4">
          <div class="text-xs muted">LLM generations</div>
          <div class="text-3xl font-semibold mt-1">{{ overview()?.totalGenerations ?? 0 }}</div>
        </div>
        <div class="card p-4">
          <div class="text-xs muted">LLM cost (₹)</div>
          <div class="text-3xl font-semibold mt-1">{{ overview()?.totalCostInr ?? 0 }}</div>
        </div>
        <div class="card p-4" style="border-color:var(--primary);">
          <div class="text-xs muted">RAG knowledge</div>
          <div class="text-3xl font-semibold mt-1" style="color:var(--primary);">
            {{ overview()?.knowledgeChunks ?? 0 }}
          </div>
          <div class="text-[11px] muted mt-0.5">
            {{ overview()?.knowledgeFromTickets ?? 0 }} learned from resolved tickets
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div class="card p-4">
          <div class="label mb-3">Tickets by status</div>
          <div class="space-y-2">
            @for (row of statusRows(); track row.key) {
              <div>
                <div class="flex justify-between text-xs mb-1">
                  <span>{{ row.key | formatEnum }}</span><span class="muted">{{ row.value }}</span>
                </div>
                <div class="h-2 rounded-full overflow-hidden" style="background:var(--hover);">
                  <div class="h-full" style="background:var(--primary);" [style.width.%]="row.pct"></div>
                </div>
              </div>
            }
          </div>
        </div>

        <div class="card p-4 overflow-x-auto">
          <div class="label mb-3">Tickets by category</div>
          <table class="table-base">
            <thead><tr><th>Category</th><th class="text-right">Count</th></tr></thead>
            <tbody>
              @for (c of categories(); track c.category) {
                <tr><td>{{ c.category | formatEnum }}</td><td class="text-right mono">{{ c.count }}</td></tr>
              } @empty {
                <tr><td colspan="2" class="muted">No data yet.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  readonly overview = signal<AnalyticsOverview | null>(null);
  readonly categories = signal<CategoryCount[]>([]);

  readonly resolved = computed(() => this.overview()?.byStatus?.['RESOLVED'] ?? 0);
  readonly statusRows = computed(() => {
    const by = this.overview()?.byStatus ?? {};
    const max = Math.max(1, ...Object.values(by));
    return Object.entries(by)
      .filter(([, v]) => v > 0)
      .map(([key, value]) => ({ key, value, pct: (value / max) * 100 }));
  });

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.overview().subscribe((o) => this.overview.set(o));
    this.api.byCategory().subscribe((c) => this.categories.set(c));
  }
}
