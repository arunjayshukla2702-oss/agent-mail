import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TicketApiService } from '../../core/api/ticket-api.service';
import { FormatEnumPipe } from '../../shared/format-enum.pipe';
import { Policy } from '../../core/models/ticket';

/** The approval policy matrix (§12) — compliance's contract with the system. */
@Component({
  selector: 'app-policies',
  standalone: true,
  imports: [CommonModule, FormatEnumPipe],
  template: `
    <div class="p-5 space-y-4 overflow-y-auto h-full">
      <div>
        <h2 class="heading">Approval Policy Matrix</h2>
        <p class="text-xs muted mt-0.5">
          Per-category rules (§12): approver authority, 2-eye, autonomy ceiling, reopen window, SLA.
        </p>
      </div>

      <div class="card p-4 overflow-x-auto">
        <table class="table-base min-w-[760px]">
          <thead>
            <tr>
              <th>Category</th><th>Mode ceiling</th><th>Min approver</th>
              <th>2-eye</th><th>Auto-ack</th><th>Reopen window</th><th>SLA</th><th>Threshold</th>
            </tr>
          </thead>
          <tbody>
            @for (p of policies(); track p.id) {
              <tr>
                <td>{{ p.categoryCode | formatEnum }}</td>
                <td><span class="pill" [ngClass]="ceilingClass(p.maxModeAllowed)">{{ p.maxModeAllowed | formatEnum }}</span></td>
                <td class="text-xs">{{ (p.minApproverLevel | formatEnum) || '—' }}</td>
                <td>
                  @if (p.requiresTwoEye) { <span class="pill pill-accent">required</span> } @else { <span class="muted text-xs">no</span> }
                </td>
                <td class="text-xs">{{ p.autoAck ? 'yes' : 'no' }}</td>
                <td class="text-xs">{{ p.reopenWindowDays }} days</td>
                <td class="text-xs">{{ p.slaHours }}h</td>
                <td class="text-xs mono">{{ p.autoConfidenceThreshold }}</td>
              </tr>
            } @empty {
              <tr><td colspan="8" class="muted">Loading…</td></tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `
})
export class PoliciesComponent implements OnInit {
  private readonly api = inject(TicketApiService);
  readonly policies = signal<Policy[]>([]);

  ngOnInit(): void {
    this.api.policies().subscribe((p) => this.policies.set(p));
  }

  ceilingClass(mode: string): string {
    switch (mode) {
      case 'MANUAL': return 'pill-accent';    // never autonomous
      case 'AUTO': return 'pill-success';
      default: return 'pill-primary';
    }
  }
}
