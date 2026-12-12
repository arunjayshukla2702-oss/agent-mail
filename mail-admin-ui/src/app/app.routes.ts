import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';

/** Lazy feature routes, all behind the RBAC guard; data.roles restricts screens. */
export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/login/login.component').then((m) => m.LoginComponent) },

  { path: '', pathMatch: 'full', redirectTo: 'inbox' },
  { path: 'mailbox', canActivate: [authGuard],
    loadComponent: () => import('./features/mailbox/mailbox.component').then((m) => m.MailboxComponent) },
  { path: 'inbox', canActivate: [authGuard],
    loadComponent: () => import('./features/inbox/inbox.component').then((m) => m.InboxComponent) },
  { path: 'dashboard', canActivate: [authGuard],
    loadComponent: () => import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent) },
  { path: 'automation', canActivate: [authGuard], data: { roles: ['ADMIN', 'COMPLIANCE', 'TECH'] },
    loadComponent: () => import('./features/automation/automation.component').then((m) => m.AutomationComponent) },
  { path: 'incidents', canActivate: [authGuard],
    loadComponent: () => import('./features/incidents/incidents.component').then((m) => m.IncidentsComponent) },
  { path: 'learning', canActivate: [authGuard], data: { roles: ['ADMIN', 'COMPLIANCE', 'TECH'] },
    loadComponent: () => import('./features/learning/learning.component').then((m) => m.LearningComponent) },
  { path: 'policies', canActivate: [authGuard], data: { roles: ['ADMIN', 'COMPLIANCE', 'AUDITOR'] },
    loadComponent: () => import('./features/policies/policies.component').then((m) => m.PoliciesComponent) },
  { path: 'templates', canActivate: [authGuard], data: { roles: ['ADMIN', 'COMPLIANCE'] },
    loadComponent: () => import('./features/templates/templates.component').then((m) => m.TemplatesComponent) },
  { path: 'knowledge', canActivate: [authGuard],
    loadComponent: () => import('./features/knowledge/knowledge.component').then((m) => m.KnowledgeComponent) },
  { path: 'audit', canActivate: [authGuard], data: { roles: ['ADMIN', 'COMPLIANCE', 'AUDITOR'] },
    loadComponent: () => import('./features/audit/audit.component').then((m) => m.AuditComponent) },

  { path: '**', redirectTo: 'inbox' }
];
