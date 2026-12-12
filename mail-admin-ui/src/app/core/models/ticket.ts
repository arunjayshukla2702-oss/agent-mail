/** TypeScript interfaces mirroring the backend DTOs (§10.2 core/models). */
export interface Ticket {
  id: string;
  ticketNumber: string;
  conversationId: string | null;
  customer: string | null;
  customerEmailMasked: string | null;
  category: string | null;
  subCategory: string | null;
  priority: string | null;
  language: string | null;
  sentiment: string | null;
  status: string | null;
  assignedLevel: string | null;
  operationMode: string | null;
  confidence: number | null;
  reopenCount: number;
  entities: Record<string, unknown> | null;
  openedAt: string;
  slaDueAt: string | null;
  slaBreached: boolean;
}

export interface TicketMessage {
  id: string;
  direction: string;
  senderType: string;
  body: string;
  aiDraft: boolean;
  internalNote: boolean;
  sentAt: string | null;
  createdAt: string;
}

export interface ApprovalOutcome {
  status: string;
  undoToken: string | null;
  twoEyeRequired: boolean;
  message: string;
}

export interface IngestionResult {
  duplicate: boolean;
  action: string;
  ticketId: string | null;
  ticketNumber: string | null;
  categoryCode: string | null;
  priority: string | null;
  language: string | null;
  confidence: number;
  draftMessageId: string | null;
  draftAccepted: boolean;
  dispatch: string;
  autoSent: boolean;
}

export interface SimulateRequest {
  from: string;
  fromName: string;
  subject: string;
  body: string;
}

export interface ModeConfig {
  categoryCode: string;
  mode: string;
  autoConfidenceThreshold: number;
  shadowUntil: string | null;
}

export interface Readiness {
  category: string;
  tickets: number;
  resolved: number;
  hallucinationIncidents: number;
  wrongSendIncidents: number;
  piiLeakIncidents: number;
  slaBreachRate: number;
  hardGatesMet: boolean;
  eligibleForPromotion: boolean;
}

export interface AnalyticsOverview {
  totalTickets: number;
  byStatus: Record<string, number>;
  totalGenerations: number;
  totalCostInr: number;
  knowledgeChunks: number;
  knowledgeFromTickets: number;
}

export interface MailboxCounts {
  inbox: number;
  unread: number;
  sent: number;
}

export interface MailView {
  id: string;
  from: string;
  fromName: string;
  subject: string;
  preview: string;
  receivedAt: string;
  read: boolean;
  intendedCategory: string | null;
  to: string | null;
}

export interface Incident {
  id: string;
  ticketId: string | null;
  type: string;
  severity: string;
  detectedAt: string;
  detectedBy: string | null;
  description: string | null;
  resolvedAt: string | null;
}

export interface Policy {
  id: string;
  categoryCode: string;
  autoAck: boolean;
  defaultMode: string;
  maxModeAllowed: string;
  minApproverLevel: string | null;
  requiresTwoEye: boolean;
  reopenWindowDays: number;
  slaHours: number | null;
  autoConfidenceThreshold: number;
}

export interface PromptTemplateView {
  id: string;
  categoryCode: string;
  version: string;
  systemPrompt: string;
  userTemplate: string;
  toneProfile: string | null;
  active: boolean;
}

export interface AuditEntry {
  id: number;
  occurredAt: string;
  actorId: string | null;
  actorType: string | null;
  action: string;
  resourceType: string | null;
  resourceId: string | null;
  details: string | null;
}

export interface PageResult<T> {
  content: T[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export interface AuditFilters {
  actorType?: string;
  action?: string;
  resourceType?: string;
  resourceId?: string;
  q?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

export interface TicketFilters {
  status?: string;
  category?: string;
  priority?: string;
  level?: string;
  mode?: string;
  language?: string;
  sentiment?: string;
  q?: string;
  from?: string;
  to?: string;
  slaBreached?: boolean;
  page?: number;
  size?: number;
  sort?: string;
}

export interface FeedbackView {
  id: string;
  ticketId: string | null;
  source: string;
  signalType: string | null;
  capturedAt: string;
}

export interface KnowledgeDoc {
  id: string;
  title: string;
  categoryCode: string | null;
  language: string;
  source: string;
  sourceRef: string | null;
  version: number;
  status: string;          // DRAFT | ACTIVE | RETIRED
  effectiveDate: string | null;
  chunkCount: number;
  createdAt: string;
}

export interface TrainingExampleView {
  id: string;
  categoryCode: string | null;
  language: string | null;
  inputRedacted: string;
  expectedOutput: string;
  qualityScore: number | null;
  createdAt: string;
}

export interface PumpStats {
  failedForRetry: number;
  processed: number;
  autoSent: number;
  humanQueue: number;
  twoEyeQueue: number;
  duplicatesCaught: number;
  threadAppends: number;
  reopened: number;
  classificationScored: number;
  classificationCorrect: number;
  classificationAccuracy: number | null;
  remainingUnread: number;
}

export interface CategoryCount {
  category: string;
  count: number;
}
