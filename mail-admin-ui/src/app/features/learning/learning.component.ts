import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { ToastService } from '../../shared/toast.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { FeedbackView, TrainingExampleView } from '../../core/models/ticket';

/**
 * Self-learning console (§14): pending feedback signals, the approved training
 * examples that grew out of them, and the on-demand cycle trigger.
 */
@Component({
  selector: 'app-learning',
  standalone: true,
  imports: [CommonModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 class="heading">Self-Learning</h2>
          <p class="text-xs muted mt-0.5">
            Agent edits → training examples → RAG knowledge. Runs every Monday 02:00, or on demand.
          </p>
        </div>
        <button class="btn btn-primary" (click)="run()">Run cycle now</button>
      </div>

      <div class="grid grid-cols-1 xl:grid-cols-2 gap-4">
        <div class="card p-4 overflow-x-auto">
          <div class="label mb-2">Pending feedback signals ({{ feedback().length }})</div>
          <table class="table-base">
            <thead><tr><th>Source</th><th>Type</th><th>Captured</th></tr></thead>
            <tbody>
              @for (f of feedback(); track f.id) {
                <tr>
                  <td class="mono text-xs">{{ f.source }}</td>
                  <td class="text-xs">{{ f.signalType }}</td>
                  <td class="text-xs muted">{{ f.capturedAt | date:'MMM d, HH:mm' }}</td>
                </tr>
              } @empty {
                <tr><td colspan="3" class="muted text-xs">Nothing pending — all signals harvested.</td></tr>
              }
            </tbody>
          </table>
        </div>

        <div class="card p-4">
          <div class="label mb-2">Approved training examples ({{ examples().length }})</div>
          <div class="space-y-2 max-h-[60vh] overflow-y-auto pr-1">
            @for (e of examples(); track e.id) {
              <div class="rounded-xl border p-3" style="border-color:var(--line);">
                <div class="flex items-center gap-2 text-xs">
                  <span class="pill pill-primary">{{ e.categoryCode | formatEnum }}</span>
                  <span class="pill">quality {{ e.qualityScore }}</span>
                  <span class="muted ml-auto">{{ e.createdAt | date:'MMM d' }}</span>
                </div>
                <div class="text-xs muted mt-2 line-clamp-2">Issue: {{ e.inputRedacted }}</div>
                <div class="text-xs mt-1 line-clamp-3">Approved reply: {{ e.expectedOutput }}</div>
              </div>
            } @empty {
              <div class="text-sm muted">None yet — approve a ticket with an edit, then run the cycle.</div>
            }
          </div>
        </div>
      </div>
    </div>
  `
})
export class LearningComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  private readonly toast = inject(ToastService);

  readonly feedback = signal<FeedbackView[]>([]);
  readonly examples = signal<TrainingExampleView[]>([]);

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.pendingFeedback().subscribe((f) => this.feedback.set(f));
    this.api.trainingExamples().subscribe((e) => this.examples.set(e));
  }

  run(): void {
    this.api.runSelfLearning().subscribe({
      next: (r) => { this.toast.show(`Promoted ${r.promoted} example(s) into RAG`, 'success'); this.load(); },
      error: () => this.toast.show('Not permitted for your role', 'warn')
    });
  }
}
