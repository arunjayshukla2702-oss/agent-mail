import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { ToastComponent } from './shared/toast.component';
import { AuthService } from './core/auth/auth.service';
import { ThemeService } from './core/theme/theme.service';

interface MenuItem { path: string; icon: string; label: string; roles?: string[]; }

/**
 * GENIUSMAIL shell — banking header (red accent stripe), collapsible sidebar,
 * light/dark reader switch, role-filtered menu, user chip with logout.
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive, ToastComponent],
  template: `
    <!-- Login renders full-screen without the shell chrome -->
    @if (!auth.isLoggedIn()) {
      <router-outlet></router-outlet>
    } @else {
      <div class="min-h-screen flex flex-col">
        <div style="height:3px;background:linear-gradient(90deg,var(--accent),var(--primary));"></div>
        <header class="flex items-center gap-3 px-4 py-2.5 border-b"
                style="background:var(--header);border-color:var(--line);">
          <button class="btn btn-ghost !px-2.5 !py-1.5" (click)="navOpen.set(!navOpen())"
                  title="Toggle menu">☰</button>
          <div class="w-8 h-8 rounded-lg grid place-items-center text-white font-bold text-sm"
               style="background:linear-gradient(135deg,var(--primary),var(--accent));">G</div>
          <div>
            <div class="text-[15px] font-bold leading-tight tracking-wide">GENIUSMAIL</div>
            <div class="text-[11px] muted leading-tight">Credit Card Mail Automation</div>
          </div>

          <span class="ml-auto pill" [class.pill-success]="up()" [class.pill-warn]="!up()">
            {{ up() ? '● system up' : '○ connecting…' }}
          </span>
          <button class="btn btn-ghost !px-2.5 !py-1.5" (click)="theme.toggle()"
                  [title]="theme.dark() ? 'Switch to light reader' : 'Switch to dark reader'">
            {{ theme.dark() ? '☀️' : '🌙' }}
          </button>
          <div class="flex items-center gap-2 pl-2 border-l" style="border-color:var(--line);">
            <div class="text-right leading-tight">
              <div class="text-xs font-semibold">{{ auth.session()?.fullName }}</div>
              <div class="text-[10px] muted">{{ auth.session()?.role }}</div>
            </div>
            <button class="btn btn-ghost !px-2.5 !py-1.5 text-xs" (click)="auth.logout()">Logout</button>
          </div>
        </header>

        <div class="flex flex-1 min-h-0">
          @if (navOpen()) {
            <nav class="w-52 shrink-0 border-r p-3 space-y-1 overflow-y-auto"
                 style="border-color:var(--line);background:var(--card);">
              @for (item of visibleMenu(); track item.path) {
                <a class="navlink" [routerLink]="item.path" routerLinkActive="navlink-active">
                  {{ item.icon }} {{ item.label }}
                </a>
              }
            </nav>
          }
          <main class="flex-1 min-w-0 overflow-hidden">
            <router-outlet></router-outlet>
          </main>
        </div>
      </div>
    }
    <app-toast></app-toast>
  `
})
export class AppComponent implements OnInit {
  private readonly http = inject(HttpClient);
  readonly auth = inject(AuthService);
  readonly theme = inject(ThemeService);
  readonly up = signal(false);
  readonly navOpen = signal(true);

  private readonly menu: MenuItem[] = [
    { path: '/mailbox', icon: '📬', label: 'Mailbox' },
    { path: '/inbox', icon: '🎫', label: 'Tickets' },
    { path: '/dashboard', icon: '📊', label: 'Dashboard' },
    { path: '/incidents', icon: '🚨', label: 'Incidents' },
    { path: '/automation', icon: '⚙️', label: 'Automation', roles: ['ADMIN', 'COMPLIANCE', 'TECH'] },
    { path: '/learning', icon: '🧠', label: 'Self-Learning', roles: ['ADMIN', 'COMPLIANCE', 'TECH'] },
    { path: '/policies', icon: '📋', label: 'Policies', roles: ['ADMIN', 'COMPLIANCE', 'AUDITOR'] },
    { path: '/templates', icon: '📝', label: 'Templates', roles: ['ADMIN', 'COMPLIANCE'] },
    { path: '/knowledge', icon: '📚', label: 'Knowledge Base' },
    { path: '/audit', icon: '🔍', label: 'Audit Trail', roles: ['ADMIN', 'COMPLIANCE', 'AUDITOR'] }
  ];

  readonly visibleMenu = computed(() =>
    this.menu.filter((m) => !m.roles || this.auth.hasAnyRole(...m.roles)));

  ngOnInit(): void {
    this.ping();
    setInterval(() => this.ping(), 10000);
  }

  private ping(): void {
    this.http.get<{ status: string }>('/actuator/health').subscribe({
      next: (h) => this.up.set(h.status === 'UP'),
      error: () => this.up.set(false)
    });
  }
}
