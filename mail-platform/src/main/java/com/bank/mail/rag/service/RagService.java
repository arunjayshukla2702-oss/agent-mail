package com.bank.mail.rag.service;

import com.bank.mail.rag.domain.KnowledgeChunkResult;
import com.bank.mail.rag.embedding.EmbeddingGateway;
import com.bank.mail.rag.embedding.Vectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Knowledge grounding (§7.3). <b>Hybrid retrieval</b>: dense (pgvector cosine over
 * {@code embedding}) fused with lexical (Postgres full-text over {@code content_tsv})
 * via Reciprocal Rank Fusion. Falls back to category recency if a query is empty.
 */
@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);
    private static final int RRF_K = 60;

    private static final String FTS_SQL = """
            SELECT content, source, source_ref,
                   ts_rank(content_tsv, plainto_tsquery('simple', :q)) AS score
            FROM knowledge_chunk
            WHERE status = 'ACTIVE'
              AND content_tsv @@ plainto_tsquery('simple', :q)
              AND (CAST(:cat AS varchar) IS NULL OR category_code = CAST(:cat AS varchar)
                   OR category_code IS NULL)
            ORDER BY score DESC
            LIMIT :k
            """;

    private static final String DENSE_SQL = """
            SELECT content, source, source_ref,
                   1 - (embedding <=> CAST(:vec AS vector)) AS score
            FROM knowledge_chunk
            WHERE status = 'ACTIVE'
              AND embedding IS NOT NULL
              AND (CAST(:cat AS varchar) IS NULL OR category_code = CAST(:cat AS varchar)
                   OR category_code IS NULL)
            ORDER BY embedding <=> CAST(:vec AS vector)
            LIMIT :k
            """;

    private static final String CATEGORY_FALLBACK_SQL = """
            SELECT content, source, source_ref, 0.1 AS score
            FROM knowledge_chunk
            WHERE status = 'ACTIVE'
              AND (CAST(:cat AS varchar) IS NULL OR category_code = CAST(:cat AS varchar))
            ORDER BY created_at DESC
            LIMIT :k
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final EmbeddingGateway embedder;

    public RagService(NamedParameterJdbcTemplate jdbc, EmbeddingGateway embedder) {
        this.jdbc = jdbc;
        this.embedder = embedder;
    }

    /** Top-k grounding chunks for a query, fusing dense + lexical, biased to the ticket's category. */
    public List<KnowledgeChunkResult> retrieve(String query, String categoryCode, int k) {
        int pool = Math.max(k, 10);
        List<KnowledgeChunkResult> lexical = lexical(query, categoryCode, pool);
        List<KnowledgeChunkResult> dense = dense(query, categoryCode, pool);

        List<KnowledgeChunkResult> fused = reciprocalRankFusion(List.of(lexical, dense), k);
        if (!fused.isEmpty()) {
            return fused;
        }
        return jdbc.query(CATEGORY_FALLBACK_SQL, params(query, categoryCode, k), this::map);
    }

    private List<KnowledgeChunkResult> lexical(String query, String categoryCode, int k) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return jdbc.query(FTS_SQL, params(query, categoryCode, k), this::map);
    }

    private List<KnowledgeChunkResult> dense(String query, String categoryCode, int k) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        try {
            // Embedding the query (embedding server call) is inside the guard: if the
            // server is down we degrade to lexical FTS instead of failing ingestion.
            String vec = Vectors.toLiteral(embedder.embed(query));
            MapSqlParameterSource p = new MapSqlParameterSource()
                    .addValue("vec", vec)
                    .addValue("cat", categoryCode)
                    .addValue("k", k);
            return jdbc.query(DENSE_SQL, p, this::map);
        } catch (Exception e) {
            // Embedding server unreachable / no embeddings yet → lexical-only grounding.
            log.debug("Dense retrieval unavailable ({}); falling back to lexical FTS", e.getMessage());
            return List.of();
        }
    }

    /** Merge ranked lists by RRF: score(d) = Σ 1/(K + rank_i(d)); keep the best content once. */
    private List<KnowledgeChunkResult> reciprocalRankFusion(List<List<KnowledgeChunkResult>> lists, int k) {
        Map<String, Double> scores = new LinkedHashMap<>();
        Map<String, KnowledgeChunkResult> byContent = new LinkedHashMap<>();
        for (List<KnowledgeChunkResult> list : lists) {
            for (int rank = 0; rank < list.size(); rank++) {
                KnowledgeChunkResult r = list.get(rank);
                scores.merge(r.content(), 1.0 / (RRF_K + rank + 1), Double::sum);
                byContent.putIfAbsent(r.content(), r);
            }
        }
        List<KnowledgeChunkResult> merged = new ArrayList<>();
        scores.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(k)
                .forEach(e -> {
                    KnowledgeChunkResult base = byContent.get(e.getKey());
                    merged.add(new KnowledgeChunkResult(base.content(), base.source(), base.sourceRef(),
                            round(e.getValue())));
                });
        return merged;
    }

    private KnowledgeChunkResult map(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new KnowledgeChunkResult(rs.getString("content"), rs.getString("source"),
                rs.getString("source_ref"), rs.getDouble("score"));
    }

    private MapSqlParameterSource params(String query, String categoryCode, int k) {
        return new MapSqlParameterSource()
                .addValue("q", query == null ? "" : query)
                .addValue("cat", categoryCode)
                .addValue("k", k);
    }

    private double round(double v) {
        return Math.round(v * 100000.0) / 100000.0;
    }
}
