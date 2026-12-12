package com.bank.mail.rag.embedding;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps {@code knowledge_chunk} embeddings current (§7.3 robustness). Re-embeds any
 * row whose embedding is missing OR was produced by a different model than the
 * active one ({@code embedding_model}) — so switching hashing → BGE-M3, or bumping
 * the BGE version, transparently refreshes the corpus.
 *
 * <p>Runs off the boot thread and retries on a schedule: if the embedding server
 * (TEI/BGE) is still warming up when the app starts, the app boots anyway and the
 * corpus is embedded as soon as the server is reachable. Never crashes startup.
 */
@Component
public class EmbeddingBootstrap {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingBootstrap.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final EmbeddingGateway embedder;
    private final TaskExecutor executor = new SimpleAsyncTaskExecutor("embed-bootstrap-");
    private final AtomicBoolean complete = new AtomicBoolean(false);

    public EmbeddingBootstrap(NamedParameterJdbcTemplate jdbc, EmbeddingGateway embedder) {
        this.jdbc = jdbc;
        this.embedder = embedder;
    }

    /** Poll shortly after boot (and periodically) until the corpus is fully embedded. */
    @Scheduled(initialDelay = 4000, fixedDelay = 30000)
    public void ensureEmbeddings() {
        if (complete.get()) {
            return;
        }
        executor.execute(this::embedStale);
    }

    private synchronized void embedStale() {
        String model = embedder.modelName();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, content FROM knowledge_chunk "
                        + "WHERE embedding IS NULL OR embedding_model IS DISTINCT FROM :model",
                new MapSqlParameterSource("model", model));
        if (rows.isEmpty()) {
            complete.set(true);
            return;
        }
        int embedded = 0;
        for (Map<String, Object> row : rows) {
            try {
                float[] vec = embedder.embed(String.valueOf(row.get("content")));
                jdbc.update("UPDATE knowledge_chunk SET embedding = CAST(:vec AS vector), embedding_model = :model "
                                + "WHERE id = :id",
                        new MapSqlParameterSource()
                                .addValue("vec", Vectors.toLiteral(vec))
                                .addValue("model", model)
                                .addValue("id", row.get("id")));
                embedded++;
            } catch (Exception e) {
                // Embedding server not ready yet — stop this pass, retry on next tick.
                log.warn("Embedding server unavailable ({}); {} chunk(s) embedded, will retry", e.getMessage(), embedded);
                return;
            }
        }
        log.info("Embedded {} knowledge chunk(s) with {}", embedded, model);
        if (embedded == rows.size()) {
            complete.set(true);
        }
    }
}
