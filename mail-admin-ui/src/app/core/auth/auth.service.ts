import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

export interface Session {
  token: string;
  username: string;
  fullName: string;
  role: string;      // MONITORING | SEMI_TECH | TECH | COMPLIANCE | ADMIN | AUDITOR
  level: string;
}

/**
 * Interim RBAC client (the external RBAC product replaces the backend; this
 * service keeps the same contract: username/password/rolename → token).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  readonly session = signal<Session | null>(this.restore());
  readonly role = computed(() => this.session()?.role ?? null);
  readonly isLoggedIn = computed(() => !!this.session());

  login(username: string, password: string): Observable<Session> {
    return this.http.post<Session>('/api/v1/auth/login', { username, password }).pipe(
      tap((s) => {
        localStorage.setItem('gm.session', JSON.stringify(s));
        this.session.set(s);
      })
    );
  }

  logout(): void {
    localStorage.removeItem('gm.session');
    this.session.set(null);
    this.router.navigate(['/login']);
  }

  token(): string | null {
    return this.session()?.token ?? null;
  }

  hasAnyRole(...roles: string[]): boolean {
    const r = this.role();
    return r != null && roles.includes(r);
  }

  private restore(): Session | null {
    try {
      const raw = localStorage.getItem('gm.session');
      return raw ? (JSON.parse(raw) as Session) : null;
    } catch {
      return null;
    }
  }
}
