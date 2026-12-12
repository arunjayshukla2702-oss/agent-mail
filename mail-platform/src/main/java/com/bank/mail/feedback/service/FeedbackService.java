package com.bank.mail.feedback.service;

import com.bank.mail.shared.util.Hashing;
import com.bank.mail.tracker.domain.FeedbackRecord;
import com.bank.mail.tracker.repository.FeedbackRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Captures self-learning signals (§14.1). The most important Phase-1 signal is the
 * agent edit on an AI draft — original vs edited body + a diff summary.
 */
@Service
public class FeedbackService {

    private final FeedbackRecordRepository repository;

    public FeedbackService(FeedbackRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public FeedbackRecord captureAgentEdit(UUID ticketId, UUID generationId, UUID approvalId,
                                           UUID agentId, String originalBody, String editedBody) {
        Map<String, Object> signal = new HashMap<>();
        signal.put("original_hash", Hashing.sha256(originalBody));
        signal.put("edited_body", editedBody);
        signal.put("changed", !equalsNormalised(originalBody, editedBody));
        signal.put("diff_summary", diffSummary(originalBody, editedBody));

        FeedbackRecord record = new FeedbackRecord();
        record.setTicketId(ticketId);
        record.setGenerationId(generationId);
        record.setApprovalId(approvalId);
        record.setSource("agent_edit");
        record.setSignalType("draft_edit");
        record.setSignalValue(signal);
        record.setCapturedBy(agentId);
        return repository.save(record);
    }

    @Transactional
    public FeedbackRecord captureCsat(UUID ticketId, UUID agentId, int score, String comment) {
        FeedbackRecord record = new FeedbackRecord();
        record.setTicketId(ticketId);
        record.setSource("customer_csat");
        record.setSignalType("csat");
        record.setSignalValue(Map.of("score", score, "comment", comment == null ? "" : comment));
        record.setCapturedBy(agentId);
        return repository.save(record);
    }

    @Transactional(readOnly = true)
    public List<FeedbackRecord> unusedForTraining() {
        return repository.findByUsedInTrainingAtIsNull();
    }

    private boolean equalsNormalised(String a, String b) {
        return norm(a).equals(norm(b));
    }

    private String norm(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private String diffSummary(String original, String edited) {
        int o = norm(original).length();
        int e = norm(edited).length();
        if (equalsNormalised(original, edited)) {
            return "no change";
        }
        int delta = e - o;
        return (delta >= 0 ? "+" : "") + delta + " chars vs draft";
    }
}
