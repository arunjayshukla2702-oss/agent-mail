import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { ToastService } from '../../shared/toast.service';
import { AuthService } from '../../core/auth/auth.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { MailView, MailboxCounts, PumpStats } from '../../core/models/ticket';

/**
 * Dummy Outlook shared mailbox (support.cards@pnb.bank) — the demo's front door.
 * Harness operations (seed / process / clear) are ADMIN-only; every role can
 * observe the inbox and what the platform sent.
 */
@Component({
  selector: 'app-mailbox',
  standalone: true,
  imports: [CommonModule, FormsModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex flex-wrap items-center gap-3">
        <div>
          <h2 class="heading">Mailbox · support.cards&#64;pnb.bank</h2>
          <p class="text-xs muted mt-0.5">
            Polled every 15s + full reconciliation sweep every 2h (reliability batch pull).
          </p>
        </div>
        @if (isAdmin()) {
          <div class="ml-auto flex flex-wrap gap-2">
            <button class="btn btn-primary" (click)="seed(100)">Generate 100 customer mails</button>
            <button class="btn btn-success" (click)="pump()">Process all now</button>
            <button class="btn btn-ghost" (click)="refresh()">Refresh</button>
            <button class="btn btn-ghost" (click)="clear()">Clear</button>
          </div>
        } @else {
          <button class="btn btn-ghost ml-auto" (click)="refresh()">Refresh</button>
        }
      </div>

      <div class="grid grid-cols-3 gap-4 max-w-xl">
        <div class="card p-3 text-center">
          <div class="text-2xl font-semibold">{{ counts()?.inbox ?? 0 }}</div>
          <div class="text-xs muted">inbox</div>
        </div>
        <div class="card p-3 text-center">
          <div class="text-2xl font-semibold" style="color:var(--warn);">{{ counts()?.unread ?? 0 }}</div>
          <div class="text-xs muted">unread</div>
        </div>
        <div class="card p-3 text-center">
          <div class="text-2xl font-semibold" style="color:var(--success);">{{ counts()?.sent ?? 0 }}</div>
          <div class="text-xs muted">sent by platform</div>
        </div>
      </div>

      @if (stats(); as s) {
        <div class="card p-4">
          <div class="label mb-2">Last processing run</div>
          <div class="flex flex-wrap gap-2">
            <span class="pill">processed: {{ s.processed }}</span>
            <span class="pill pill-success">auto-sent: {{ s.autoSent }}</span>
            <span class="pill pill-primary">human queue: {{ s.humanQueue }}</span>
            <span class="pill pill-accent">2-eye queue: {{ s.twoEyeQueue }}</span>
            <span class="pill pill-warn">duplicates caught: {{ s.duplicatesCaught }}</span>
            <span class="pill" [class.pill-warn]="s.failedForRetry > 0">retrying: {{ s.failedForRetry }}</span>
            <span class="pill">appends: {{ s.threadAppends }}</span>
            <span class="pill" [ngClass]="(s.classificationAccuracy ?? 0) >= 80 ? 'pill-success' : 'pill-warn'">
              accuracy: {{ s.classificationAccuracy ?? '—' }}%
              ({{ s.classificationCorrect }}/{{ s.classificationScored }})
            </span>
          </div>
        </div>
      }

      <div class="grid grid-cols-1 xl:grid-cols-2 gap-4">
        <div class="card p-4">
          <div class="flex items-center justify-between mb-2">
            <div class="label">Inbox ({{ inboxTotal() }})</div>
          </div>
          <!-- Filter bar -->
          <div class="grid grid-cols-2 md:grid-cols-4 gap-2 mb-3">
            <div>
              <label class="label">Status</label>
              <select class="input mt-1" [(ngModel)]="inFilter.read" (change)="loadInbox()">
                <option value="">All</option><option value="unread">Unread</option><option value="read">Read</option>
              </select>
            </div>
            <div>
              <label class="label">Category</label>
              <select class="input mt-1" [(ngModel)]="inFilter.category" (change)="loadInbox()">
                <option value="">All</option>
                @for (c of facets()['categories'] || []; track c) { <option [value]="c">{{ c | formatEnum }}</option> }
              </select>
            </div>
            <div>
              <label class="label">Sort</label>
              <select class="input mt-1" [(ngModel)]="inFilter.sort" (change)="loadInbox()">
                <option value="newest">Newest</option><option value="oldest">Oldest</option>
              </select>
            </div>
            <div>
              <label class="label">Search</label>
              <input class="input mt-1" [(ngModel)]="inFilter.q" (keyup.enter)="loadInbox()" placeholder="Sender, subject…"/>
            </div>
          </div>
          <div class="space-y-2 max-h-[46vh] overflow-y-auto pr-1">
            @for (m of inbox(); track m.id) {
              <div class="rounded-xl border p-3" style="border-color:var(--line);" [class.opacity-50]="m.read">
                <div class="flex items-center gap-2 text-xs">
                  <span class="h-2 w-2 rounded-full"
                        [style.background]="m.read ? 'var(--line)' : 'var(--warn)'"></span>
                  <span class="font-semibold">{{ m.fromName }}</span>
                  <span class="muted">{{ m.from }}</span>
                  @if (m.intendedCategory) { <span class="pill ml-auto">{{ m.intendedCategory | formatEnum }}</span> }
                </div>
                <div class="text-sm font-medium mt-1">{{ m.subject }}</div>
                <div class="text-xs muted mt-0.5">{{ m.preview }}</div>
              </div>
            } @empty {
              <div class="text-sm muted">Empty — an admin can generate customer mails.</div>
            }
          </div>
        </div>

        <div class="card p-4">
          <div class="label mb-2">Sent by platform ({{ sent().length }}) — acks, auto-sends &amp; approved replies</div>
          <div class="space-y-2 max-h-[52vh] overflow-y-auto pr-1">
            @for (m of sent(); track m.id) {
              <div class="rounded-xl border p-3" style="border-color:var(--success);">
                <div class="text-xs" style="color:var(--success);">→ {{ m.to }}</div>
                <div class="text-sm font-medium mt-1">{{ m.subject }}</div>
                <div class="text-xs muted mt-0.5 whitespace-pre-wrap">{{ m.preview }}</div>
              </div>
            } @empty {
              <div class="text-sm muted">Nothing sent yet.</div>
            }
          </div>
        </div>
      </div>
    </div>
  `
})
export class MailboxComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthService);

  readonly counts = signal<MailboxCounts | null>(null);
  readonly inbox = signal<MailView[]>([]);
  readonly sent = signal<MailView[]>([]);
  readonly inboxTotal = signal(0);
  readonly stats = signal<PumpStats | null>(null);
  readonly facets = signal<Record<string, string[]>>({});
  readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));

  inFilter: { read: string; category: string; sort: string; q: string; size: number } =
    { read: '', category: '', sort: 'newest', q: '', size: 100 };

  ngOnInit(): void {
    this.api.mailboxFacets().subscribe((f) => this.facets.set(f));
    this.refresh();
  }

  refresh(): void {
    this.api.mailboxCounts().subscribe((c) => this.counts.set(c));
    this.loadInbox();
    this.api.mailboxSent({ size: 100 }).subscribe((m) => this.sent.set(m.content));
  }

  loadInbox(): void {
    this.api.mailboxInbox(this.inFilter).subscribe((m) => {
      this.inbox.set(m.content);
      this.inboxTotal.set(m.total);
    });
  }

  seed(count: number): void {
    this.api.mailboxSeed(count).subscribe((r) => {
      this.toast.show(`Seeded ${r.seeded} customer mails`, 'success');
      this.refresh();
    });
  }

  pump(): void {
    this.toast.show('Processing mailbox through the AI pipeline…', 'info');
    this.api.mailboxPump().subscribe((s) => {
      this.stats.set(s);
      this.toast.show(`Processed ${s.processed} — ${s.autoSent} auto-sent, ${s.humanQueue} to humans`, 'success');
      this.refresh();
    });
  }

  clear(): void {
    this.api.mailboxClear().subscribe(() => {
      this.stats.set(null);
      this.toast.show('Mailbox cleared', 'warn');
      this.refresh();
    });
  }
}
