package com.bank.mail.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Strongly-typed binding for the {@code app.*} configuration tree (see application.yml).
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Redis redis = new Redis();
    private final Kafka kafka = new Kafka();
    private final Security security = new Security();
    private final Llm llm = new Llm();
    private final Graph graph = new Graph();
    private final Delivery delivery = new Delivery();
    private final Reopen reopen = new Reopen();
    private final Mailbox mailbox = new Mailbox();
    private final Rag rag = new Rag();

    public Redis getRedis() { return redis; }
    public Kafka getKafka() { return kafka; }
    public Security getSecurity() { return security; }
    public Llm getLlm() { return llm; }
    public Graph getGraph() { return graph; }
    public Delivery getDelivery() { return delivery; }
    public Reopen getReopen() { return reopen; }
    public Mailbox getMailbox() { return mailbox; }
    public Rag getRag() { return rag; }

    /** RAG / embedding settings (§7.3). */
    public static class Rag {
        /** bge (real BGE-M3 via a text-embeddings server) | hashing (offline dev/tests only). */
        private String embeddingProvider = "bge";
        private String embeddingBaseUrl = "http://embeddings:80";   // TEI service (docker-compose)
        private String embeddingModel = "bge-m3";
        private int embeddingDim = 1024;

        public String getEmbeddingProvider() { return embeddingProvider; }
        public void setEmbeddingProvider(String v) { this.embeddingProvider = v; }
        public String getEmbeddingBaseUrl() { return embeddingBaseUrl; }
        public void setEmbeddingBaseUrl(String v) { this.embeddingBaseUrl = v; }
        public String getEmbeddingModel() { return embeddingModel; }
        public void setEmbeddingModel(String v) { this.embeddingModel = v; }
        public int getEmbeddingDim() { return embeddingDim; }
        public void setEmbeddingDim(int v) { this.embeddingDim = v; }
    }

    public static class Redis {
        private boolean enabled = false;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Kafka {
        private boolean enabled = false;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Security {
        /** permit-all (tests/dev) | builtin (interim RBAC) | oauth2 (external IdP later). */
        private String mode = "builtin";
        private boolean permitAll = false;   // legacy flag; superseded by mode
        private String tokenSecret = "change-me-genius-mail-demo-secret-0123456789";
        private int tokenTtlMinutes = 480;
        /** AES-256 field-encryption key (Base64 32 bytes, or any passphrase). From Vault/KMS in prod. */
        private String fieldKey = "Z2VuaXVzbWFpbC1kZW1vLWZpZWxkLWtleS0zMmJ5dGUh";

        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public boolean isPermitAll() { return permitAll || "permit-all".equals(mode); }
        public void setPermitAll(boolean permitAll) { this.permitAll = permitAll; }
        public String getTokenSecret() { return tokenSecret; }
        public void setTokenSecret(String tokenSecret) { this.tokenSecret = tokenSecret; }
        public int getTokenTtlMinutes() { return tokenTtlMinutes; }
        public void setTokenTtlMinutes(int tokenTtlMinutes) { this.tokenTtlMinutes = tokenTtlMinutes; }
        public String getFieldKey() { return fieldKey; }
        public void setFieldKey(String fieldKey) { this.fieldKey = fieldKey; }
    }

    public static class Llm {
        private String provider = "stub";
        private String primaryModel = "claude-sonnet-4-5";
        private String fallbackModel = "claude-haiku-4-5";
        private String anthropicApiKey = "";
        private String localBaseUrl = "http://localhost:11434";   // Ollama/vLLM (Phase 4)
        private String deepseekApiKey = "";
        private String deepseekBaseUrl = "https://api.deepseek.com";
        private String deepseekModel = "deepseek-chat";
        /**
         * When false (default), a failed real-LLM call throws instead of degrading to
         * the deterministic engine — the mail stays unread and is retried on the next
         * poll (§15.1 #1). Set true only as an explicit ops decision.
         */
        private boolean fallbackToStub = false;
        private int maxOutputTokens = 1024;
        private BigDecimal confidenceLowWatermark = new BigDecimal("0.60");

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getPrimaryModel() { return primaryModel; }
        public void setPrimaryModel(String primaryModel) { this.primaryModel = primaryModel; }
        public String getFallbackModel() { return fallbackModel; }
        public void setFallbackModel(String fallbackModel) { this.fallbackModel = fallbackModel; }
        public String getAnthropicApiKey() { return anthropicApiKey; }
        public void setAnthropicApiKey(String anthropicApiKey) { this.anthropicApiKey = anthropicApiKey; }
        public String getLocalBaseUrl() { return localBaseUrl; }
        public void setLocalBaseUrl(String localBaseUrl) { this.localBaseUrl = localBaseUrl; }
        public String getDeepseekApiKey() { return deepseekApiKey; }
        public void setDeepseekApiKey(String deepseekApiKey) { this.deepseekApiKey = deepseekApiKey; }
        public String getDeepseekBaseUrl() { return deepseekBaseUrl; }
        public void setDeepseekBaseUrl(String deepseekBaseUrl) { this.deepseekBaseUrl = deepseekBaseUrl; }
        public String getDeepseekModel() { return deepseekModel; }
        public void setDeepseekModel(String deepseekModel) { this.deepseekModel = deepseekModel; }
        public boolean isFallbackToStub() { return fallbackToStub; }
        public void setFallbackToStub(boolean fallbackToStub) { this.fallbackToStub = fallbackToStub; }
        public int getMaxOutputTokens() { return maxOutputTokens; }
        public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }
        public BigDecimal getConfidenceLowWatermark() { return confidenceLowWatermark; }
        public void setConfidenceLowWatermark(BigDecimal v) { this.confidenceLowWatermark = v; }
    }

    public static class Graph {
        private boolean enabled = false;
        private String tenantId = "";
        private String clientId = "";
        private String clientSecret = "";
        private String mailbox = "support.cards@bank.com";
        /** Secret echoed by Graph in every notification; used to authenticate webhooks (§5.4). */
        private String webhookClientState = "";

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getTenantId() { return tenantId; }
        public void setTenantId(String tenantId) { this.tenantId = tenantId; }
        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getClientSecret() { return clientSecret; }
        public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
        public String getMailbox() { return mailbox; }
        public void setMailbox(String mailbox) { this.mailbox = mailbox; }
        public String getWebhookClientState() { return webhookClientState; }
        public void setWebhookClientState(String v) { this.webhookClientState = v; }
    }

    public static class Delivery {
        private int undoWindowSeconds = 5;
        private int relayBatch = 20;       // outbox rows dispatched per relay tick
        public int getUndoWindowSeconds() { return undoWindowSeconds; }
        public void setUndoWindowSeconds(int v) { this.undoWindowSeconds = v; }
        public int getRelayBatch() { return relayBatch; }
        public void setRelayBatch(int relayBatch) { this.relayBatch = relayBatch; }
    }

    public static class Reopen {
        private int defaultWindowDays = 30;
        public int getDefaultWindowDays() { return defaultWindowDays; }
        public void setDefaultWindowDays(int v) { this.defaultWindowDays = v; }
    }

    /** Dummy Outlook shared-mailbox settings (test harness; active while Graph is disabled). */
    public static class Mailbox {
        private boolean stubEnabled = true;
        private long pollMs = 15000;      // §5.1 polling fallback cadence (fast for demo)
        private int batchSize = 10;       // mails ingested per poll cycle

        public boolean isStubEnabled() { return stubEnabled; }
        public void setStubEnabled(boolean stubEnabled) { this.stubEnabled = stubEnabled; }
        public long getPollMs() { return pollMs; }
        public void setPollMs(long pollMs) { this.pollMs = pollMs; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
    }
}
