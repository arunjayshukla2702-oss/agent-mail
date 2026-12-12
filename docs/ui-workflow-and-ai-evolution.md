# GENIUSMAIL — UI Workflow & AI Evolution Guide

> How to operate the platform screen-by-screen, how a customer email becomes a
> resolved ticket, how the AI (classification + RAG) gets smarter every week, and
> the design review for the client presentation.
>
> Companion documents: [`v3.md`](../v3.md) (product design),
> [`technical-complete-track.md`](../technical-complete-track.md) (engineering record).

---

## 1. The one-paragraph story (tell the client this first)

A customer emails `support.cards@pnb.bank`. Within seconds the platform masks all
PII, classifies the email into one of 32 credit-card categories, retrieves the
relevant PNB policy from its knowledge base (RAG), and drafts a grounded reply.
Depending on the category's **operation mode**, the reply is either auto-sent
(high-confidence, low-risk categories) or queued for a human agent who approves,
edits, or escalates it — with a 5-second undo, a two-person rule for fraud/legal,
and an append-only audit of every action. Every human correction is harvested:
approved resolutions flow back into the knowledge base, so **the system answers
the next similar email better than the last one**.

---

## 1A. Signing in, roles & the shell (GENIUSMAIL round)

- **Login** — professional banking screen (white/blue/red; light + dark reader switch,
  persisted per browser). Demo users, password `Geniusmail@123`:
  `monitoring` · `semitech` · `tech` · `compliance` · `admin` · `auditor`.
  This is the interim built-in RBAC; the external RBAC product replaces it later using
  the same username/password/rolename contract — the UI does not change.
- **Shell** — GENIUSMAIL header (health badge, theme toggle, user chip + logout) and a
  **collapsible sidebar** (☰) for a full-width work area. The menu is role-filtered:
  operators see Mailbox/Tickets/Dashboard/Incidents; TECH/COMPLIANCE/ADMIN additionally
  see Automation & Self-Learning; Policies/Audit appear for COMPLIANCE/AUDITOR/ADMIN;
  Templates for COMPLIANCE/ADMIN.
- **What roles enforce (backend, not just menu-hiding):** anonymous requests are 403;
  mode/policy/template/self-learning changes need ADMIN or COMPLIANCE; the mailbox test
  harness (seed/process/clear) is ADMIN-only; the audit trail is ADMIN/COMPLIANCE/AUDITOR;
  and approvals check the **policy's minimum approver level** — e.g. MONITORING approving a
  fraud-tier ticket is rejected with "requires TECH approval authority", and 2-eye co-sign
  is TECH-only.
- **Manual replies** compose **inside the ticket screen** (inline composer with
  Send/Cancel) — nothing opens in browser dialogs.
- **Reliability pulls** — the mailbox is drained incrementally every 15 s (keeps the
  <30 s ack SLA) plus a **full reconciliation sweep every 2 hours** that re-scans the
  whole mailbox for anything missed or failed. A failed LLM call leaves the mail
  **unread** so it is retried automatically — the system never answers with a canned
  deterministic draft (real-LLM-only policy).

## 2. UI workflow — screen by screen

### 2.1 📬 Mailbox (`/mailbox`) — the front door

Simulates the Outlook shared mailbox (Microsoft Graph replaces this in production
with zero changes to the rest of the system).

| Element | What it does |
|---|---|
| **Generate 100 customer mails** | Seeds realistic PNB customer emails across all 32 categories — including PII-laden bodies, Hindi mails, exact duplicates and follow-up replies |
| **Process all now** | Drains the inbox through the full AI pipeline synchronously |
| *(background)* | A poller also drains 10 mails every 15s — the §5.1 polling model |
| **Last processing run** | The scorecard: processed / auto-sent / human queue / 2-eye queue / duplicates caught / **classification accuracy** vs ground truth |
| **Inbox** | Customer mail with read/unread state and the intended category label |
| **Sent by platform** | Every ack, auto-send and approved reply the system dispatched |

**Demo flow:** Generate 100 → Process now → read the scorecard → open Tickets.

### 2.2 📥 Tickets (`/inbox`) — the agent's workbench

One screen, one decision (§10.1). Left rail lists tickets (priority pills, status);
the detail pane shows:

1. **Header pills** — ticket number, masked customer (`A*** K***`), category,
   priority, operation mode, status.
2. **AI Analysis card** — calibrated confidence, sentiment, language, card last-4.
   Below 80% a warning banner demands careful review.
3. **Conversation thread** — customer messages (masked), the **dashed indigo
   bubble** = AI draft pending review, solid = sent.
4. **Resolution Prompt Box** (Semi-Tech/Tech only) — agent types a plain-English
   root cause; the AI reformats it into an on-brand customer reply.
5. **Action bar** — `Approve & Send` (5-second undo countdown), `Manual`,
   `Escalate`, `Reopen`; CSAT stars appear once resolved.

**The agent's day:** open ticket → read AI analysis → read draft → (optionally
edit) → Approve. Editing is not friction — **edits are the training signal**.

### 2.3 📊 Dashboard (`/dashboard`) — the health view

KPIs (tickets, resolved, LLM generations, cost ₹) plus the **RAG knowledge tile**:
total knowledge chunks and — the number to watch over weeks — *how many were
learned from resolved tickets*. Status bars and per-category volumes reveal
workload mix.

### 2.4 ⚙️ Automation (`/automation`) — the autonomy console

Per-category **Manual / Semi-Auto / Auto** controls (§11A):

- **Set / Promote** — promotion starts a 7-day shadow window and writes an
  append-only history row (who, when, why).
- **Readiness check** — hard gates from the self-tracker: zero hallucination /
  wrong-send / PII-leak incidents, SLA breach rate < 1%.
- **Ceiling lock** — Fraud, >₹50K disputes, legal, complaints are *physically*
  blocked from Auto (`max_mode_allowed`); the API returns 422. Compliance sets
  this once.
- **Run self-learning cycle** — triggers the weekly harvest on demand (see §3).

---

## 3. How the AI evolves over time (the flywheel)

```
 customer mail ──► classify ──► RAG retrieve ──► draft ──► human review
      ▲                            ▲                            │
      │                            │                       edit + approve
      │                            │                            │
      │                    knowledge_chunk ◄── training_example ◄┘
      │                    (source=prior_ticket)   (weekly self-learning)
      └──────────────── better replies next time ◄──┘
```

### 3.1 The signals collected automatically (§14.1)

| Signal | Table | Meaning |
|---|---|---|
| Agent edits a draft | `feedback_record` (agent_edit) | "The AI's answer was wrong *in this way*" — the highest-value signal |
| CSAT stars | `feedback_record` (customer_csat) | Did the customer accept the outcome |
| Customer re-replies | reopen/append events | Negative signal — the reply didn't land |
| Advisor rejections | `incident_record` | Hallucination / PII-leak near-misses |

### 3.2 The weekly cycle (automated, Mondays 02:00 — or on demand)

1. Unused `agent_edit` feedback is reviewed: only *changed* drafts qualify.
2. Each becomes a `training_example`: masked customer input + the agent-approved
   reply, tagged with category/language/quality.
3. **Each example is also published into the RAG corpus** as a `prior_ticket`
   knowledge chunk with an embedding. From that moment, a similar future email
   retrieves the *human-approved* resolution as grounding — this is the concrete
   mechanism by which "RAG gets smarter time to time".
4. Dashboard's *learned from resolved tickets* counter ticks up; edit-rate per
   category should trend down week over week.

### 3.3 The autonomy ladder (months, per category)

| Stage | Gate | Human role |
|---|---|---|
| **Manual** (all categories start here) | — | Approves every reply |
| **Semi-Auto** | Edit rate falling, CSAT ≥ 4.2, no incidents | Reviews only low-confidence drafts |
| **Auto** | 90-day metrics + compliance sign-off + 7-day shadow | Monitors; one-click manual override |
| **Never-Auto** | Fraud / legal / large disputes | Always in the loop (policy ceiling) |

### 3.4 Model evolution (quarterly)

- **Prompt templates** are DB-versioned; new versions add the best training
  examples as few-shot guidance, run against a golden set, and A/B before rollout.
- **LLM provider is a config switch** (`APP_LLM_PROVIDER`): `deepseek` today →
  `claude` (ZDR) or `local` (on-prem Qwen via vLLM) without code changes. The
  same golden set decides upgrades on evidence, not vibes.
- **Embeddings**: the deterministic offline embedder is swapped for BGE-M3
  (multilingual, semantically strong) behind the same interface; re-embedding the
  corpus is one startup pass.

### 3.5 What to measure weekly (§14.5)

Edit rate ↓ · CSAT ↑ · classification accuracy per category (balanced) ·
auto-send share ↑ · incidents = 0 · cost/email ↓ · knowledge-from-tickets ↑.

---

## 4. RAG contents (PNB corpus)

Seeded via migration `V6`: ~32 PNB credit-card documents — hotlisting (1800 180
2345, PNB ONE), green-PIN, schedule of charges (annual/late/cash-advance/forex,
GST), EMI & balance-transfer terms, RBI rules embedded in policy (zero-liability
fraud reporting, 7-working-day card closure, ₹5,000 contactless limit), grievance
escalation path up to the RBI Ombudsman, product line (RuPay Platinum/Select,
Visa Classic→Signature), plus FAQ-style chunks. Retrieval is **hybrid**: dense
(pgvector cosine) + lexical (Postgres FTS), fused via Reciprocal Rank Fusion,
filtered by the ticket's category.

> ⚠️ This is a **representative demo corpus**. Before production, replace it with
> the verified PNB MITC, schedule of charges and product T&Cs (same table, same
> pipeline — the app re-embeds automatically on startup).

---

## 5. Design review — is the system logical? (pre-client honesty check)

### 5.1 What is sound and demonstrable ✅

1. **Correct trust boundary.** PII is masked *before* storage, logging or any LLM
   call, and every outbound draft is re-scanned. Verified live: card→`****1234`,
   PAN/phone/CVV redacted in the stored thread.
2. **Human-in-the-loop is structural, not decorative.** The state machine cannot
   send without either an approval record or an auto-send decision that passed
   confidence + safety gates; fraud/legal are ceiling-locked away from autonomy.
3. **Defense in depth on quality.** Grounding advisor (numeric claims must exist
   in retrieved policy), PII-leak advisor, tone advisor, calibrated confidence —
   a rejected draft raises an incident instead of reaching a customer.
4. **Provider portability is real.** Stub → DeepSeek → Claude → on-prem is a
   `.env` change; verified by running the same pipeline on two providers today.
5. **Graceful degradation.** LLM down / no key → deterministic engine keeps
   acks + queueing alive (tagged `deepseek-fallback` in the audit trail).
6. **The learning loop is closed**, not aspirational: edits → training examples
   → RAG chunks → measurably different retrieval next run.
7. **Audit-grade record.** WORM audit log enforced by a DB trigger; every LLM
   call stored with prompt hash, tokens, cost, confidence, latency.

### 5.2 Found during this test round (and already fixed) 🔧

- A real LLM invented off-taxonomy labels (`"REWARDS"`), which silently poisoned
  category-filtered RAG and policy lookups. Fixed: the 32 codes are enumerated in
  the prompt **and** the answer is validated/repaired (`Taxonomy.normalise`),
  with unit tests. *Lesson worth telling the client: validation belongs on every
  LLM boundary.*

### 5.3 Known gaps to state honestly before production ⚠️

| Gap | Impact | Plan |
|---|---|---|
| **DeepSeek has no ZDR contract / India localization** | RBI outsourcing + DPDP risk for a bank | Dev/UAT only (masked data). Prod: ZDR-contracted provider or on-prem `local` profile — a config switch |
| Real Microsoft Graph subscription flow unbuilt | Demo uses the stub mailbox | Isolated behind `MailSender`/webhook endpoints; Azure AD app + subscription renewal is the remaining work |
| Auth is permit-all in dev | No RBAC enforcement yet | Keycloak/Entra via existing OAuth2 resource-server config before any shared deployment |
| Deterministic hashing embedder | Weaker semantic recall than a real model | Swap to BGE-M3 (same interface); corpus re-embeds on startup |
| Demo PNB corpus | Representative, not verified | Load official PNB MITC/SoC documents |
| Golden-set eval + A/B not yet wired to CI | Prompt changes unscored | Phase item; `training_example` table already feeds it |
| Single-node in-memory mailbox/idempotency fallback | Fine for demo | Redis path already used in Docker profile |

**Verdict:** the architecture is logically consistent with v3 and safe to present:
every claim in the demo script below is executable live.

---

## 6. Client demo script (10 minutes)

1. **Mailbox** → *Generate 100 customer mails* → point out PII in raw bodies,
   Hindi mails, duplicate pair. → *Process all now.*
2. Read the scorecard aloud: accuracy, auto-sent vs human queue, duplicates
   caught, 2-eye queue. Open **Sent** — show Hindi ack + PNB-grounded replies.
3. **Tickets**: open a stolen-card ticket — masked thread, AI analysis, dashed
   draft grounded in PNB hotlisting policy. Edit one sentence → Approve → show
   the 5-second undo → resolved.
4. Open a **fraud** ticket → Approve → show it park in *pending second approval*
   (two-person rule). Try promoting FRAUD to Auto in **Automation** → 422
   ceiling block. Compliance smiles.
5. **Automation** → run self-learning → **Dashboard** → the RAG counter ticked
   up: "your team's best answers become the system's knowledge."
6. Close on the ladder: Manual today → Semi-Auto per category on evidence →
   Auto with shadow runs — and fraud/legal never leave human hands.

---

## 7. Operating cadence after go-live

| Cadence | Ritual |
|---|---|
| Daily | Scan incidents (should be 0), SLA board, low-confidence queue depth |
| Weekly | Self-learning run review: what got promoted, edit-rate trend per category |
| Monthly | Readiness review → propose Semi-Auto/Auto promotions to compliance |
| Quarterly | Golden-set eval → provider/model/prompt upgrade decisions |
