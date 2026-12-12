package com.bank.mail.feedback.api;

import com.bank.mail.feedback.domain.TrainingExample;
import com.bank.mail.feedback.service.FeedbackService;
import com.bank.mail.feedback.service.SelfLearningService;
import com.bank.mail.tracker.domain.FeedbackRecord;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Training-data + self-learning API (§14, §19.1 /training-data). */
@RestController
@RequestMapping("/api/v1/training-data")
public class TrainingDataController {

    private final FeedbackService feedbackService;
    private final SelfLearningService selfLearningService;

    public TrainingDataController(FeedbackService feedbackService, SelfLearningService selfLearningService) {
        this.feedbackService = feedbackService;
        this.selfLearningService = selfLearningService;
    }

    /** Feedback signals not yet promoted to training examples. */
    @GetMapping("/feedback")
    public List<FeedbackRecord> unusedFeedback() {
        return feedbackService.unusedForTraining();
    }

    /** Approved training examples (§14.2). */
    @GetMapping
    public List<TrainingExample> examples() {
        return selfLearningService.examples();
    }

    /** Trigger the self-learning cycle on demand (§14.2). */
    @PostMapping("/run")
    public Map<String, Object> run() {
        int promoted = selfLearningService.promoteAgentEdits();
        return Map.of("promoted", promoted);
    }
}
