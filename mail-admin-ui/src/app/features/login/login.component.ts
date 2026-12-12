import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

/**
 * GENIUSMAIL sign-in (interim RBAC — same username/password/rolename contract as
 * the external RBAC product that replaces it later).
 */
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="min-h-screen grid place-items-center" style="background:var(--bg);">
      <div class="w-[380px]">
        <div style="height:4px;background:linear-gradient(90deg,var(--accent),var(--primary));"
             class="rounded-t-xl"></div>
        <div class="card !rounded-t-none p-8">
          <div class="flex items-center gap-3 mb-6">
            <div class="w-10 h-10 rounded-lg grid place-items-center text-white font-bold"
                 style="background:linear-gradient(135deg,var(--primary),var(--accent));">G</div>
            <div>
              <div class="text-lg font-bold tracking-wide">GENIUSMAIL</div>
              <div class="text-xs muted">Credit Card Mail Automation</div>
            </div>
          </div>

          <label class="label">Username</label>
          <input class="input mb-3 mt-1" [(ngModel)]="username" (keyup.enter)="submit()"
                 placeholder="e.g. monitoring" autocomplete="username"/>
          <label class="label">Password</label>
          <input class="input mb-4 mt-1" type="password" [(ngModel)]="password"
                 (keyup.enter)="submit()" autocomplete="current-password"/>

          @if (error()) {
            <div class="text-sm mb-3 px-3 py-2 rounded-lg"
                 style="color:var(--accent);background:var(--accent-soft);">{{ error() }}</div>
          }

          <button class="btn btn-primary w-full" [disabled]="busy()" (click)="submit()">
            {{ busy() ? 'Signing in…' : 'Sign in' }}
          </button>

          <div class="text-[11px] muted mt-5 leading-relaxed">
            Demo users (password <span class="mono">Geniusmail&#64;123</span>):
            monitoring · semitech · tech · compliance · admin · auditor
          </div>
        </div>
      </div>
    </div>
  `
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  username = '';
  password = '';
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  submit(): void {
    if (!this.username || !this.password) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.auth.login(this.username.trim(), this.password).subscribe({
      next: () => this.router.navigate(['/inbox']),
      error: () => {
        this.error.set('Invalid username or password');
        this.busy.set(false);
      }
    });
  }
}
