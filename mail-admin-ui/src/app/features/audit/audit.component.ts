import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { AuditEntry, AuditFilters } from '../../core/models/ticket';

/** Append-only WORM audit trail (§16.2) — filterable + paginated (ADMIN/COMPLIANCE/AUDITOR). */
@Component({
  selector: 'app-audit',
  standalone: true,
  imports: [CommonModule, FormsModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex items-center justify-between">
        <div>
          <h2 class="heading">Audit Trail</h2>
          <p class="text-xs muted mt-0.5">Append-only (WORM, DB-enforced). 7-year retention.</p>
        </div>
        <span class="pill">{{ total() }} entries</span>
      </div>

      <!-- Filter bar -->
      <div class="card p-3 grid grid-cols-1 md:grid-cols-6 gap-2 items-end">
        <div>
          <label class="label">Actor type</label>
          <select class="input" [(ngModel)]="filters.actorType" (change)="apply()">
            <option value="">All</option>
            @for (a of facets()['actorTypes'] || []; track a) { <option [value]="a">{{ a | formatEnum }}</option> }
          </select>
        </div>
        <div>
          <label class="label">Action</label>
          <select class="input" [(ngModel)]="filters.action" (change)="apply()">
            <option value="">All</option>
            @for (a of facets()['actions'] || []; track a) { <option [value]="a">{{ a | formatEnum }}</option> }
          </select>
        </div>
        <div>
          <label class="label">Resource</label>
          <select class="input" [(ngModel)]="filters.resourceType" (change)="apply()">
            <option value="">All</option>
            @for (a of facets()['resourceTypes'] || []; track a) { <option [value]="a">{{ a | formatEnum }}</option> }
          </select>
        </div>
        <div>
          <label class="label">From</label>
          <input type="date" class="input" [(ngModel)]="fromDate" (change)="apply()"/>
        </div>
        <div>
          <label class="label">To</label>
          <input type="date" class="input" [(ngModel)]="toDate" (change)="apply()"/>
        </div>
        <div class="flex gap-2">
          <input class="input" [(ngModel)]="filters.q" (keyup.enter)="apply()" placeholder="search…"/>
          <button class="btn btn-ghost" (click)="reset()">Clear</button>
        </div>
      </div>

      <div class="card p-4 overflow-x-auto">
        <table class="table-base">
          <thead><tr><th>When</th><th>Actor</th><th>Action</th><th>Resource</th><th>Details</th></tr></thead>
          <tbody>
            @for (a of entries(); track a.id) {
              <tr>
                <td class="text-xs muted whitespace-nowrap">{{ a.occurredAt | date:'MMM d, HH:mm:ss' }}</td>
                <td><span class="pill" [ngClass]="actorClass(a.actorType)">{{ a.actorType | formatEnum }}</span></td>
                <td class="mono text-xs">{{ a.action | formatEnum }}</td>
                <td class="text-xs muted">{{ a.resourceType | formatEnum }}<span *ngIf="a.resourceId" class="mono"> · {{ shortId(a.resourceId) }}</span></td>
                <td class="text-xs muted max-w-[420px] truncate" [title]="a.details || ''">{{ pretty(a.details) }}</td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="muted">No audit entries match these filters.</td></tr>
            }
          </tbody>
        </table>

        <!-- Pagination -->
        <div class="flex items-center justify-between mt-3 text-xs">
          <span class="muted">Page {{ (filters.page ?? 0) + 1 }} of {{ totalPages() }}</span>
          <div class="flex gap-2">
            <button class="btn btn-ghost text-xs" [disabled]="(filters.page ?? 0) <= 0" (click)="go(-1)">Prev</button>
            <button class="btn btn-ghost text-xs" [disabled]="(filters.page ?? 0) + 1 >= totalPages()" (click)="go(1)">Next</button>
          </div>
        </div>
      </div>
    </div>
  `
})
export class AuditComponent implements OnInit {
  private readonly api = inject(TicketApiService);

  readonly entries = signal<AuditEntry[]>([]);
  readonly facets = signal<Record<string, string[]>>({});
  readonly total = signal(0);
  readonly totalPages = signal(1);

  filters: AuditFilters = { page: 0, size: 25 };
  fromDate = '';
  toDate = '';

  ngOnInit(): void {
    this.api.auditFacets().subscribe((f) => this.facets.set(f));
    this.load();
  }

  apply(): void {
    this.filters.page = 0;
    this.filters.from = this.fromDate ? new Date(this.fromDate).toISOString() : undefined;
    this.filters.to = this.toDate ? new Date(this.toDate + 'T23:59:59').toISOString() : undefined;
    this.load();
  }

  reset(): void {
    this.filters = { page: 0, size: 25 };
    this.fromDate = '';
    this.toDate = '';
    this.load();
  }

  go(delta: number): void {
    this.filters.page = Math.max(0, (this.filters.page ?? 0) + delta);
    this.load();
  }

  load(): void {
    this.api.audit(this.filters).subscribe((p) => {
      this.entries.set(p.content);
      this.total.set(p.total);
      this.totalPages.set(p.totalPages);
    });
  }

  shortId(id: string): string {
    return id.length > 10 ? id.slice(0, 8) + '…' : id;
  }
  pretty(details: string | null): string {
    if (!details) { return ''; }
    try {
      const o = JSON.parse(details);
      return Object.entries(o).map(([k, v]) => `${k}=${v}`).join('  ·  ');
    } catch {
      return details;
    }
  }
  actorClass(type: string | null): string {
    switch (type) {
      case 'ai': return 'pill-primary';
      case 'user': return 'pill-success';
      default: return '';
    }
  }
}
