# RAG Knowledge Ingestion — Architecture Decision

> **Question posed:** *For a production-grade RAG system, is data upload through the
> UI actually required? Evaluate from a real-world enterprise architecture
> perspective and implement the most appropriate approach.*

## Short answer

**UI upload is appropriate — but only as a _governed curation_ surface, never as the
primary path for authoritative knowledge.** In a regulated bank, the RAG corpus
directly shapes customer-facing AI replies, so knowledge is a **controlled change**:
versioned, reviewable, auditable, and reversible. The right design is **two ingestion
sources sharing one governed core**, with a strict lifecycle and ACTIVE-only
retrieval. That is what is implemented here.

## Why "just let admins upload files" is the wrong default

| Concern (enterprise / RBI-DPDP) | Why ad-hoc UI upload fails it |
|---|---|
| **Provenance & reproducibility** | Authoritative policy/regulatory text must be traceable to a source of truth and rebuildable. A file dragged into a browser has no lineage. |
| **Governance / four-eyes** | Anything that changes what the AI tells customers needs review + approval, not a single click. |
| **Poisoning / integrity** | An unreviewed upload can inject wrong or malicious guidance into every future reply. |
| **Versioning & rollback** | Policies change; you must retire the old version and prove which version grounded a given reply on a given date. |
| **Consistency of processing** | Chunking + embedding must be identical for every document; client-side or ad-hoc processing drifts. |

## The implemented architecture

```
            ┌──────────────────────────────┐        ┌──────────────────────────────┐
            │  Authoritative BULK path     │        │  Curated UI path             │
            │  (source of truth: S3 /      │        │  (COMPLIANCE / ADMIN)        │
            │   SharePoint / Git → ETL)    │        │  add FAQ, correct a snippet, │
            │  POST /knowledge/pipeline-   │        │  retire stale content        │
            │  sync  (source='pipeline')   │        │  POST /knowledge  ·  /upload │
            └──────────────┬───────────────┘        └───────────────┬──────────────┘
                           │                                        │
                           └──────────────┐          ┌──────────────┘
                                          ▼          ▼
                           ┌─────────────────────────────────────────┐
                           │   KnowledgeIngestionService (ONE core)   │
                           │   extract → chunk → embed (BGE-M3) →      │
                           │   version → status → AUDIT                │
                           └───────────────────┬─────────────────────┘
                                               ▼
                 knowledge_document (governance unit)  ──<  knowledge_chunk (status-tagged)
                                               │
                                               ▼
                 RagService retrieval  →  WHERE status = 'ACTIVE'  (dense + FTS + RRF)
```

### Lifecycle (governance unit = `knowledge_document`)

`DRAFT → ACTIVE → RETIRED`. Chunks inherit the document's status. **Retrieval filters
`status = 'ACTIVE'`**, so drafts and retired content can never ground a customer
reply. Activation and retirement are RBAC-gated (COMPLIANCE/ADMIN) and written to the
append-only WORM audit log (`KNOWLEDGE_INGEST` / `KNOWLEDGE_ACTIVATE` /
`KNOWLEDGE_RETIRE`).

### What each path is for

- **`POST /knowledge/pipeline-sync`** — the authoritative bulk path. A scheduled ETL
  (from the bank's document management system / object store / Git repo) posts batches;
  they ingest as `source='pipeline'`, versioned, activated. This is where policy and
  regulatory corpora belong. The endpoint exists and shares the exact same core; wiring
  it to a specific store (S3/SharePoint) is an infra connector, not new logic.
- **`POST /knowledge` (paste) and `POST /knowledge/upload` (PDF/txt/md/csv)** — the
  governed curation surface for ops/compliance to add a targeted FAQ or correct a
  snippet, or upload a single policy PDF. Text is extracted server-side (Apache PDFBox),
  chunked and embedded by the same core — **never client-side**.

### Processing details

- **Chunking** — paragraph-aware packing to ~900 chars with ~150-char overlap
  (`KnowledgeChunker`), deterministic.
- **Embedding** — real **BGE-M3** (1024-dim, multilingual) via the self-hosted
  embeddings service; if the embedding server is unavailable a chunk is still stored and
  grounded by full-text search, and `EmbeddingBootstrap` back-fills the vector later.
- **Retrieval** — hybrid dense (pgvector cosine) + lexical (Postgres FTS) fused by
  Reciprocal Rank Fusion, scoped to ACTIVE chunks and biased to the ticket category.

## Decision

Implement the **governed core + two sources + lifecycle + ACTIVE-only retrieval**.
Keep UI upload for curation (with RBAC + audit + versioning); make the pipeline the
authoritative bulk path. This satisfies enterprise provenance, governance, integrity,
versioning and consistency requirements without blocking day-to-day ops curation.

## Not yet wired (documented follow-ups)

- Concrete ETL connector to a specific source of truth (S3/SharePoint/Git) — the
  ingest endpoint and core are ready; only the fetch/schedule adapter remains.
- Optional compliance **two-step approval** on activation (author ≠ approver), mirroring
  the ticket 2-eye gate.
- Re-embed job on embedding-model change (the `embedding_model` column already tracks
  which model produced each vector, so a model upgrade can target only stale chunks).
