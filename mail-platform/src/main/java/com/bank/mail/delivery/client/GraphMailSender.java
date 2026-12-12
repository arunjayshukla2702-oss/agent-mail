package com.bank.mail.delivery.client;

import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Microsoft Graph {@code sendMail} (§5, §19.3). Activated with
 * {@code app.graph.enabled=true} + an Azure AD app registration. Uses the
 * client-credentials flow to obtain an application token for the shared mailbox.
 *
 * <p>Kept deliberately compact: token acquisition + a single POST. Subscription
 * lifecycle, attachments and retry/backoff are layered on in the ingestion module
 * and Resilience4j respectively.
 */
@Component
@ConditionalOnProperty(name = "app.graph.enabled", havingValue = "true")
public class GraphMailSender implements MailSender {

    private static final Logger log = LoggerFactory.getLogger(GraphMailSender.class);

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final RestClient graph = RestClient.create();
    private final RestClient login = RestClient.create();

    public GraphMailSender(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    @Override
    public String send(String to, String subject, String body, String conversationId) {
        String token = acquireToken();
        String mailbox = props.getGraph().getMailbox();

        ObjectNode message = mapper.createObjectNode();
        ObjectNode msg = message.putObject("message");
        msg.put("subject", subject);
        ObjectNode bodyNode = msg.putObject("body");
        bodyNode.put("contentType", "Text");
        bodyNode.put("content", body);
        ObjectNode recipient = msg.putArray("toRecipients").addObject().putObject("emailAddress");
        recipient.put("address", to);
        message.put("saveToSentItems", true);

        graph.post()
                .uri("https://graph.microsoft.com/v1.0/users/{mailbox}/sendMail", mailbox)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(message.toString())
                .retrieve()
                .toBodilessEntity();

        String messageId = "graph-" + UUID.randomUUID();
        log.info("Sent mail via Graph to {} (mailbox {})", to, mailbox);
        return messageId;
    }

    private String acquireToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", props.getGraph().getClientId());
        form.add("client_secret", props.getGraph().getClientSecret());
        form.add("scope", "https://graph.microsoft.com/.default");
        form.add("grant_type", "client_credentials");

        var response = login.post()
                .uri("https://login.microsoftonline.com/{tenant}/oauth2/v2.0/token", props.getGraph().getTenantId())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(com.fasterxml.jackson.databind.JsonNode.class);
        return response == null ? "" : response.path("access_token").asText();
    }
}
