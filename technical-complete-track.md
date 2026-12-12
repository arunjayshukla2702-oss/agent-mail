# Technical Complete Track — Mail AI Automation

> **The complete, living technical record of the implementation.** Pair this with
> [`v3.md`](v3.md) (the product/design source of truth). Where v3 says *what and why*,
> this document says *how it is built, how to run it, and what is done vs. pending*.
>
> Section references like “§7.2” point back into `v3.md`.

- **Repo:** `mail-automation/` (single Git repo, single deployable JAR)
- **Status:** Phases 0–6 functionally implemented — runnable, tested, Docker-ready.
  Manual → Semi-Auto → Auto is wired end-to-end; escalation, 2-eye, reopen,
  multilingual, self-learning, self-hosted-LLM path and dense RAG are all live.
- **Last verified:** full stack in Docker — Angular UI served from the JAR; auto-send,
  policy ceiling-lock, category promotion, multilingual detection, and the
  self-learning loop all verified with live requests against PostgreSQL 16 + pgvector.

---

## Table of Contents

1. [Snapshot & metrics](#1-snapshot--metrics)
2. [Technology stack (as built)](#2-technology-stack-as-built)
3. [Architecture & module map](#3-architecture--module-map)
4. [The request pipeline (end to end)](#4-the-request-pipeline-end-to-end)
5. [Data model & migrations](#5-data-model--migrations)
6. [LLM layer & provider abstraction](#6-llm-layer--provider-abstraction)
7. [PII, advisors & compliance controls](#7-pii-advisors--compliance-controls)
8. [Operation mode, approval & delivery](#8-operation-mode-approval--delivery)
9. [REST & WebSocket API reference](#9-rest--websocket-api-reference)
10. [Configuration & profiles](#10-configuration--profiles)
11. [Build, run & Docker](#11-build-run--docker)
12. [Testing strategy](#12-testing-strategy)
13. [Frontend (Angular)](#13-frontend-angular)
14. [Security posture](#14-security-posture)
15. [What is implemented vs stubbed vs pending](#15-what-is-implemented-vs-stubbed-vs-pending)
16. [Roadmap to the remaining phases](#16-roadmap-to-the-remaining-phases)
17. [Operational runbook](#17-operational-runbook)
18. [Decision log (ADRs, condensed)](#18-decision-log-adrs-condensed)
19. [Change log](#19-change-log)

---

## 1. Snapshot & metrics

| Metric | Value |
|---|---|
| Backend language / runtime | Java 25 (Java 25 bytecode target; virtual threads enabled) |
| Backend framework | Spring Boot 3.5.16 |
| Java source files | ~122 |
| Java test files | 9 (35 unit assertions + 1 gated integration test) |
| Flyway migrations | V1–V5 |
| Frontend | Angular 17.3 + Tailwind 3.4 (pure-Tailwind dark theme; no Material) |
| Deployable | single fat JAR (`mail-automation-0.1.0.jar`, ~95 MB backend-only) |
| External hard deps to run | PostgreSQL 16 + pgvector only (Redis/Kafka optional in dev) |
| External services to run “full” | + Redis 7, Kafka 3.8 (KRaft) |
| LLM / mailbox | stubbed by default; Claude (ZDR) & MS Graph behind profiles |

**Verification performed**
- `mvn -DskipUI test` → 31 run, 0 fail (+1 integration test skipped without a DB).
- Booted the JAR against pgvector: Flyway V1–V5 applied cleanly, JPA initialised, context built.
- `PipelineIntegrationTest` (gated on `IT_DB=true`) against real pgvector: ingest → PII mask
  (`****1234`, PAN/phone/CVV redacted) → classify (`CARD_BLOCK`) → RAG → AI draft → auto-ack →
  approve (`PENDING_SEND` + undo token). Green.
- `npm run build` (Angular): production bundle generated (~103 kB initial transfer).

---

## 2. Technology stack (as built)

| Layer | Choice | Notes |
|---|---|---|
| Deployable | Single fat JAR (+ bundled UI via `-Pwith-ui`) | §4.2 |
| Backend | Spring Boot 3.5.16, embedded Tomcat | Java 25, `spring.threads.virtual.enabled=true` |
| Persistence | Spring Data JPA + Hibernate 6.6 | native `@JdbcTypeCode(SqlTypes.JSON)` for JSONB |
| Migrations | Flyway (core + `flyway-database-postgresql`) | runs on startup |
| OLTP + vectors | PostgreSQL 16 + **pgvector** | `vector(1024)`, ivfflat index, FTS `tsvector` |
| Cache | Spring Data Redis (L2) + Caffeine (L1) | Redis optional; in-memory fallback |
| Event log | Spring for Apache Kafka (KRaft) | optional; Spring-events fallback |
| AI | Provider-agnostic `LlmGateway` | `StubLlmGateway` default, `ClaudeLlmGateway` (Anthropic Messages API, ZDR) |
| Mail | `MailSender` abstraction | `StubMailSender` default, `GraphMailSender` (Graph `sendMail`, client-credentials) |
| Resilience | Resilience4j (Spring Boot 3) | on classpath for circuit breakers |
| Security | Spring Security + **built-in RBAC** (HMAC tokens, 6 roles) | modes: builtin (default) / permit-all (tests) / oauth2 (external RBAC product later) |
| Observability | Actuator + Micrometer + Prometheus registry | `/actuator/health`, `/actuator/prometheus` |
| Frontend | Angular 17 standalone + signals, pure Tailwind (GENIUSMAIL banking theme, light/dark) | built into `static/` |
| Build | Maven (frontend-maven-plugin for UI) | `-Pwith-ui` bundles Angular |
| Container | Multi-stage Dockerfile + Docker Compose | pgvector, Redis, Kafka, app |

> **Why Spring Boot starter-parent is the module parent** rather than the repo
> aggregator: it supplies the curated compiler/surefire/repackage plugin
> management. The root `pom.xml` aggregates the module for a single `mvn` build.

---

## 3. Architecture & module map

A **modular monolith** — one JVM, one DB, package-enforced module boundaries (§4.3).
Each module owns `domain` / `service` / `repository` / `api` sub-packages and talks to
others through services or Kafka events.

```
com.bank.mail
├── MailApplication                     bootstrap (@EnableScheduling, props binding)
├── ingestion        Module 1  Graph webhook + /simulate + the inbound pipeline orchestrator
├── classification   Module 2  32-category classify via LlmGateway + language detect
├── banking          Module 3  read-only "live data" tools (masked) for grounding
├── rag              Module 4  pgvector + Postgres FTS hybrid retrieval
├── llm              Module 5  gateway (Stub/Claude) + advisors (PII/Grounding/Tone/Confidence)
├── generation       Module 6  prompt assembly + draft + generation_record + AI-draft message
├── ticket           Module 7  state machine, reopen, threading, ticket numbers
├── approval         Module 8  approve/manual/escalate/2-eye + operation mode + policy matrix
├── delivery         Module 9  send via MailSender + 5-second undo window
├── tracker          Module 10 self-tracker: generation/approval/feedback/incident/audit + analytics
├── feedback         Module 11 self-learning signal capture (agent edit, CSAT)
├── pii              Module 12 masker + detector (regex patterns)
├── i18n             Module 13 script-based language detection
├── web              static SPA fallback + WebSocket realtime broadcaster
└── shared           config, security, events, idempotency, exceptions, util
```

**Boundary enforcement (planned):** Spring Modulith + ArchUnit per §18 — not yet wired;
the package discipline above is already in place so adding the check is mechanical.

---

## 4. The request pipeline (end to end)

`IngestionService.ingest(InboundEmail)` is the orchestrator (§20.1). Each numbered
step maps to a concrete class:

```
InboundEmail (Graph or /simulate)
  1. Dedup            IdempotencyService.firstSeen(sha256(messageId|receivedAt))   §15.4
  2. PII mask         PiiMasker.maskForLlm / extractCardLast4 / maskName           §16.1
  3. Thread match     TicketService.latestThreadMatch(email, conversationId)        §5.3
  4. Reopen decision  ReopenEvaluator.decide(status, closedAt, window, now)         §6.1
        ├── NEW    → createInbound → recordMessage(INBOUND) → classify → applyClassification
        │            → GenerationService.generateReply → maybeAutoAck → broadcast/emit event
        ├── REOPEN → reopen → recordMessage → classify → applyClassification → generateReply
        └── APPEND → recordMessage → generateReply
  5. Classify         ClassificationService → LlmGateway(CLASSIFY) → JSON → ClassificationResult
  6. Apply            TicketService.applyClassification → SLA, min level, operation mode, IN_PROGRESS
  7. Generate         GenerationService → resolveTemplate → RagService.retrieve(top-3)
                       → CardBankingService(live data) → LlmGateway(DRAFT)
                       → OutputAdvisorChain.review → generation_record + AI-draft message
  8. Auto-ack         DeliveryService.sendAutoAck (if policy.autoAck)               §20.1#9
  9. Realtime         RealtimeBroadcaster.broadcast("inbox","ticket.new")           §19.2
 10. Event log        EventPublisher.publish(ticket.created)                        §17
```

Then a human acts (or, in Semi-Auto/Auto, `AutoSendDecider` decides):

```
ApprovalService.approve → (2-eye? PENDING_SECOND_APPROVAL : PENDING_SEND)
  → DeliveryService.scheduleApprovedSend (held undoWindowSeconds)
  → UndoRegistry (TaskScheduler) fires → MailSender.send → RESOLVED → broadcast
  → undo() before the timer cancels the send and reverts to IN_PROGRESS
```

---

## 5. Data model & migrations

Flyway migrations under `mail-platform/src/main/resources/db/migration`:

| File | Contents |
|---|---|
| `V1__extensions_and_core.sql` | `pgcrypto`, `vector`; `user_account`, `ticket`, `ticket_message` |
| `V2__llm_workflow_audit.sql` | `generation_record`, `approval_record`, `feedback_record`, `incident_record`, `audit_log` (+ **WORM trigger** blocking UPDATE/DELETE) |
| `V3__knowledge_policy_mode.sql` | `category`, `sub_category`, `knowledge_chunk` (pgvector + generated `tsvector` + ivfflat/gin indexes), `prompt_template`, `approval_policy`, `operation_mode_config/history`, `training_example` |
| `V4__seed_taxonomy_policy.sql` | 32 categories, per-category approval policy (incl. `max_mode_allowed` ceilings), MANUAL operation mode for all, 3 seed users |
| `V5__seed_prompts_knowledge.sql` | default compliance-approved prompt template + 7 starter knowledge chunks |

**JSONB strategy:** entity fields use Hibernate-native `@JdbcTypeCode(SqlTypes.JSON)`
on `Map<String,Object>` (no third-party type lib). `ddl-auto: none` — Flyway owns the
schema; Hibernate never mutates it.

**Append-only audit:** `audit_log` has a `BEFORE UPDATE OR DELETE` trigger that raises,
enforcing WORM at the database layer (§16.2), not just in code.

**Key relationships** (§9): `ticket (1)──<(N)` `ticket_message` / `generation_record` /
`approval_record` / `feedback_record` / `incident_record`. `feedback_record (N)──>(1)`
`training_example`. `knowledge_chunk` is independent (RAG corpus).

---

## 6. LLM layer & provider abstraction

`llm/gateway/LlmGateway` is the single inference boundary (§7.2):

```java
GenerationResult generate(GenerationRequest request);   // purpose: CLASSIFY | DRAFT | REFORMAT
String providerName();
```

| Impl | Activation | Behaviour |
|---|---|---|
| `StubLlmGateway` | `app.llm.provider=stub` (default) | Deterministic. `KeywordClassifier` over all 32 categories emits §3.3 JSON; generic grounded drafts. No network. |
| `ClaudeLlmGateway` | `app.llm.provider=claude` | Anthropic **Messages API** via `RestClient`; system/messages split; usage→cost(INR); model id from `app.llm.primary-model`. Runs under the signed **ZDR** contract — inputs are PII-masked before they arrive. |

**Model ids are configuration**, not hard-coded. Set `app.llm.primary-model` to the
latest Claude Sonnet/Opus id available to your account (the design names Sonnet 4.5;
the gateway is agnostic).

**Advisors (`llm/advisors`, §7.6)** run on every draft via `OutputAdvisorChain`:

| Advisor | Effect |
|---|---|
| `PiiLeakAdvisor` | scans output with `PiiDetector`; a leak ⇒ block + incident |
| `GroundingAdvisor` | numeric claims must be supported by retrieved context; low score ⇒ reject |
| `ToneAdvisor` | distressed/angry customers require empathy language |
| `ConfidenceAdvisor` | blends classification confidence + grounding + tone into a calibrated score |

A draft is **accepted** only when PII-safe **and** grounded — encoding §15.2 invariants
“no PII leakage” and “no wrong reply”. Rejected drafts raise an `incident_record`.

---

## 7. PII, advisors & compliance controls

`pii/PiiPatterns` centralises regexes; `PiiMasker` (pre-LLM) and `PiiDetector` (post-LLM):

| Data | Treatment | Where |
|---|---|---|
| 16-digit card | → `****1234` | `maskCards` / `extractCardLast4` |
| CVV / OTP / PIN | stripped to `[*_REDACTED]` | keyword patterns, run first |
| PAN (ABCDE1234F) | `[PAN_REDACTED]` | `PiiPatterns.PAN` |
| Aadhaar / phone / email | redacted tokens | masker |
| Display name / email | `A*** K***`, `a***@domain` | `maskName` / `maskEmail` (UI) |

Masking happens **at ingestion**, before any persistence, log line, or LLM call. The
detector re-scans every outbound draft. `PiiMaskerTest` / `PiiDetectorTest` lock the
behaviour (11 assertions); the integration test confirms it on stored data.

**RBI/DPDP control mapping** is in §16.5 of `v3.md`; the implemented controls are:
tokenisation-at-ingestion, ZDR LLM boundary, append-only audit (DB-enforced), data
residency (all infra on-prem/in-region), prompt hygiene (masked-only), operation-mode
ceiling (`max_mode_allowed`), output PII review, and the manual-override audit trail.

---

## 8. Operation mode, approval & delivery

**Operation mode (§11A).** `OperationModeService.effectiveMode(category)` returns the
configured mode **capped by** `approval_policy.max_mode_allowed` — so Fraud / Legal /
Complaint can never exceed MANUAL regardless of config. `AutoSendDecider` (unit-tested)
turns `(mode, confidence, threshold, twoEye, safetyNet)` into
`AUTO_SEND | HUMAN_REQUIRED | TWO_EYE_REQUIRED`, including the §11A.7 safety nets that
always force a human back into the loop.

**Approval (§11).** `ApprovalService` implements approve / manual / escalate / co-sign /
reject / undo. Every decision writes an `approval_record` + WORM `audit_log`; agent edits
feed `FeedbackService.captureAgentEdit` (the §14 self-learning signal). 2-eye categories
route to `PENDING_SECOND_APPROVAL` and only send on co-sign.

**Delivery & undo (§11.4).** `DeliveryService.scheduleApprovedSend` puts the ticket in
`PENDING_SEND` and schedules the actual send `app.delivery.undo-window-seconds` (default 5)
later via `UndoRegistry` (a `TaskScheduler`). `undo()` cancels the future and reverts to
`IN_PROGRESS`. Auto-acks send immediately.

**State machine (§6.2).** `TicketStateMachine` is the single guard; illegal transitions
throw `BusinessException`. `TicketStateMachineTest` covers the legal lifecycle, undo,
2-eye reject, and rejects illegal moves.

---

## 9. REST & WebSocket API reference

Base path `/api/v1`. All implemented and reachable.

| Method | Path | Purpose |
|---|---|---|
| POST | `/ingestion/simulate` | inject an inbound email, run the full pipeline |
| GET | `/tickets?status=` | list tickets (masked) |
| GET | `/tickets/{id}` | ticket header |
| GET | `/tickets/{id}/messages` | conversation thread |
| GET | `/tickets/{id}/generation` | per-generation telemetry (provider, confidence, cost…) |
| GET | `/tickets/{id}/diff` | AI original vs current draft |
| POST | `/tickets/{id}/approve` | approve & send (`{editedBody?, manualOverride?}`) |
| POST | `/tickets/{id}/manual` | manual reply (`{body}`) |
| POST | `/tickets/{id}/escalate` | escalate up the tier (`{reason}`) |
| POST | `/tickets/{id}/undo` | undo within the window (`{undoToken}`) |
| POST | `/tickets/{id}/co-sign` | 2-eye co-sign |
| POST | `/tickets/{id}/reject` | 2-eye reject (`{reason}`) |
| POST | `/tickets/{id}/reopen` | reopen a closed ticket |
| POST | `/tickets/{id}/csat` | customer CSAT capture (`{score, comment}`) — §14 |
| POST | `/tickets/{id}/resolution` | Resolution Prompt Box → new draft (`{rootCause}`) |
| GET/POST | `/policies` | approval matrix read/edit |
| GET/POST | `/mode` | operation-mode read / set (ceiling-checked) |
| POST | `/mode/promote` | promote a category (Semi-Auto/Auto) + shadow + history — §11A.3 |
| GET | `/mode/readiness/{category}` | promotion-readiness metrics — §11A.3 |
| GET | `/mode/history` | append-only operation-mode change history |
| GET/POST | `/templates` | prompt templates |
| GET | `/incidents?severity=` | open incidents |
| GET | `/training-data` · `/training-data/feedback` | training examples · raw feedback |
| POST | `/training-data/run` | trigger the self-learning cycle — §14.2 |
| GET | `/analytics/overview` · `/analytics/by-category` | live KPIs |
| POST | `/webhook/graph` · `/webhook/graph/lifecycle` | Graph notifications (handshake echoes `validationToken`) |

**WebSocket** (`web/realtime`): `/ws/inbox`, `/ws/approval`, `/ws/incident`,
`/ws/dashboard`. Frames are `{type, payload}` (e.g. `ticket.new`,
`ticket.status_changed`, `approval.2eye_required`).

Errors are RFC-7807 problems via `GlobalExceptionHandler` (404 NotFound, 422 Business,
400 IllegalArgument).

---

## 10. Configuration & profiles

`application.yml` + `application-dev.yml` + `application-docker.yml`. Everything is
env-overridable.

| Key | Default | Meaning |
|---|---|---|
| `app.llm.provider` | `stub` | `stub` \| `claude` |
| `app.llm.primary-model` | `claude-sonnet-4-5` | model id when provider=claude |
| `app.llm.confidence-low-watermark` | `0.60` | below ⇒ human queue (§15.1 #6) |
| `app.graph.enabled` | `false` | false ⇒ stub mail sender |
| `app.redis.enabled` | `false` | idempotency via Redis vs in-memory |
| `app.kafka.enabled` | `false` | event log via Kafka vs Spring events |
| `app.security.mode` | `builtin` | builtin RBAC / permit-all (tests) / oauth2 (external IdP) |
| `app.llm.fallback-to-stub` | `false` | real-LLM-only: failed calls retry, never answered deterministically |
| `app.mailbox.reconcile-cron` | `0 0 */2 * * *` | 2-hourly full-mailbox reliability sweep |
| `app.delivery.undo-window-seconds` | `5` | §11.4 |
| `app.reopen.default-window-days` | `30` | §6.1 default |

**Profiles**
- *(default)* — Postgres only; LLM/Graph stubbed; Redis/Kafka off. Good for `java -jar`.
- `dev` — same, verbose logging; only Postgres required.
- `docker` — points at compose service names; Redis + Kafka **on**; JSON Kafka serializers.

---

## 11. Build, run & Docker

```bash
# Backend only (fast, no Angular)
mvn -DskipUI clean package        # → mail-platform/target/mail-automation-0.1.0.jar
mvn -DskipUI test                 # 31 unit assertions, no external services

# Backend + UI bundled into the JAR
mvn -Pwith-ui clean package       # frontend-maven-plugin builds Angular into static/

# Run locally (needs Postgres+pgvector)
mvn -DskipUI spring-boot:run -Dspring-boot.run.profiles=dev

# Full stack
cp .env.example .env
docker compose up --build         # pgvector, Redis, Kafka, app → http://localhost:8080
```

**Dockerfile** is multi-stage: `maven:3.9-eclipse-temurin-25` builds the JAR (deps cached
via a BuildKit cache mount); `eclipse-temurin:25-jre` runs it as a non-root user with a
TCP `/actuator/health` healthcheck and `-XX:MaxRAMPercentage=75`.

**docker-compose** services: `postgres` (pgvector/pgvector:pg16, healthchecked),
`redis` (7-alpine), `kafka` (apache/kafka:3.8.1, KRaft single node), `app`
(`SPRING_PROFILES_ACTIVE=docker`, waits for healthy deps).

---

## 12. Testing strategy

| Suite | Type | Runs by default? |
|---|---|---|
| `PiiMaskerTest`, `PiiDetectorTest` | pure unit | yes |
| `OutputAdvisorChainTest` | pure unit | yes |
| `TicketStateMachineTest`, `ReopenEvaluatorTest`, `TicketNumberGeneratorTest` | pure unit | yes |
| `AutoSendDeciderTest` | pure unit | yes |
| `PipelineIntegrationTest` | `@SpringBootTest` vs real pgvector | **only when `IT_DB=true`** |

The unit suite needs no external services (fast, deterministic, always green). The
integration test boots the full Spring context (web env = MOCK, no port bind) against a
PostgreSQL+pgvector instance on `localhost:5544` and drives ingest→approve. Run it:

```bash
docker run -d --name pg -e POSTGRES_DB=mailauto -e POSTGRES_USER=mailauto \
  -e POSTGRES_PASSWORD=mailauto -p 5544:5432 pgvector/pgvector:pg16
IT_DB=true mvn -DskipUI test -Dtest=PipelineIntegrationTest
```

**Planned:** Testcontainers to manage the DB automatically in CI; golden-set eval harness
(§14.4); Cypress E2E for the UI.

---

## 13. Frontend (Angular)

`mail-admin-ui/` — Angular 17 standalone components + signals, Tailwind, Angular Material.
Builds to `dist/mail-admin-ui/browser`, which the Maven `with-ui` profile copies into the
JAR’s `static/`. Verified building (`npm run build`, ~103 kB initial transfer).

- `core/api/TicketApiService` — typed REST client.
- `core/realtime/RealtimeService` — `/ws/inbox` → events → refresh.
- `features/inbox` — the §10.3 one-screen inbox: simulate, ticket list, conversation
  thread with the **dashed AI-draft bubble**, Approve/Escalate action bar, Undo, and the
  low-confidence banner (§10.8).

A zero-dependency **fallback console** ships in `mail-platform/src/main/resources/static/index.html`
so even a backend-only JAR serves a working UI that exercises the pipeline.

Remaining §18 routes (approval, resolution, analytics, templates, policies, incidents,
training-data, settings) plug into `app.routes.ts` — the backend endpoints they need
already exist.

---

## 14. Security posture

- **AuthN/Z:** built-in RBAC (interim; external RBAC product replaces it via the same
  username/password/rolename contract). `/api/v1/auth/login` → BCrypt check → stateless
  HMAC token; `RbacFilter` resolves it; route rules gate admin/compliance/audit surfaces;
  `ApprovalService` enforces `min_approver_level` per policy and TECH-only co-sign.
  Roles per §16.6: MONITORING / SEMI_TECH / TECH / COMPLIANCE / ADMIN / AUDITOR
  (demo password `Geniusmail@123`). `oauth2` mode ready for Keycloak/Entra.
- **PII:** masked at ingestion, re-scanned at egress; CVV/OTP/PIN never stored.
- **Audit:** DB-enforced WORM `audit_log`; every approval/override/auto-ack recorded.
- **Transport:** TLS terminates at the edge/ingress; mTLS between services is an infra
  concern (§16.6). CSRF disabled (stateless token API); CORS limited to the Angular dev
  origin.
- **Secrets:** via env / Vault / KMS; `.env` is git-ignored; `.env.example` documents keys.
- **Container:** non-root runtime user.

---

## 15. What is implemented vs stubbed vs pending

**Implemented & exercised (verified live)**
- Modular-monolith skeleton, all functional modules wired.
- Full schema (V1–V5) incl. pgvector, FTS, WORM audit, 32-category + policy seed.
- Pipeline: dedup → mask → thread/reopen → classify → **hybrid dense+FTS RAG** → draft →
  advisors → operation-mode dispatch → auto-ack / auto-send.
- **Operation mode wired end-to-end (§11A):** `AutoDispatchService` auto-sends in
  Semi-Auto/Auto when confident + safe; safety nets (§11A.7) force a human otherwise.
  Verified: General Enquiry (Auto) auto-sends; Card Block (Manual) queues; Fraud is
  ceiling-locked (422 on promote attempt).
- **Category promotion (§11A.3):** `/mode/promote` with 7-day shadow + append-only
  `operation_mode_history`; `/mode/readiness` metrics from the self-tracker.
- Approval workflow (approve/manual/escalate/2-eye/undo) + real 5-second undo window.
- **Multilingual (§13):** script-based language detection + language-aware auto-ack
  (native Hindi, English-with-opener for other scripts). Verified `hi` detection.
- **Self-learning loop (§14):** agent edits captured → weekly cron + on-demand
  `/training-data/run` promotes them to `training_example`. Verified: 1 edit → 1 example.
- **Self-hosted LLM path (Phase 4):** `LocalLlmGateway` (`provider=local`, Ollama/vLLM).
- **Dense RAG (Phase 4):** `EmbeddingGateway` + `EmbeddingBootstrap` embeds the corpus on
  startup; `RagService` fuses pgvector cosine + FTS via Reciprocal Rank Fusion.
- Self-tracker records + incident raising; REST API (§19) + 4 WebSocket channels; KPIs.
- Docker Compose full stack; multi-stage image now **bundles the Angular UI**.
- Angular UI (inbox / dashboard / automation) in the console dark theme + fallback console.

**Stubbed behind interfaces/profiles (swap in, no rewrite)**
- LLM: `StubLlmGateway` ↔ `ClaudeLlmGateway` (`provider=claude`) ↔ `LocalLlmGateway`
  (`provider=local`). Cutover is config-only.
- Mail: `StubMailSender` ↔ `GraphMailSender` (`app.graph.enabled=true` + Azure app).
- Embeddings: `HashingEmbeddingGateway` (deterministic, offline) → BGE-M3 (self-hosted).
- Banking “live data”: `CardBankingService` returns deterministic masked data; becomes
  Feign `@Tool` clients when core-banking access lands.

**Pending (named in v3, not yet built)**
- Graph subscription create/renew + real notification → fetch → ingest.
- Spring Modulith/ArchUnit boundary checks; Resilience4j annotations on the gateways.
- Golden-set eval/CI + A/B testing of prompt-template versions; new-version creation from
  promoted examples (few-shot injection).
- Compliance co-sign on promotion; right-to-erasure job; cold-archive of audit.
- BGE-M3 + reranker; real Qwen weights via vLLM in prod.
- Cypress E2E; Keycloak wiring; Prometheus/Grafana/Loki/Jaeger dashboards.

---

## 16. Roadmap to the remaining phases

| Phase (v3 §21) | Next concrete engineering steps |
|---|---|
| Finish **Phase 0/1** | Graph subscription lifecycle + real ingest; Keycloak + RBAC; ArchUnit; Testcontainers in CI; Prometheus/Grafana dashboards. |
| **Phase 2** | Banking `@Tool` Feign clients (read-only); Resolution Prompt Box UI; 2-eye UI; resilience annotations + fallbacks. |
| **Phase 3** | Per-category reopen tuning; Tier 1.5 languages; CRM language pref; CSAT capture + weekly self-learning cycle. |
| **Phase 4** | Self-hosted Qwen via vLLM behind `LlmGateway` (`local` profile); BGE-M3 embeddings + dense RAG + RRF + reranker; shadow eval vs Claude. |
| **Phase 5/6** | Operation-mode promotion workflow + criteria checks; shadow runs; category-by-category Auto with the “visible-but-disabled” button UX (§11A.4). |

---

## 17. Operational runbook

- **Health:** `GET /actuator/health` (liveness/readiness probes enabled). **Metrics:**
  `/actuator/prometheus`.
- **Logs:** stdout (container) or `/var/log/mail-automation/` under systemd (§4.2).
- **DB migrations:** automatic on boot (Flyway, `baseline-on-migrate`). Roll forward only;
  never edit an applied migration — add `V6__…`.
- **Smoke test after deploy:**
  ```bash
  curl -fsS localhost:8080/actuator/health
  curl -fsS -XPOST localhost:8080/api/v1/ingestion/simulate -H 'Content-Type: application/json' \
    -d '{"from":"a@b.com","fromName":"A","subject":"lost card","body":"my card 4111111111111234 is lost"}'
  curl -fsS localhost:8080/api/v1/tickets
  ```
- **Rollback:** swap the JAR (atomic; UI + backend + migrations are one artifact). DB is
  forward-compatible within a release.
- **Go-live LLM/Graph:** set `app.llm.provider=claude` + `ANTHROPIC_API_KEY`, and
  `app.graph.enabled=true` + Azure app creds; restart.

---

## 18. Decision log (ADRs, condensed)

| # | Decision | Rationale |
|---|---|---|
| 1 | Module parent = `spring-boot-starter-parent` | curated plugin mgmt; fixes Java-25 compiler/surefire/repackage in one place |
| 2 | `ddl-auto: none`, Flyway owns schema | deterministic, reviewable DDL; avoids Hibernate/JSONB validation friction |
| 3 | Native Hibernate JSON (`SqlTypes.JSON`) over a type lib | one fewer dependency; Hibernate 6.6 maps `Map`→`jsonb` |
| 4 | Everything external behind an interface + profile | runs with zero credentials; real impls swap in without business-logic changes |
| 5 | DB-enforced WORM audit trigger | compliance-grade immutability, not just app-level discipline |
| 6 | Stub LLM with a real keyword classifier | the whole pipeline is testable/demoable offline and deterministically |
| 7 | UI profile-gated (`-Pwith-ui`) | fast backend builds; UI bundles only when wanted; no Node needed for backend CI |
| 8 | Integration test gated on `IT_DB` | default `mvn test` stays green without Docker; real-DB proof on demand |

---

## 19. Change log

- **0.6.0** — Usability + governed RAG (client-feedback round):
  - **Repository store separation** — exclude `RedisRepositoriesAutoConfiguration` +
    `@EnableJpaRepositories`; all Spring Data repos are unambiguously JPA (removes the
    `AuditLogRepository` store-ambiguity warning).
  - **Standard filters + pagination** (server-side) on Tickets (`TicketQueryService`,
    JPA Specifications + `/tickets/search` + `/facets`), Mail (`/mailbox/inbox|sent`
    filters), and Audit (`AuditQueryService` dynamic filters + `/audit/facets`) —
    with UI filter bars, facet dropdowns and pagers. `PageResult<T>` envelope.
  - **Governed Knowledge Base** (enterprise RAG, see `docs/rag-knowledge-architecture.md`):
    `knowledge_document` governance unit + status-tagged `knowledge_chunk`;
    `KnowledgeIngestionService` shared core (chunk → embed → version → status → WORM
    audit) used by both the curated UI (`/knowledge`, `/knowledge/upload` with PDFBox
    extraction) and the authoritative bulk ETL (`/knowledge/pipeline-sync`);
    lifecycle DRAFT/ACTIVE/RETIRED with **ACTIVE-only retrieval**; RBAC (ADMIN/
    COMPLIANCE). New Knowledge Base UI screen. Verified live end-to-end.
- **0.5.0** — Architect-review remediation (see docs/requirements-coverage.md):
  - **Transactional integrity:** transactional outbox for all sends (no email inside a
    DB tx); ingestion reworked to compute-then-commit so LLM calls run outside any
    transaction; idempotency released on failure (no silent loss); `@Version`
    optimistic lock + approve status-precondition (no double-send); durable undo +
    stuck-send recovery in the outbox.
  - **2-eye** is a hard gate (distinct approver enforced); **Dispute > ₹50K** forced
    Manual + 2-eye + Tech in code.
  - **Real BGE-M3 embeddings** (TEI) as the default; dimension-flexible column;
    re-embed on model change; graceful FTS fallback when the embedding server is down.
  - **Resilience4j** retry + circuit breaker on LLM calls; **Graph webhook clientState**
    validation.
  - **Compliance:** AES-256-GCM field encryption for customer email + HMAC blind index;
    DPDP right-to-erasure; prod compliance guard (blocks DeepSeek/permit-all/default
    secret in prod) + prod profile with separate management port; logback PII masking.
  - **Governance:** ArchUnit boundary gate + golden-set eval + GitHub Actions CI.
  - **Observability:** correlation-id MDC filter, Prometheus domain gauges, LLM health
    indicator.
  - **UI:** prompt templates now creatable/editable/activatable in-app.
  - Live-verified end-to-end with real DeepSeek at 100% batch classification accuracy.


- **0.4.0** — GENIUSMAIL round (client-feedback):
  - Built-in RBAC: V8 users, HMAC TokenService, login/me API, RbacFilter, route rules,
    min-approver-level + TECH co-sign enforcement. Verified 8/8 enforcement matrix live.
  - Real-LLM-only policy (`fallback-to-stub=false`): failed DeepSeek calls throw; the
    mail stays unread and is retried; 2-hourly reconciliation sweep drains missed mail.
  - `/api/v1/audit` (ADMIN/COMPLIANCE/AUDITOR) over the WORM log.
  - UI rebuilt: banking white/blue/red theme + dark reader switch, GENIUSMAIL branding,
    login page + guard + interceptor, collapsible sidebar, role-filtered menu, five new
    screens (Incidents, Self-Learning, Policies, Templates, Audit), in-app manual
    composer, harness ops ADMIN-only.
- **0.3.0** — DeepSeek + PNB test harness (client-demo round):
  - `DeepSeekLlmGateway` (`provider=deepseek`, OpenAI-compatible, JSON mode for
    classification, cost telemetry) with graceful degradation to the deterministic
    engine when the key is empty/unreachable. **Compliance note:** no ZDR — dev/UAT
    only; prod = ZDR provider or `local` (on-prem Qwen).
  - Dummy Outlook mailbox harness: `MailboxStore` (INBOX/SENT), 100-mail
    `CustomerMailGenerator` (all 32 categories, ground-truth labels, PII tails,
    Hindi, duplicates, thread replies), poller (§5.1), `/api/v1/mailbox/*` API,
    accuracy-scoring pump; Mailbox screen + RAG tile in the UI.
  - PNB RAG corpus (V6, ~32 docs) + PNB-branded prompt template + PNB acks (en/hi).
  - RAG learning loop closed: promoted training examples publish into
    `knowledge_chunk` (source=prior_ticket) with embeddings.
  - **Bugs found by the live 100-mail stress test, fixed + tested:** (1) real LLM
    emitted off-taxonomy labels → taxonomy enumerated in the prompt + `Taxonomy.normalise`
    validation; (2) `count()+1` ticket numbering collided under concurrent
    ingestion → DB sequence `ticket_number_seq` (V7) + serialized mailbox pump.
  - Verified clean run: 100 mails, 96.9% classification accuracy (DeepSeek live),
    28 auto-sent / 63 human / 7 two-eye, 2/2 duplicates caught, 0 errors, 0 raw
    PII stored, Hindi replies, knowledge 40→41 after one self-learning cycle.
  - New doc: `docs/ui-workflow-and-ai-evolution.md` (UI walkthrough, AI-evolution
    flywheel, design review, client demo script). 47 unit tests green.

- **0.2.0** — Phases 2–6 functional build:
  - Operation-mode auto-send wired into the pipeline (`AutoDispatchService`,
    `DeliveryService.autoSend`); Semi-Auto/Auto verified live.
  - Category promotion workflow + `operation_mode_history`; readiness metrics.
  - Multilingual auto-ack (`AckTranslator`) + CSAT endpoint.
  - Self-learning cycle (`SelfLearningService`) → `training_example` promotion.
  - Self-hosted `LocalLlmGateway` (Ollama/vLLM) + embedding gateway + dense pgvector RAG
    (RRF fusion, `EmbeddingBootstrap`).
  - UI rebuilt in the console dark theme (pure Tailwind): inbox / dashboard / automation;
    Docker image now bundles the Angular app. 35 unit tests green.
- **0.1.0** — Phase 0/1 foundation: build + schema; shared/PII; LLM gateway + advisors;
  entities/repos; classification/RAG/generation; ticket lifecycle; approval/mode/delivery;
  ingestion pipeline; REST/WebSocket API; Docker stack; verified pipeline integration test;
  Angular inbox scaffold (builds). All commits are incremental and individually green.
