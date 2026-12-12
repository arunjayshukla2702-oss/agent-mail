package com.bank.mail.ingestion.api;

import com.bank.mail.ingestion.domain.InboundEmail;
import com.bank.mail.ingestion.domain.IngestionResult;
import com.bank.mail.ingestion.service.IngestionService;
import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/**
 * Graph webhooks (§19.3) and a developer "simulate" endpoint (§20.1) that injects
 * an inbound email so the whole pipeline can be exercised without Microsoft Graph.
 */
@RestController
public class IngestionController {

    private static final Logger log = LoggerFactory.getLogger(IngestionController.class);

    private final IngestionService ingestionService;
    private final AppProperties props;
    private final ObjectMapper mapper;

    public IngestionController(IngestionService ingestionService, AppProperties props, ObjectMapper mapper) {
        this.ingestionService = ingestionService;
        this.props = props;
        this.mapper = mapper;
    }

    /** Graph change-notification handshake + new-mail notifications (§5.4). */
    @PostMapping("/api/webhook/graph")
    public ResponseEntity<String> graphWebhook(@RequestParam(value = "validationToken", required = false) String token,
                                               @RequestBody(required = false) String payload) {
        if (token != null) {
            // Graph subscription validation handshake — echo the token within 10s.
            return ResponseEntity.ok(token);
        }
        // §5.4/§E fix: authenticate the notification by the clientState we set at
        // subscription time before doing any work. Reject forged/unsigned callbacks.
        if (!clientStateValid(payload)) {
            log.warn("Rejected Graph webhook with invalid clientState");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        // Full notification processing (fetch message via Graph, then ingest) is wired
        // in the `graph` profile. Always 202 within 500ms (§5.4).
        log.debug("Graph notification received ({} bytes)", payload == null ? 0 : payload.length());
        return ResponseEntity.accepted().build();
    }

    private boolean clientStateValid(String payload) {
        String expected = props.getGraph().getWebhookClientState();
        if (expected == null || expected.isBlank()) {
            // No secret configured (e.g. Graph disabled / dev) — accept, since the
            // dummy mailbox harness is the ingestion source, not this webhook.
            return true;
        }
        if (payload == null || payload.isBlank()) {
            return false;
        }
        try {
            JsonNode root = mapper.readTree(payload);
            for (JsonNode notification : root.path("value")) {
                if (!expected.equals(notification.path("clientState").asText(null))) {
                    return false;
                }
            }
            return root.path("value").isArray() && !root.path("value").isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    @PostMapping("/api/webhook/graph/lifecycle")
    public ResponseEntity<Void> graphLifecycle(@RequestBody(required = false) String payload) {
        log.debug("Graph lifecycle notification received");
        return ResponseEntity.accepted().build();
    }

    /** Inject a fake inbound email and run the full pipeline (no credentials needed). */
    @PostMapping("/api/v1/ingestion/simulate")
    public IngestionResult simulate(@RequestBody SimulateRequest request) {
        InboundEmail email = new InboundEmail(
                request.from(),
                request.fromName() == null ? "Customer" : request.fromName(),
                request.subject() == null ? "(no subject)" : request.subject(),
                request.body(),
                request.conversationId() == null ? "sim-" + UUID.randomUUID() : request.conversationId(),
                request.internetMessageId() == null ? "sim-msg-" + UUID.randomUUID() : request.internetMessageId(),
                Instant.now());
        return ingestionService.ingest(email);
    }

    /** Simulate request payload. */
    public record SimulateRequest(
            @NotBlank @Email String from,
            String fromName,
            String subject,
            @NotBlank String body,
            String conversationId,
            String internetMessageId) {
    }
}
