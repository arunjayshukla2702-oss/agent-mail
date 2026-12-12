import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { ToastService } from '../../shared/toast.service';
import { AuthService } from '../../core/auth/auth.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { KnowledgeDoc } from '../../core/models/ticket';

/**
 * Governed Knowledge Base (§7.3). Curation surface for COMPLIANCE/ADMIN: add a
 * document (paste or upload PDF/txt/md), then activate/retire it. Only ACTIVE
 * documents' chunks ground customer replies. Bulk authoritative loading is a
 * pipeline (POST /knowledge/pipeline-sync) sharing the same governed core.
 */
@Component({
  selector: 'app-knowledge',
  standalone: true,
  imports: [CommonModule, FormsModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex items-center justify-between">
        <div>
          <h2 class="heading">Knowledge Base (RAG corpus)</h2>
          <p class="text-xs muted mt-0.5">
            Governed grounding for AI replies. Chunked + embedded server-side (BGE-M3).
            Retrieval uses ACTIVE documents only.
          </p>
        </div>
        <div class="flex items-center gap-2">
          <select class="input" [(ngModel)]="statusFilter" (change)="load()">
            <option value="">All</option><option value="ACTIVE">Active</option>
            <option value="DRAFT">Draft</option><option value="RETIRED">Retired</option>
          </select>
          @if (canEdit()) {
            <button class="btn btn-primary" (click)="toggleForm()">{{ showForm() ? 'Close' : 'Add document' }}</button>
          }
        </div>
      </div>

      @if (showForm() && canEdit()) {
        <div class="card p-4 space-y-3" style="border-color:var(--primary);">
          <div class="grid grid-cols-1 md:grid-cols-4 gap-2">
            <div><label class="label">Title</label><input class="input" [(ngModel)]="form.title" placeholder="PNB Card Block Policy"/></div>
            <div><label class="label">Category (optional)</label><input class="input" [(ngModel)]="form.categoryCode" placeholder="CARD_BLOCK or blank"/></div>
            <div><label class="label">Language</label><input class="input" [(ngModel)]="form.language"/></div>
            <div class="flex items-end"><label class="text-sm flex items-center gap-2"><input type="checkbox" [(ngModel)]="form.activateNow"/> activate now</label></div>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label class="label">Paste document text</label>
              <textarea class="input min-h-[160px] text-xs" [(ngModel)]="form.content"
                        placeholder="Policy / FAQ / procedure text…"></textarea>
              <button class="btn btn-success mt-2" [disabled]="!form.content?.trim()" (click)="savePasted()">Add from text</button>
            </div>
            <div>
              <label class="label">…or upload a file (.pdf / .txt / .md / .csv)</label>
              <input class="input" type="file" accept=".pdf,.txt,.md,.markdown,.csv,text/*" (change)="onFile($event)"/>
              <p class="text-xs muted mt-1">Text is extracted, chunked and embedded server-side.</p>
              <button class="btn btn-success mt-2" [disabled]="!file" (click)="saveUpload()">Upload &amp; ingest</button>
            </div>
          </div>
        </div>
      }

      <div class="card p-4 overflow-x-auto">
        <table class="table-base">
          <thead><tr><th>Title</th><th>Category</th><th>Source</th><th>Chunks</th><th>Status</th><th></th></tr></thead>
          <tbody>
            @for (d of docs(); track d.id) {
              <tr>
                <td>{{ d.title }}<span class="muted text-xs"> · {{ d.language }}</span></td>
                <td class="text-xs">{{ d.categoryCode ? (d.categoryCode | formatEnum) : 'All' }}</td>
                <td class="text-xs"><span class="pill">{{ d.source | formatEnum }}</span></td>
                <td class="mono text-xs">{{ d.chunkCount }}</td>
                <td><span class="pill" [ngClass]="statusClass(d.status)">{{ d.status | formatEnum }}</span></td>
                <td class="text-right">
                  @if (canEdit()) {
                    @if (d.status !== 'ACTIVE') {
                      <button class="link text-xs mr-3" (click)="activate(d)">Activate</button>
                    }
                    @if (d.status !== 'RETIRED') {
                      <button class="link text-xs" style="color:var(--accent);" (click)="retire(d)">Retire</button>
                    }
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="6" class="muted">No documents — add one to ground the AI, or run the pipeline sync.</td></tr>
            }
          </tbody>
        </table>
      </div>

      <div class="card p-4 text-xs muted leading-relaxed">
        <strong style="color:var(--ink);">Architecture:</strong> this UI is the <em>governed curation</em>
        surface. Authoritative bulk knowledge (policies, regulatory text) should load via the
        <span class="mono">POST /knowledge/pipeline-sync</span> ETL, which shares the same chunk→embed→version→audit
        core. Every change is RBAC-gated (COMPLIANCE/ADMIN) and written to the WORM audit log.
      </div>
    </div>
  `
})
export class KnowledgeComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthService);

  readonly docs = signal<KnowledgeDoc[]>([]);
  readonly showForm = signal(false);
  statusFilter = '';
  file: File | null = null;
  form: { title: string; categoryCode: string; language: string; content: string; activateNow: boolean } = this.blank();

  canEdit(): boolean { return this.auth.hasAnyRole('ADMIN', 'COMPLIANCE'); }

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.knowledge(this.statusFilter || undefined).subscribe((d) => this.docs.set(d));
  }

  toggleForm(): void {
    this.showForm.update((s) => !s);
    if (this.showForm()) { this.form = this.blank(); this.file = null; }
  }

  onFile(e: Event): void {
    const input = e.target as HTMLInputElement;
    this.file = input.files && input.files.length ? input.files[0] : null;
  }

  savePasted(): void {
    this.api.knowledgeCreate(this.form).subscribe({
      next: () => { this.toast.show('Document ingested', 'success'); this.showForm.set(false); this.load(); },
      error: (er) => this.toast.show(this.err(er), 'warn')
    });
  }

  saveUpload(): void {
    if (!this.file) { return; }
    this.api.knowledgeUpload(this.file, this.form).subscribe({
      next: (d) => { this.toast.show(`Ingested '${d.title}' (${d.chunkCount} chunks)`, 'success'); this.showForm.set(false); this.load(); },
      error: (er) => this.toast.show(this.err(er), 'warn')
    });
  }

  activate(d: KnowledgeDoc): void {
    this.api.knowledgeActivate(d.id).subscribe({ next: () => { this.toast.show('Activated', 'success'); this.load(); },
      error: (er) => this.toast.show(this.err(er), 'warn') });
  }

  retire(d: KnowledgeDoc): void {
    this.api.knowledgeRetire(d.id).subscribe({ next: () => { this.toast.show('Retired', 'warn'); this.load(); },
      error: (er) => this.toast.show(this.err(er), 'warn') });
  }

  statusClass(s: string): string {
    return s === 'ACTIVE' ? 'pill-success' : s === 'RETIRED' ? 'pill-accent' : 'pill-warn';
  }

  private blank() {
    return { title: '', categoryCode: '', language: 'en', content: '', activateNow: true };
  }
  private err(e: unknown): string {
    return (e as { error?: { detail?: string } })?.error?.detail ?? 'Not permitted for your role';
  }
}
