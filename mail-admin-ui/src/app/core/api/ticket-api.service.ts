import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AnalyticsOverview, ApprovalOutcome, AuditEntry, AuditFilters, CategoryCount, FeedbackView,
  IngestionResult, Incident, KnowledgeDoc, MailboxCounts, MailView, ModeConfig, PageResult, Policy,
  PromptTemplateView, PumpStats, Readiness, SimulateRequest, Ticket,
  TicketFilters, TicketMessage, TrainingExampleView
} from '../models/ticket';

/** REST client for the Spring Boot backend (§10.6, §19.1). */
@Injectable({ providedIn: 'root' })
export class TicketApiService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1';

  private toParams(obj: object): HttpParams {
    let p = new HttpParams();
    for (const [k, v] of Object.entries(obj as Record<string, unknown>)) {
      if (v !== undefined && v !== null && v !== '') {
        p = p.set(k, String(v));
      }
    }
    return p;
  }

  // --- tickets ---
  list(status?: string): Observable<Ticket[]> {
    return this.http.get<Ticket[]>(`${this.base}/tickets${status ? `?status=${status}` : ''}`);
  }
  search(filters: TicketFilters = {}): Observable<PageResult<Ticket>> {
    return this.http.get<PageResult<Ticket>>(`${this.base}/tickets/search`, { params: this.toParams(filters) });
  }
  ticketFacets(): Observable<Record<string, string[]>> {
    return this.http.get<Record<string, string[]>>(`${this.base}/tickets/facets`);
  }
  get(id: string): Observable<Ticket> {
    return this.http.get<Ticket>(`${this.base}/tickets/${id}`);
  }
  messages(id: string): Observable<TicketMessage[]> {
    return this.http.get<TicketMessage[]>(`${this.base}/tickets/${id}/messages`);
  }
  generation(id: string): Observable<Record<string, unknown>[]> {
    return this.http.get<Record<string, unknown>[]>(`${this.base}/tickets/${id}/generation`);
  }
  approve(id: string, editedBody?: string): Observable<ApprovalOutcome> {
    return this.http.post<ApprovalOutcome>(`${this.base}/tickets/${id}/approve`, { editedBody });
  }
  manual(id: string, body: string): Observable<ApprovalOutcome> {
    return this.http.post<ApprovalOutcome>(`${this.base}/tickets/${id}/manual`, { body });
  }
  escalate(id: string, reason: string): Observable<ApprovalOutcome> {
    return this.http.post<ApprovalOutcome>(`${this.base}/tickets/${id}/escalate`, { reason });
  }
  undo(id: string, undoToken: string): Observable<{ undone: boolean }> {
    return this.http.post<{ undone: boolean }>(`${this.base}/tickets/${id}/undo`, { undoToken });
  }
  reopen(id: string): Observable<Ticket> {
    return this.http.post<Ticket>(`${this.base}/tickets/${id}/reopen`, {});
  }
  csat(id: string, score: number, comment: string): Observable<{ captured: boolean }> {
    return this.http.post<{ captured: boolean }>(`${this.base}/tickets/${id}/csat`, { score, comment });
  }
  resolution(id: string, rootCause: string): Observable<unknown> {
    return this.http.post(`${this.base}/tickets/${id}/resolution`, { rootCause });
  }
  simulate(req: SimulateRequest): Observable<IngestionResult> {
    return this.http.post<IngestionResult>(`${this.base}/ingestion/simulate`, req);
  }

  // --- analytics ---
  overview(): Observable<AnalyticsOverview> {
    return this.http.get<AnalyticsOverview>(`${this.base}/analytics/overview`);
  }
  byCategory(): Observable<CategoryCount[]> {
    return this.http.get<CategoryCount[]>(`${this.base}/analytics/by-category`);
  }

  // --- operation mode / automation ---
  modes(): Observable<ModeConfig[]> {
    return this.http.get<ModeConfig[]>(`${this.base}/mode`);
  }
  setMode(categoryCode: string, mode: string): Observable<ModeConfig> {
    return this.http.post<ModeConfig>(`${this.base}/mode`, { categoryCode, mode });
  }
  promote(categoryCode: string, mode: string, reason: string): Observable<ModeConfig> {
    return this.http.post<ModeConfig>(`${this.base}/mode/promote`, { categoryCode, mode, reason });
  }
  readiness(category: string): Observable<Readiness> {
    return this.http.get<Readiness>(`${this.base}/mode/readiness/${category}`);
  }
  runSelfLearning(): Observable<{ promoted: number }> {
    return this.http.post<{ promoted: number }>(`${this.base}/training-data/run`, {});
  }

  // --- dummy Outlook mailbox (test harness) ---
  mailboxCounts(): Observable<MailboxCounts> {
    return this.http.get<MailboxCounts>(`${this.base}/mailbox`);
  }
  mailboxInbox(filters: Record<string, unknown> = {}): Observable<PageResult<MailView>> {
    return this.http.get<PageResult<MailView>>(`${this.base}/mailbox/inbox`, { params: this.toParams(filters) });
  }
  mailboxSent(filters: Record<string, unknown> = {}): Observable<PageResult<MailView>> {
    return this.http.get<PageResult<MailView>>(`${this.base}/mailbox/sent`, { params: this.toParams(filters) });
  }
  mailboxFacets(): Observable<Record<string, string[]>> {
    return this.http.get<Record<string, string[]>>(`${this.base}/mailbox/facets`);
  }
  mailboxSeed(count: number): Observable<{ seeded: number }> {
    return this.http.post<{ seeded: number }>(`${this.base}/mailbox/seed?count=${count}`, {});
  }
  mailboxPump(max = 200): Observable<PumpStats> {
    return this.http.post<PumpStats>(`${this.base}/mailbox/pump?max=${max}`, {});
  }
  mailboxClear(): Observable<{ cleared: boolean }> {
    return this.http.post<{ cleared: boolean }>(`${this.base}/mailbox/clear`, {});
  }

  // --- governance & observability screens ---
  incidents(): Observable<Incident[]> {
    return this.http.get<Incident[]>(`${this.base}/incidents`);
  }
  policies(): Observable<Policy[]> {
    return this.http.get<Policy[]>(`${this.base}/policies`);
  }
  templates(): Observable<PromptTemplateView[]> {
    return this.http.get<PromptTemplateView[]>(`${this.base}/templates`);
  }
  saveTemplate(t: Partial<PromptTemplateView> & { active: boolean }): Observable<PromptTemplateView> {
    return this.http.post<PromptTemplateView>(`${this.base}/templates`, t);
  }
  activateTemplate(id: string): Observable<PromptTemplateView> {
    return this.http.post<PromptTemplateView>(`${this.base}/templates/${id}/activate`, {});
  }
  eraseTicket(id: string): Observable<{ erased: boolean }> {
    return this.http.post<{ erased: boolean }>(`${this.base}/tickets/${id}/erase`, {});
  }
  audit(filters: AuditFilters = {}): Observable<PageResult<AuditEntry>> {
    return this.http.get<PageResult<AuditEntry>>(`${this.base}/audit`, { params: this.toParams(filters) });
  }
  auditFacets(): Observable<Record<string, string[]>> {
    return this.http.get<Record<string, string[]>>(`${this.base}/audit/facets`);
  }

  // --- knowledge base ---
  knowledge(status?: string): Observable<KnowledgeDoc[]> {
    return this.http.get<KnowledgeDoc[]>(`${this.base}/knowledge`, { params: status ? { status } : {} });
  }
  knowledgeCreate(req: object): Observable<KnowledgeDoc> {
    return this.http.post<KnowledgeDoc>(`${this.base}/knowledge`, req);
  }
  knowledgeUpload(file: File, meta: { title?: string; categoryCode?: string; language?: string; activateNow?: boolean }): Observable<KnowledgeDoc> {
    const form = new FormData();
    form.append('file', file);
    if (meta.title) { form.append('title', meta.title); }
    if (meta.categoryCode) { form.append('categoryCode', meta.categoryCode); }
    form.append('language', meta.language || 'en');
    form.append('activateNow', String(meta.activateNow ?? false));
    return this.http.post<KnowledgeDoc>(`${this.base}/knowledge/upload`, form);
  }
  knowledgeActivate(id: string): Observable<KnowledgeDoc> {
    return this.http.post<KnowledgeDoc>(`${this.base}/knowledge/${id}/activate`, {});
  }
  knowledgeRetire(id: string): Observable<KnowledgeDoc> {
    return this.http.post<KnowledgeDoc>(`${this.base}/knowledge/${id}/retire`, {});
  }
  knowledgeChunks(id: string): Observable<Record<string, unknown>[]> {
    return this.http.get<Record<string, unknown>[]>(`${this.base}/knowledge/${id}/chunks`);
  }
  trainingExamples(): Observable<TrainingExampleView[]> {
    return this.http.get<TrainingExampleView[]>(`${this.base}/training-data`);
  }
  pendingFeedback(): Observable<FeedbackView[]> {
    return this.http.get<FeedbackView[]>(`${this.base}/training-data/feedback`);
  }
}
