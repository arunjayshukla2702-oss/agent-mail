import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { ToastService } from '../../shared/toast.service';
import { AuthService } from '../../core/auth/auth.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { PromptTemplateView } from '../../core/models/ticket';

/** DB-versioned, compliance-approved prompt templates (§7.5) — now editable in-UI. */
@Component({
  selector: 'app-templates',
  standalone: true,
  imports: [CommonModule, FormsModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex items-center justify-between">
        <div>
          <h2 class="heading">Prompt Templates</h2>
          <p class="text-xs muted mt-0.5">
            Create a version and activate it (one active per category). Every change is audited.
          </p>
        </div>
        @if (canEdit()) {
          <button class="btn btn-primary" (click)="toggleForm()">{{ showForm() ? 'Close' : 'New template' }}</button>
        }
      </div>

      @if (showForm() && canEdit()) {
        <div class="card p-4 space-y-2" style="border-color:var(--primary);">
          <div class="grid grid-cols-1 md:grid-cols-4 gap-2">
            <div>
              <label class="label">Category</label>
              <input class="input" [(ngModel)]="form.categoryCode" placeholder="* or CARD_BLOCK"/>
            </div>
            <div>
              <label class="label">Version</label>
              <input class="input" [(ngModel)]="form.version" placeholder="v2"/>
            </div>
            <div>
              <label class="label">Tone profile</label>
              <input class="input" [(ngModel)]="form.toneProfile" placeholder="empathetic-professional"/>
            </div>
            <div class="flex items-end gap-2">
              <label class="text-sm flex items-center gap-2">
                <input type="checkbox" [(ngModel)]="form.active"/> activate now
              </label>
            </div>
          </div>
          <div>
            <label class="label">System prompt</label>
            <textarea class="input min-h-[120px] mono text-xs" [(ngModel)]="form.systemPrompt"
                      placeholder="You are a professional PNB credit-card support agent…"></textarea>
          </div>
          <div>
            <label class="label">User template (placeholders: {{ '{{customer_message}}' }}, {{ '{{retrieved}}' }}, {{ '{{live_data}}' }})</label>
            <textarea class="input min-h-[80px] mono text-xs" [(ngModel)]="form.userTemplate"></textarea>
          </div>
          <button class="btn btn-success" [disabled]="!form.systemPrompt?.trim()" (click)="save()">Save template</button>
        </div>
      }

      @for (t of templates(); track t.id) {
        <div class="card p-4">
          <div class="flex flex-wrap items-center gap-2 mb-2">
            <span class="mono text-sm font-semibold">{{ t.id }}</span>
            <span class="pill pill-primary">{{ t.categoryCode === '*' ? 'All Categories' : (t.categoryCode | formatEnum) }}</span>
            <span class="pill">{{ t.version }}</span>
            <span class="pill">{{ t.toneProfile }}</span>
            @if (t.active) { <span class="pill pill-success">active</span> }
            @else if (canEdit()) {
              <button class="btn btn-ghost text-xs ml-auto" (click)="activate(t)">Activate</button>
            }
          </div>
          <div class="label mb-1">System prompt</div>
          <div class="text-xs rounded-lg p-3 whitespace-pre-wrap mono" style="background:var(--hover);">{{ t.systemPrompt }}</div>
        </div>
      } @empty {
        <div class="card p-6 text-sm muted">Loading…</div>
      }
    </div>
  `
})
export class TemplatesComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthService);

  readonly templates = signal<PromptTemplateView[]>([]);
  readonly showForm = signal(false);

  form: Partial<PromptTemplateView> & { active: boolean } = this.blank();

  canEdit(): boolean {
    return this.auth.hasAnyRole('ADMIN', 'COMPLIANCE');
  }

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.templates().subscribe((t) =>
      this.templates.set(t.sort((a, b) => Number(b.active) - Number(a.active))));
  }

  toggleForm(): void {
    this.showForm.update((s) => !s);
    if (this.showForm()) { this.form = this.blank(); }
  }

  save(): void {
    this.api.saveTemplate(this.form).subscribe({
      next: () => { this.toast.show('Template saved', 'success'); this.showForm.set(false); this.load(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  activate(t: PromptTemplateView): void {
    this.api.activateTemplate(t.id).subscribe({
      next: () => { this.toast.show(`Activated ${t.id}`, 'success'); this.load(); },
      error: (e) => this.toast.show(this.err(e), 'warn')
    });
  }

  private blank(): Partial<PromptTemplateView> & { active: boolean } {
    return { categoryCode: '*', version: 'v2', toneProfile: 'empathetic-professional',
             systemPrompt: '', userTemplate: '{{customer_message}}\n\nRetrieved:\n{{retrieved}}\n\nLive data:\n{{live_data}}', active: true };
  }

  private err(e: unknown): string {
    return (e as { error?: { detail?: string } })?.error?.detail ?? 'Not permitted for your role';
  }
}
