import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ToastService } from './toast.service';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="fixed bottom-5 right-5 z-50 flex flex-col gap-2">
      @for (t of toast.toasts(); track t.id) {
        <div class="card px-4 py-2.5 text-sm shadow-xl min-w-[240px] flex items-center gap-2"
             [style.border-color]="color(t.kind)">
          <span class="h-2 w-2 rounded-full" [style.background]="color(t.kind)"></span>
          <span>{{ t.text }}</span>
        </div>
      }
    </div>
  `
})
export class ToastComponent {
  readonly toast = inject(ToastService);

  color(kind: string): string {
    switch (kind) {
      case 'success': return 'var(--success)';
      case 'warn': return 'var(--warn)';
      default: return 'var(--primary)';
    }
  }
}
