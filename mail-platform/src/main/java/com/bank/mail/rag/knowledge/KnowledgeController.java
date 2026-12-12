package com.bank.mail.rag.knowledge;

import com.bank.mail.rag.knowledge.KnowledgeIngestionService.IngestRequest;
import com.bank.mail.shared.security.CurrentUserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Governed Knowledge Base admin API (§7.3). Reads are open to authenticated staff;
 * writes (ingest/upload/activate/retire/pipeline-sync) are gated to ADMIN/COMPLIANCE
 * in SecurityConfig and fully audited. This is the <b>curation</b> surface; bulk
 * authoritative loading uses {@code /pipeline-sync} from the ETL.
 */
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

    private final KnowledgeIngestionService ingestion;
    private final DocumentTextExtractor extractor;
    private final CurrentUserService currentUser;

    public KnowledgeController(KnowledgeIngestionService ingestion, DocumentTextExtractor extractor,
                              CurrentUserService currentUser) {
        this.ingestion = ingestion;
        this.extractor = extractor;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<KnowledgeDocument> list(@RequestParam(required = false) String status) {
        return ingestion.list(status);
    }

    @GetMapping("/{id}/chunks")
    public List<Map<String, Object>> chunks(@PathVariable UUID id) {
        return ingestion.chunks(id);
    }

    /** Add a document by pasted text (governed curation). */
    @PostMapping
    public KnowledgeDocument create(@RequestBody CreateRequest req) {
        return ingestion.ingest(new IngestRequest(req.title(), req.categoryCode(), req.language(),
                "manual", req.sourceRef(), req.content(), req.activateNow(),
                req.effectiveDate() == null || req.effectiveDate().isBlank() ? null : LocalDate.parse(req.effectiveDate())),
                currentUser.currentUserOr(null));
    }

    /** Upload a document file (.pdf/.txt/.md/.csv) — text is extracted server-side, then chunked + embedded. */
    @PostMapping("/upload")
    public KnowledgeDocument upload(@RequestParam("file") MultipartFile file,
                                    @RequestParam(required = false) String title,
                                    @RequestParam(required = false) String categoryCode,
                                    @RequestParam(defaultValue = "en") String language,
                                    @RequestParam(defaultValue = "false") boolean activateNow) {
        String text = extractor.extract(file);
        String docTitle = title != null && !title.isBlank() ? title : file.getOriginalFilename();
        return ingestion.ingest(new IngestRequest(docTitle, categoryCode, language, "upload",
                file.getOriginalFilename(), text, activateNow, null), currentUser.currentUserOr(null));
    }

    @PostMapping("/{id}/activate")
    public KnowledgeDocument activate(@PathVariable UUID id) {
        return ingestion.activate(id, currentUser.currentUserOr(null));
    }

    @PostMapping("/{id}/retire")
    public KnowledgeDocument retire(@PathVariable UUID id) {
        return ingestion.retire(id, currentUser.currentUserOr(null));
    }

    /** Authoritative bulk ingest from the source-of-truth ETL pipeline. */
    @PostMapping("/pipeline-sync")
    public Map<String, Object> pipelineSync(@RequestBody List<IngestRequest> batch) {
        int n = ingestion.pipelineSync(batch, currentUser.currentUserOr(null));
        return Map.of("ingested", n);
    }

    public record CreateRequest(String title, String categoryCode, String language, String sourceRef,
                                String content, boolean activateNow, String effectiveDate) { }
}
