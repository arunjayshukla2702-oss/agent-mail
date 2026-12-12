package com.bank.mail.rag.knowledge;

import com.bank.mail.rag.embedding.EmbeddingGateway;
import com.bank.mail.rag.embedding.Vectors;
import com.bank.mail.shared.exception.BusinessException;
import com.bank.mail.shared.exception.NotFoundException;
import com.bank.mail.tracker.service.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The single governed core for RAG knowledge ingestion (§7.3). Both entry points —
 * the curated admin UI and the authoritative bulk pipeline — call this service, so
 * chunking, embedding, versioning, lifecycle and audit are identical and controlled.
 * Nothing is embedded client-side; retrieval only ever sees ACTIVE chunks.
 */
@Service
public class KnowledgeIngestionService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeIngestionService.class);

    private final KnowledgeDocumentRepository documents;
    private final KnowledgeChunker chunker;
    private final EmbeddingGateway embedder;
    private final NamedParameterJdbcTemplate jdbc;
    private final AuditService auditService;

    public KnowledgeIngestionService(KnowledgeDocumentRepository documents, KnowledgeChunker chunker,
                                     EmbeddingGateway embedder, NamedParameterJdbcTemplate jdbc,
                                     AuditService auditService) {
        this.documents = documents;
        this.chunker = chunker;
        this.embedder = embedder;
        this.jdbc = jdbc;
        this.auditService = auditService;
    }

    public record IngestRequest(String title, String categoryCode, String language, String source,
                                String sourceRef, String content, boolean activateNow,
                                LocalDate effectiveDate) { }

    /** Governed ingestion: persist the document, chunk, embed, and index the chunks. */
    @Transactional
    public KnowledgeDocument ingest(IngestRequest req, UUID actor) {
        if (req.content() == null || req.content().isBlank()) {
            throw new BusinessException("Document content is empty");
        }
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setTitle(req.title() == null || req.title().isBlank() ? "Untitled document" : req.title().trim());
        doc.setCategoryCode(blankToNull(req.categoryCode()));
        doc.setLanguage(req.language() == null || req.language().isBlank() ? "en" : req.language());
        doc.setSource(req.source() == null ? "upload" : req.source());
        doc.setSourceRef(blankToNull(req.sourceRef()));
        doc.setEffectiveDate(req.effectiveDate());
        doc.setContent(req.content());
        doc.setCreatedBy(actor);
        boolean active = req.activateNow();
        doc.setStatus(active ? KnowledgeDocument.Status.ACTIVE.name() : KnowledgeDocument.Status.DRAFT.name());
        if (active) {
            doc.setActivatedBy(actor);
            doc.setActivatedAt(Instant.now());
        }
        doc = documents.save(doc);

        List<String> chunks = chunker.chunk(req.content());
        for (String chunk : chunks) {
            insertChunk(doc, chunk);
        }
        doc.setChunkCount(chunks.size());
        documents.save(doc);

        auditService.record(actor, "user", "KNOWLEDGE_INGEST", "knowledge_document", doc.getId().toString(),
                Map.of("title", doc.getTitle(), "source", doc.getSource(), "chunks", chunks.size(),
                        "status", doc.getStatus()));
        log.info("Ingested knowledge document '{}' ({} chunks, status {})",
                doc.getTitle(), chunks.size(), doc.getStatus());
        return doc;
    }

    /** Bulk path shared with the authoritative ETL pipeline — same governed core. */
    @Transactional
    public int pipelineSync(List<IngestRequest> batch, UUID actor) {
        int count = 0;
        for (IngestRequest r : batch) {
            IngestRequest pipelineReq = new IngestRequest(r.title(), r.categoryCode(), r.language(),
                    "pipeline", r.sourceRef(), r.content(), true, r.effectiveDate());
            ingest(pipelineReq, actor);
            count++;
        }
        return count;
    }

    @Transactional
    public KnowledgeDocument activate(UUID id, UUID actor) {
        KnowledgeDocument doc = require(id);
        doc.setStatus(KnowledgeDocument.Status.ACTIVE.name());
        doc.setActivatedBy(actor);
        doc.setActivatedAt(Instant.now());
        doc.setRetiredAt(null);
        documents.save(doc);
        setChunkStatus(id, KnowledgeDocument.Status.ACTIVE.name());
        auditService.record(actor, "user", "KNOWLEDGE_ACTIVATE", "knowledge_document", id.toString(),
                Map.of("title", doc.getTitle()));
        return doc;
    }

    @Transactional
    public KnowledgeDocument retire(UUID id, UUID actor) {
        KnowledgeDocument doc = require(id);
        doc.setStatus(KnowledgeDocument.Status.RETIRED.name());
        doc.setRetiredAt(Instant.now());
        documents.save(doc);
        setChunkStatus(id, KnowledgeDocument.Status.RETIRED.name());
        auditService.record(actor, "user", "KNOWLEDGE_RETIRE", "knowledge_document", id.toString(),
                Map.of("title", doc.getTitle()));
        return doc;
    }

    @Transactional(readOnly = true)
    public List<KnowledgeDocument> list(String status) {
        return status == null || status.isBlank()
                ? documents.findTop500ByOrderByCreatedAtDesc()
                : documents.findByStatusOrderByCreatedAtDesc(status.toUpperCase());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> chunks(UUID documentId) {
        return jdbc.queryForList(
                "SELECT content, status, (embedding IS NOT NULL) AS embedded, embedding_model "
                        + "FROM knowledge_chunk WHERE document_id = :id ORDER BY created_at",
                new MapSqlParameterSource("id", documentId));
    }

    private void insertChunk(KnowledgeDocument doc, String content) {
        String vec = null;
        String model = null;
        try {
            vec = Vectors.toLiteral(embedder.embed(content));
            model = embedder.modelName();
        } catch (Exception e) {
            // Embedding server unavailable → store the chunk without a vector; FTS still
            // grounds it and EmbeddingBootstrap back-fills the embedding later.
            log.warn("Embedding unavailable for a chunk of '{}'; stored for FTS + later back-fill", doc.getTitle());
        }
        String sql = "INSERT INTO knowledge_chunk "
                + "(content, embedding, embedding_model, category_code, language, source, source_ref, "
                + " effective_date, document_id, status) VALUES "
                + "(:content, " + (vec == null ? "NULL" : "CAST(:vec AS vector)") + ", :model, :cat, :lang, "
                + ":source, :ref, :eff, :docId, :status)";
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("content", content)
                .addValue("model", model)
                .addValue("cat", doc.getCategoryCode())
                .addValue("lang", doc.getLanguage())
                .addValue("source", doc.getSource())
                .addValue("ref", doc.getSourceRef() == null ? "kb/" + doc.getId() : doc.getSourceRef())
                .addValue("eff", doc.getEffectiveDate() == null ? null : java.sql.Date.valueOf(doc.getEffectiveDate()))
                .addValue("docId", doc.getId())
                .addValue("status", doc.getStatus());
        if (vec != null) {
            p.addValue("vec", vec);
        }
        jdbc.update(sql, p);
    }

    private void setChunkStatus(UUID documentId, String status) {
        jdbc.update("UPDATE knowledge_chunk SET status = :status WHERE document_id = :id",
                new MapSqlParameterSource().addValue("status", status).addValue("id", documentId));
    }

    private KnowledgeDocument require(UUID id) {
        return documents.findById(id).orElseThrow(() -> new NotFoundException("Knowledge document not found: " + id));
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
