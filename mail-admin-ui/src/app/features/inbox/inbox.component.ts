import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { RealtimeService } from '../../core/realtime/realtime.service';
import { ToastService } from '../../shared/toast.service';
import { AuthService } from '../../core/auth/auth.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { Ticket, TicketFilters, TicketMessage } from '../../core/models/ticket';

/**
 * Agent workbench (§10.3): ticket list + AI analysis + conversation + action bar.
 * Manual replies compose inline (no browser prompts); approver actions are gated
 * by role on the backend and surfaced as toasts here.
 */
@Component({
  selector: 'app-inbox',
  standalone: true,
  imports: [CommonModule, FormsModule, FormatEnumPipe],
  template: `
    <div class="grid grid-cols-1 lg:grid-cols-[340px_1fr] h-full">
      <!-- Ticket list -->
      <aside class="border-r overflow-y-auto p-4 space-y-3" style="border-color:var(--line);">
        <div class="flex items-center justify-between px-1">
          <span class="label">Tickets ({{ total() }})</span>
          <button class="link text-xs" (click)="toggleFilters()">{{ showFilters() ? 'hide' : 'filters' }}</button>
        </div>

        <!-- Filter bar -->
        @if (showFilters()) {
          <div class="space-y-3 card p-3">
            <div>
              <label class="label">Search</label>
              <input class="input mt-1" [(ngModel)]="filters.q" (keyup.enter)="apply()" placeholder="Ticket #, customer, category"/>
            </div>
            <div class="grid grid-cols-2 gap-2">
              <div>
                <label class="label">Status</label>
                <select class="input mt-1" [(ngModel)]="filters.status" (change)="apply()">
                  <option value="">All</option>
                  @for (s of facets()['statuses'] || []; track s) { <option [value]="s">{{ s | formatEnum }}</option> }
                </select>
              </div>
              <div>
                <label class="label">Priority</label>
                <select class="input mt-1" [(ngModel)]="filters.priority" (change)="apply()">
                  <option value="">All</option>
                  @for (p of facets()['priorities'] || []; track p) { <option [value]="p">{{ p | formatEnum }}</option> }
                </select>
              </div>
              <div>
                <label class="label">Category</label>
                <select class="input mt-1" [(ngModel)]="filters.category" (change)="apply()">
                  <option value="">All</option>
                  @for (c of categories(); track c) { <option [value]="c">{{ c | formatEnum }}</option> }
                </select>
              </div>
              <div>
                <label class="label">Mode</label>
                <select class="input mt-1" [(ngModel)]="filters.mode" (change)="apply()">
                  <option value="">All</option>
                  @for (m of facets()['modes'] || []; track m) { <option [value]="m">{{ m | formatEnum }}</option> }
                </select>
              </div>
              <div>
                <label class="label">Level</label>
                <select class="input mt-1" [(ngModel)]="filters.level" (change)="apply()">
                  <option value="">All</option>
                  @for (l of facets()['levels'] || []; track l) { <option [value]="l">{{ l | formatEnum }}</option> }
                </select>
              </div>
              <div>
                <label class="label">Sort</label>
                <select class="input mt-1" [(ngModel)]="filters.sort" (change)="apply()">
                  <option value="openedAt,desc">Newest</option>
                  <option value="openedAt,asc">Oldest</option>
                  <option value="slaDueAt,asc">SLA Soonest</option>
                </select>
              </div>
            </div>
            <button class="btn btn-ghost w-full text-xs" (click)="reset()">Clear filters</button>
          </div>
        }
        @for (t of tickets(); track t.id) {
          <button class="w-full text-left card p-3 transition hover:shadow-md"
                  [style.border-color]="selectedId() === t.id ? 'var(--primary)' : ''"
                  (click)="select(t)">
            <div class="flex items-center justify-between">
              <span class="mono text-xs muted">{{ t.ticketNumber }}</span>
              <span class="pill" [ngClass]="priorityClass(t.priority)">{{ t.priority | formatEnum }}</span>
            </div>
            <div class="text-sm font-semibold mt-1">{{ t.customer }}</div>
            <div class="text-xs muted mt-0.5">{{ t.category | formatEnum }} · {{ t.status | formatEnum }}</div>
          </button>
        } @empty {
          <div class="text-sm muted px-1">No tickets match these filters.</div>
        }

        @if (totalPages() > 1) {
          <div class="flex items-center justify-between text-xs pt-1">
            <span class="muted">Page {{ (filters.page ?? 0) + 1 }}/{{ totalPages() }}</span>
            <div class="flex gap-2">
              <button class="btn btn-ghost text-xs" [disabled]="(filters.page ?? 0) <= 0" (click)="go(-1)">Prev</button>
              <button class="btn btn-ghost text-xs" [disabled]="(filters.page ?? 0) + 1 >= totalPages()" (click)="go(1)">Next</button>
            </div>
          </div>
        }
      </aside>

      <!-- Detail -->
      <section class="overflow-y-auto p-5">
        @if (selected(); as t) {
          <div class="card p-4 mb-4">
            <div class="flex flex-wrap gap-2 items-center">
              <span class="mono text-sm font-semibold">{{ t.ticketNumber }}</span>
              <span class="pill">{{ t.customer }} · {{ t.customerEmailMasked }}</span>
              <span class="pill pill-primary">{{ t.category | formatEnum }}</span>
              <span class="pill" [ngClass]="priorityClass(t.priority)">{{ t.priority | formatEnum }}</span>
              <span class="pill">Mode: {{ t.operationMode | formatEnum }}</span>
              <span class="pill" [ngClass]="statusClass(t.status)">{{ t.status | formatEnum }}</span>
            </div>
          </div>

          <div class="card p-4 mb-4">
            <div class="flex items-center justify-between mb-2">
              <span class="label">AI Analysis</span>
              <span class="pill" [ngClass]="(t.confidence ?? 0) >= 0.8 ? 'pill-success' : 'pill-warn'">
                {{ t.confidence != null ? (t.confidence * 100 | number:'1.0-0') + '% confidence' : 'n/a' }}
              </span>
            </div>
            <div class="grid grid-cols-2 md:grid-cols-4 gap-y-1 text-sm">
              <div class="muted">Sentiment</div><div>{{ t.sentiment | formatEnum }}</div>
              <div class="muted">Language</div><div>{{ t.language | formatEnum }}</div>
              <div class="muted">Level</div><div>{{ t.assignedLevel | formatEnum }}</div>
              <div class="muted">Card</div><div class="mono">****{{ cardLast4(t) }}</div>
            </div>
            @if (t.confidence != null && t.confidence < 0.8) {
              <div class="mt-2 text-xs" style="color:var(--warn);">⚠ Low confidence — review carefully.</div>
            }
          </div>

          <!-- Conversation -->
          <div class="space-y-2 mb-4">
            @for (m of messages(); track m.id) {
              <div class="rounded-xl border p-3"
                   [style.border-style]="m.aiDraft ? 'dashed' : 'solid'"
                   [style.border-color]="m.aiDraft ? 'var(--primary)' : 'var(--line)'"
                   [style.background]="m.direction === 'INBOUND' ? 'var(--hover)' : 'var(--card)'">
                <div class="text-[11px] mono muted">
                  {{ m.direction | formatEnum }} · {{ m.senderType | formatEnum }}<span *ngIf="m.aiDraft"> · DRAFT (pending review)</span>
                  <span *ngIf="m.sentAt"> · sent</span>
                </div>
                <div class="whitespace-pre-wrap text-sm mt-1">{{ m.body }}</div>
              </div>
            }
          </div>

          <!-- Resolution prompt box (Semi-Tech / Tech / Admin) -->
          @if (canUseResolutionBox()) {
            <div class="card p-4 mb-4">
              <div class="label mb-2">Resolution Prompt Box</div>
              <textarea class="input mb-2 min-h-[70px]" [(ngModel)]="rootCause"
                        placeholder="Plain-English root cause — the AI reformats it into a customer reply"></textarea>
              <button class="btn btn-ghost" (click)="generateReply(t)">Generate customer reply</button>
            </div>
          }

          <!-- Manual composer (in-app, §7 of feedback) -->
          @if (composing()) {
            <div class="card p-4 mb-4" style="border-color:var(--primary);">
              <div class="label mb-2">Manual reply to {{ t.customerEmailMasked }}</div>
              <textarea class="input mb-3 min-h-[110px]" [(ngModel)]="manualBody"
                        placeholder="Write the reply that will be sent to the customer…"></textarea>
              <div class="flex gap-2">
                <button class="btn btn-primary" [disabled]="!manualBody.trim()" (click)="sendManual(t)">Send reply</button>
                <button class="btn btn-ghost" (click)="composing.set(false)">Cancel</button>
              </div>
            </div>
          }

          <!-- Action bar -->
          <div class="card p-4">
            <div class="flex flex-wrap gap-2 items-center">
              <button class="btn btn-success" [disabled]="!hasDraft()" (click)="approve(t)">Approve &amp; Send</button>
              <button class="btn btn-ghost" (click)="composing.set(true); manualBody = ''">Manual reply</button>
              <button class="btn btn-ghost" (click)="escalate(t)">Escalate</button>
              <button class="btn btn-ghost" (click)="reopen(t)">Reopen</button>
              @if (undoToken()) {
                <span class="ml-auto text-sm flex items-center gap-2" style="color:var(--warn);">
                  Sending in {{ undoLeft() }}s…
                  <button class="btn btn-accent text-xs" (click)="undo(t)">Undo</button>
                </span>
              }
            </div>
            @if (t.status === 'RESOLVED') {
              <div class="mt-3 flex flex-wrap items-center gap-2 text-sm">
                <span class="muted">CSAT:</span>
                @for (s of [1,2,3,4,5]; track s) {
                  <button class="text-lg hover:scale-110 transition" style="color:var(--warn);"
                          (click)="csat(t, s)">★</button>
                }
              </div>
            }
          </div>
        } @else {
          <div class="text-sm muted">Select a ticket to review its AI draft.</div>
        }
      </section>
    </div>
  `
})
export class InboxComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly realtime = inject(RealtimeService);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthService);

  readonly tickets = signal<Ticket[]>([]);
  readonly messages = signal<TicketMessage[]>([]);
  readonly selectedId = signal<string | null>(null);
  readonly undoToken = signal<string | null>(null);
  readonly undoLeft = signal(0);
  readonly composing = signal(false);
  readonly showFilters = signal(false);
  readonly facets = signal<Record<string, string[]>>({});
  readonly categories = signal<string[]>([]);
  readonly total = signal(0);
  readonly totalPages = signal(1);

  filters: TicketFilters = { page: 0, size: 25, sort: 'openedAt,desc' };

  readonly selected = computed(() => this.tickets().find((t) => t.id === this.selectedId()) ?? null);
  readonly hasDraft = computed(() => this.messages().some((m) => m.aiDraft));
  readonly canUseResolutionBox = computed(() => this.auth.hasAnyRole('SEMI_TECH', 'TECH', 'ADMIN'));

  rootCause = '';
  manualBody = '';

  ngOnInit(): void {
    this.api.ticketFacets().subscribe((f) => this.facets.set(f));
    this.api.byCategory().subscribe((c) => this.categories.set(c.map((x) => x.category)));
    this.refresh();
    this.realtime.connectInbox().subscribe(() => this.refresh());
  }

  toggleFilters(): void { this.showFilters.update((s) => !s); }
  apply(): void { this.filters.page = 0; this.refresh(); }
  reset(): void {
    this.filters = { page: 0, size: 25, sort: 'openedAt,desc' };
    this.refresh();
  }
  go(delta: number): void {
    this.filters.page = Math.max(0, (this.filters.page ?? 0) + delta);
    this.refresh();
  }

  refresh(): void {
    this.api.search(this.filters).subscribe((p) => {
      this.tickets.set(p.content);
      this.total.set(p.total);
      this.totalPages.set(p.totalPages);
      if (this.selectedId()) { this.loadMessages(this.selectedId()!); }
    });
  }

  select(t: Ticket): void {
    this.selectedId.set(t.id);
    this.undoToken.set(null);
    this.composing.set(false);
    this.loadMessages(t.id);
  }

  private loadMessages(id: string): void {
    this.api.messages(id).subscribe((m) => this.messages.set(m));
  }

  approve(t: Ticket): void {
    this.api.approve(t.id).subscribe({
      next: (o) => {
        this.toast.show(o.message, 'success');
        if (o.undoToken) { this.startUndo(o.undoToken); }
        this.refresh();
      },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  sendManual(t: Ticket): void {
    this.api.manual(t.id, this.manualBody.trim()).subscribe({
      next: (o) => {
        this.toast.show(o.message, 'success');
        this.composing.set(false);
        if (o.undoToken) { this.startUndo(o.undoToken); }
        this.refresh();
      },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  escalate(t: Ticket): void {
    this.api.escalate(t.id, 'manual escalation').subscribe({
      next: (o) => { this.toast.show(o.message, 'info'); this.refresh(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  reopen(t: Ticket): void {
    this.api.reopen(t.id).subscribe({
      next: () => { this.toast.show('Ticket reopened', 'info'); this.refresh(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  generateReply(t: Ticket): void {
    if (!this.rootCause.trim()) { return; }
    this.api.resolution(t.id, this.rootCause).subscribe({
      next: () => { this.toast.show('New AI draft generated', 'success'); this.rootCause = ''; this.loadMessages(t.id); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  csat(t: Ticket, score: number): void {
    this.api.csat(t.id, score, '').subscribe(() => this.toast.show(`Thanks — rated ${score}★`, 'success'));
  }

  undo(t: Ticket): void {
    const token = this.undoToken();
    if (!token) { return; }
    this.api.undo(t.id, token).subscribe((r) => {
      this.toast.show(r.undone ? 'Send cancelled' : 'Too late to undo', r.undone ? 'warn' : 'info');
      this.undoToken.set(null);
      this.refresh();
    });
  }

  private startUndo(token: string): void {
    this.undoToken.set(token);
    this.undoLeft.set(5);
    const timer = setInterval(() => {
      this.undoLeft.update((n) => n - 1);
      if (this.undoLeft() <= 0 || !this.undoToken()) {
        clearInterval(timer);
        this.undoToken.set(null);
        this.refresh();
      }
    }, 1000);
  }

  cardLast4(t: Ticket): string {
    const v = t.entities?.['card_last4'];
    return v ? String(v) : '----';
  }

  priorityClass(p: string | null): string {
    switch (p) {
      case 'CRITICAL': return 'pill-accent';
      case 'HIGH': return 'pill-warn';
      case 'MEDIUM': return 'pill-primary';
      default: return '';
    }
  }
  statusClass(s: string | null): string {
    switch (s) {
      case 'RESOLVED': return 'pill-success';
      case 'PENDING_SEND': case 'PENDING_SECOND_APPROVAL': return 'pill-warn';
      case 'ESCALATED': return 'pill-accent';
      default: return '';
    }
  }
  private err(e: unknown): string {
    return (e as { error?: { detail?: string } })?.error?.detail ?? 'Action not permitted';
  }
}
