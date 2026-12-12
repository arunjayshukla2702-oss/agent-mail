# GENIUSMAIL — Credit Card Mail AI Automation

> An AI assistant that reads every customer email about their credit card, classifies it
> (32-category taxonomy), drafts a grounded reply, and routes it through a human-approval
> workflow before it is sent — with full audit, PII masking, RBAC and RBI-aligned compliance.

**Sign in:** professional banking UI (white/blue/red, light + dark reader switch) with a
built-in RBAC login (interim — the external RBAC product replaces it later using the same
username/password/rolename contract). Demo users, password `Geniusmail@123`:

| Username | Role | What they can do |
|---|---|---|
| `monitoring` | MONITORING | Review queue, approve low/medium categories, escalate |
| `semitech` | SEMI_TECH | + higher categories, Resolution Prompt Box |
| `tech` | TECH | + all categories, 2-eye co-sign |
| `compliance` | COMPLIANCE | Policies, templates, mode promotion, self-learning, audit |
| `admin` | ADMIN | Everything incl. mailbox test harness |
| `auditor` | AUDITOR | Read-only + full audit trail |

This repository implements the system described in [`v3.md`](v3.md) as a **single-deployable
modular monolith** (Spring Boot 3 backend + Angular UI bundled into one fat JAR) backed by
PostgreSQL + pgvector, Redis and Kafka. See [`technical-complete-track.md`](technical-complete-track.md)
for the complete technical record, and
[`docs/ui-workflow-and-ai-evolution.md`](docs/ui-workflow-and-ai-evolution.md) for the UI
walkthrough, the AI-evolution flywheel, the design review and the client demo script.

**Test harness:** a dummy Outlook shared mailbox (`support.cards@pnb.bank`) generates 100
realistic PNB customer mails across all 32 categories (with ground-truth labels) and drains
them through the full pipeline — reporting classification accuracy, auto-send split and
dedup catches. UI → **📬 Mailbox** → *Generate 100* → *Process now*. The RAG ships with a
~32-document PNB policy corpus and grows automatically from agent-approved resolutions.

**LLM providers** (config-only switch): `stub` (offline) · `deepseek` (dev/UAT — degrades
gracefully without a key; **no ZDR contract**, masked data only) · `claude` (ZDR) ·
`local` (on-prem Qwen/vLLM — full data sovereignty for production). LLM calls are wrapped
in Resilience4j retry + circuit breaker.

**Embeddings:** real **BGE-M3** (self-hosted via Hugging Face Text-Embeddings-Inference) is
the default RAG embedder; the corpus re-embeds automatically on a model change, and
retrieval degrades to full-text search if the embedding server is unavailable. The bge-m3
service needs ~4-8 GB RAM — run it with `docker compose --profile embeddings up`.

**Security & compliance:** built-in RBAC (6 roles), AES-256-GCM field encryption for
customer email (+ HMAC blind index for thread matching), DPDP right-to-erasure, append-only
WORM audit, transactional outbox (no send inside a DB transaction), PII masking at every
layer + logback masking, and a production compliance guard. See
[`docs/requirements-coverage.md`](docs/requirements-coverage.md) for the architect-review
remediation status.

---

## What is built (Phases 0–6, functionally)

| Area | Status |
|---|---|
| Modular-monolith package structure | ✅ |
| Full DB schema (Flyway migrations, §8/§9/§11A/§12) + 32-category seed | ✅ |
| Ingestion (Graph webhook + `/simulate` endpoint) | ✅ |
| PII masking + leak detection (unit-tested) | ✅ |
| LLM gateway: **stub** ↔ Claude (ZDR) ↔ **local (Ollama/vLLM)** — config-only cutover | ✅ |
| Classification → **hybrid dense+FTS RAG** → generation + safety advisors | ✅ |
| Ticket state machine + reopen logic (unit-tested) | ✅ |
| Approval workflow (approve / manual / escalate / undo / 2-eye co-sign) | ✅ |
| **Operation Mode auto-send** (Manual / Semi-Auto / Auto) wired into the pipeline | ✅ |
| **Category promotion** + 7-day shadow + append-only mode history + readiness metrics | ✅ |
| Delivery with real 5-second undo window | ✅ |
| **Multilingual** language detection + language-aware auto-ack (§13) | ✅ |
| **Self-learning loop**: agent edits → weekly cycle → training examples (§14) | ✅ |
| Self-tracker records + CSAT + incident raising | ✅ |
| REST API (§19) + WebSocket channels + live KPIs | ✅ |
| **Built-in RBAC** (6 roles, HMAC tokens, min-approver-level enforced per policy) | ✅ |
| **GENIUSMAIL UI**: banking theme, light/dark switch, collapsible nav, login, 10 screens (Mailbox / Tickets / Dashboard / Incidents / Automation / Self-Learning / Policies / Templates / **Knowledge Base** / Audit) | ✅ |
| **Standard filters + pagination** on Tickets, Mail and Audit (server-side, facet dropdowns) | ✅ |
| **Governed Knowledge Base** (RAG corpus): add/upload docs → chunk → embed → DRAFT/ACTIVE/RETIRED lifecycle, RBAC + audit, ACTIVE-only retrieval; bulk ETL path (`/knowledge/pipeline-sync`). See [`docs/rag-knowledge-architecture.md`](docs/rag-knowledge-architecture.md) | ✅ |
| **Real-LLM-only policy**: failed DeepSeek calls retry (mail stays unread); 2-hourly reconciliation sweep | ✅ |
| Docker Compose full stack (Postgres/pgvector, Redis, Kafka, app) | ✅ |

See [`docs/requirements-coverage.md`](docs/requirements-coverage.md) for the honest
section-by-section audit of v3.md requirements vs what is implemented.

Manual → Semi-Auto → Auto is wired end-to-end: in Semi-Auto/Auto the pipeline auto-sends a
confident, PII-safe, grounded reply; safety nets (§11A.7) and the policy ceiling
(`max_mode_allowed` — e.g. Fraud/Legal) always keep a human in the loop.

The real **Microsoft Graph** and **Anthropic Claude** (and self-hosted **Qwen/BGE-M3**)
integrations are isolated behind interfaces and Spring profiles. The default build ships
deterministic stubs so the whole pipeline runs end-to-end locally with **no external
credentials**. Swap in the real implementations by activating the profiles + supplying
credentials. See [`technical-complete-track.md`](technical-complete-track.md) §15 for the
exact implemented-vs-stubbed-vs-pending breakdown.

---

## Quick start

### Option A — Docker (everything, recommended)

```bash
cp .env.example .env          # adjust if you like; works out of the box
docker compose up --build     # Postgres+pgvector, Redis, Kafka, and the app
# UI + API:        http://localhost:8080
# Health:          http://localhost:8080/actuator/health
```

### Option B — Local backend only (no Docker)

Requires a running PostgreSQL with the `vector` extension. Then:

```bash
cd mail-platform
mvn -DskipUI spring-boot:run -Dspring-boot.run.profiles=dev
```

The `dev` profile disables Redis/Kafka (uses in-process fallbacks) so you only need Postgres.

### Build the deployable fat JAR

```bash
mvn -DskipUI clean package          # backend only (fast, no Angular build)
mvn -Pwith-ui clean package         # backend + Angular UI bundled into the JAR
java -jar mail-platform/target/mail-automation-*.jar
```

### Run the tests

```bash
mvn -DskipUI test                   # fast unit tests, no external services needed
```

---

## Try the pipeline (no credentials needed)

With the app running, inject a fake inbound email and watch it flow through
ingestion → PII masking → classification → generation → ticket creation:

```bash
curl -s -X POST http://localhost:8080/api/v1/ingestion/simulate \
  -H 'Content-Type: application/json' \
  -d '{
    "from": "asha.kumar@example.com",
    "fromName": "Asha Kumar",
    "subject": "My card was stolen yesterday",
    "body": "Hi, my credit card ending 1234 was stolen yesterday evening. Please block it. My PAN is ABCDE1234F."
  }' | jq .

# Then list tickets:
curl -s http://localhost:8080/api/v1/tickets | jq .
```

---

## Repository layout

```
mail-automation/
├── pom.xml                 Maven parent (aggregates UI build + backend)
├── mail-platform/          Spring Boot backend (the deployable)
├── mail-admin-ui/          Angular 17 UI scaffold (bundled into the JAR)
├── docker-compose.yml      Full local stack
├── Dockerfile              Multi-stage build → fat JAR
├── v3.md                   Product/design source of truth
├── technical-complete-track.md   Complete technical record
└── docs/                   ADRs and supporting docs
```

See [`technical-complete-track.md`](technical-complete-track.md) for module-by-module detail,
the data model, API reference, configuration, and the roadmap to the remaining phases.
