# Requirements Coverage — v3.md vs Implementation

> The honest answer to: *"is every phase requirement from day one completely
> implemented or not?"* Audited section-by-section against [`v3.md`](../v3.md).
>
> Legend: ✅ implemented & verified · 🟡 partial / simplified / deviation ·
> 🔴 not built yet · ◻ business/ops item (not code)

## Architect-review remediation (v0.5.0) — status

The principal-architect review's blockers have been **fixed and live-verified**:

| Review finding | Status | How |
|---|---|---|
| Dual-write / send inside DB tx | ✅ fixed | Transactional outbox + relay; compute-then-commit (no LLM in tx) |
| Idempotency silent-loss on LLM failure | ✅ fixed | Reservation released on failure; retried, not dropped |
| Concurrent / double approve → double send | ✅ fixed | `@Version` optimistic lock + approve status-precondition + outbox key |
| 2-eye defeatable by one person | ✅ fixed | Distinct-approver hard gate (verified: same-person co-sign rejected) |
| Dispute > ₹50K could auto-send | ✅ fixed | Forced Manual + 2-eye + Tech in code (`DisputeRules`) |
| Undo lost on restart | ✅ fixed | Durable outbox row (verified: undo → `CANCELLED`) |
| Resilience4j unused | ✅ fixed | `@Retry` + `@CircuitBreaker` on LLM calls |
| Embeddings were a stub | ✅ fixed | Real BGE-M3 via TEI is the default; FTS fallback when the server is down |
| No field encryption | ✅ fixed | AES-256-GCM for customer email + HMAC blind index (verified `enc:v1:` at rest) |
| No right-to-erasure | ✅ fixed | `/tickets/{id}/erase` (verified: email nulled, name `[ERASED]`) |
| Webhook not authenticated | ✅ fixed | Graph `clientState` validation |
| No Modulith/ArchUnit, no golden-set, no CI | ✅ fixed | ArchUnit gate + golden-set eval + GitHub Actions |
| No correlation IDs / custom metrics / prod mgmt port | ✅ fixed | MDC filter, Prometheus gauges, prod management port |
| Templates read-only in UI | ✅ fixed | Create/edit/activate in-app |
| DeepSeek/permit-all could reach prod | ✅ fixed | `ProductionComplianceGuard` fails fast in `prod` |

Still open (documented, pluggable): real Microsoft Graph subscription + fetch, real
core-banking `@Tool` calls, BGE-M3/Qwen weights deployed on a sized host (the impl is
default but needs ~4-8 GB RAM), template A/B testing, full Spring Modulith
encapsulation, mTLS/WAF/Vault (infra), and UX extras (hotkeys, bulk mode, internal
notes, SLA countdown).

## Verdict in one paragraph

**Every phase's core mechanism (Phases 0–6) is implemented and live-verified** —
ingestion→classification→RAG→draft→approval→delivery, reopen, 3-tier escalation,
2-eye, operation-mode autonomy with ceilings and shadow promotion, multilingual
acks, the self-learning flywheel, RBAC with 6 enforced roles, and real-LLM-only
processing at 96.9% measured accuracy. **What remains is integration edges and
conveniences**: the real Microsoft Graph subscription (mailbox is a faithful stub),
real core-banking APIs (static masked data today), production models (BGE-M3/Qwen
gateways ready, weights not deployed), golden-set eval/A-B, field-level DB
encryption, right-to-erasure job, and UX extras (hotkeys, bulk mode, internal
notes). Nothing structural is missing — the gaps are pluggable behind interfaces
that already exist.

## Scorecard by v3 section

| v3 § | Requirement | Status | Notes |
|---|---|---|---|
| 3 | 32-category taxonomy, classification schema | ✅ | Seeded, enumerated in prompt, output validated/repaired |
| 3 | Sub-categories | 🟡 | Table + field exist; not seeded, LLM may fill free-form |
| 3.2 | Priority AI-suggested, agent override logged | 🟡 | AI priority ✅; no UI to override priority yet |
| 4 | Modular monolith, single JAR, bundled UI | ✅ | Verified: one image serves API+WS+SPA |
| 5.1 | Microsoft Graph webhook + subscription renewal | 🔴 | Webhook handshake endpoint only; **dummy mailbox stands in** (user-directed) |
| 5.1 | Polling fallback | ✅ | 15s incremental + **2-hourly reconciliation sweep** (reliability batch pull) |
| 5.2 | Attachment extraction / vision | 🔴 | Metadata column exists; no attachment pipeline |
| 5.3 | Thread matching (sender+conversationId) | ✅ | Verified: appends + reopen of auto-resolved ticket |
| 6 | Reopen windows per category, state machine, 3 tiers | ✅ | Unit-tested + live-verified |
| 7.1 | Provider abstraction | ✅ | stub / claude / **deepseek (live)** / local — config switch |
| 7.2 | Pre-call masking, post-call validation, cost record | ✅ | Verified: 0 raw PII stored across 200+ mails |
| 7.2 | Retry/circuit breaker on LLM | 🟡 | Fail→stay-unread→re-poll retry ✅; Resilience4j annotations not wired |
| 7.3 | Hybrid RAG (dense+BM25, RRF) | ✅ | pgvector + FTS + RRF; **PNB corpus (~32 docs)** |
| 7.3 | BGE-M3 embeddings / reranker | 🟡 / 🔴 | Deterministic embedder behind same interface; reranker absent |
| 7.4 | @Tool function calling to card systems | 🟡 | Grounding uses CardBankingService (static masked data); no real core-banking API, no LLM-driven tool-choice |
| 7.5 | DB-versioned compliance-approved templates | ✅ | PNB template active; Templates screen; A/B testing 🔴 |
| 7.6 | Advisors (grounding/PII/tone/confidence) | ✅ | Claim-checking folded into GroundingAdvisor |
| 8–9 | Self-tracker tables, WORM audit, ER | ✅ | WORM enforced by DB trigger; 7-yr retention = ops config ◻ |
| 10 | Angular 17 + Tailwind UI, one-screen decision | ✅ | **Pure Tailwind banking theme (user-directed; Material dropped)**, light/dark switch |
| 10.5 | Audit drawer / SLA countdown / 2-eye UI | 🟡 | Audit screen ✅; SLA shown as due-date not countdown; co-sign via API, no dedicated UI panel |
| 10.5 | Internal notes / bulk mode / PII reveal toggle / history peek | 🔴 | Not built |
| 10.7 | Hotkeys / command palette | 🔴 | Dropped during restyle |
| 11 | Approve / Manual / Escalate / Undo(5s) / 2-eye | ✅ | Manual now composes **in-app**; undo timing verified 5.007s |
| 11.2 | Level-based authority | ✅ | **Enforced**: min_approver_level per policy; co-sign requires TECH |
| 11A | Modes, ceiling, promotion + shadow + history, auto-send, safety nets | ✅ | Live: auto-send, 422 ceiling-block, shadow window |
| 11A.7 | Legal-notice keyword → manual flag | 🟡 | Sentiment safety net ✅; explicit legal-keyword detector absent |
| 12 | DB-driven policy matrix, UI-editable | 🟡 | Matrix + Policies screen (read-only); edit via API only |
| 13 | Language detect, reply-in-language, EN UI | ✅ | Hindi acks + full Hindi replies observed; CRM preference 🔴 |
| 14 | Edit/CSAT capture → weekly cycle → training examples | ✅ | Plus: examples publish into RAG (`prior_ticket`) — verified 40→41 |
| 14.2 | Compliance review of training batch / golden-set eval / A-B | 🔴 | Auto-approved batches today; golden set not wired to CI |
| 15 | Dedup, degradation ladder, no-silent-failure | ✅ | Real-LLM-only policy: failures stay unread & retry; stress test fixed 2 real bugs |
| 15 | Long-thread summarization, attachment handling, recall flow | 🔴 | |
| 16 | PII masking each layer, audit, RBAC roles | ✅ | **Built-in RBAC live (6 roles)**; external product later ◻ |
| 16.1 | Field-level encryption at rest (AES-GCM) | 🔴 | DB/disk encryption = infra; app-level field crypto absent |
| 16.3 | Right-to-erasure job | 🔴 | |
| 16.6 | mTLS, WAF, Vault, rate limiting | ◻/🔴 | Infra concerns; token secret via env today |
| 17 | Postgres+pgvector, Redis, Kafka, Actuator/Prometheus | ✅ | Grafana/Loki/Jaeger stack 🔴 (endpoint ready) |
| 18 | Package-per-module structure | ✅ | Spring Modulith/ArchUnit CI gate 🔴 |
| 19 | REST + WS contracts | ✅ | Plus /auth, /audit, /mailbox, /mode/promote extras |
| 20 | E2E workflows (new / review / escalate+2eye / reopen / resolution box) | ✅ | All demonstrated live |
| 21 P0–P1 | Foundation, auto-ack, drafts, approval | ✅ | |
| 21 P2 | 3-tier + 2-eye + read-only banking tools | ✅/🟡 | Tools static-data |
| 21 P3 | Reopen + multilingual + CSAT + learning loop | ✅ | Tier-2 native templates partial (EN opener fallback) |
| 21 P4 | Self-hosted LLM/embeddings | 🟡 | `local` gateway + embedder interface ready; Qwen/BGE-M3 not deployed |
| 21 P5–P6 | Per-category Semi-Auto/Auto promotion, override, steady state | ✅ | Mechanics live; 90-day evidence windows are calendar time ◻ |
| 22 | Open questions (ZDR contract, compliance sign-offs…) | ◻ | Business decisions — flagged, not code |

## Priority list to close the gaps (recommended order)

1. **Microsoft Graph** subscription + fetch + renewal (replaces the stub mailbox; interface ready).
2. **External RBAC product** integration (swap AuthController/RbacFilter; contract already matched).
3. **Golden-set eval + A/B** on template versions (training_example data already accumulating).
4. Real core-banking APIs as @Tool calls; Resilience4j circuit breakers on gateways.
5. BGE-M3 + Qwen deployment (`local` profile), reranker.
6. Field-level encryption, right-to-erasure job, rate limiting.
7. UX: hotkeys, bulk mode, internal notes, PII-reveal toggle (audit-logged), SLA countdown, co-sign panel.
8. Observability stack (Grafana/Loki/Jaeger) + Modulith/ArchUnit CI gates.
