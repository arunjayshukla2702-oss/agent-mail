# जीनियसमेल (GENIUSMAIL) — AI क्रेडिट कार्ड ईमेल ऑटोमेशन

> **एक AI असिस्टेंट जो क्रेडिट कार्ड से जुड़ी हर ग्राहक की ईमेल पढ़ता है, समझता है, जवाब का ड्राफ्ट तैयार करता है, और भेजने से पहले इंसान की मंजूरी लेता है — पूरी ऑडिट, PII मास्किंग, RBAC और RBI कंप्लायंस के साथ।**

---

## विषय सूची

1. [उत्पाद परिचय](#1-उत्पाद-परिचय)
2. [सिस्टम आर्किटेक्चर](#2-सिस्टम-आर्किटेक्चर)
3. [मॉड्यूल विवरण — हर कंपोनेंट कैसे काम करता है](#3-मॉड्यूल-विवरण)
4. [डेटाबेस स्कीमा](#4-डेटाबेस-स्कीमा)
5. [एंड-टू-एंड पाइपलाइन](#5-एंड-टू-एंड-पाइपलाइन)
6. [UI स्क्रीन और फ्रंटएंड](#6-ui-स्क्रीन-और-फ्रंटएंड)
7. [सिक्योरिटी और कंप्लायंस](#7-सिक्योरिटी-और-कंप्लायंस)
8. [डिप्लॉयमेंट](#8-डिप्लॉयमेंट)
9. [API रेफरेंस](#9-api-रेफरेंस)

---

## 1. उत्पाद परिचय

### GENIUSMAIL क्या है?

GENIUSMAIL एक AI-संचालित ईमेल ऑटोमेशन प्लेटफॉर्म है जो PNB क्रेडिट कार्ड टीम के लिए बनाया गया है। यह हर ग्राहक की ईमेल को 32 कैटेगरी में क्लासिफाई करता है, AI ड्राफ्ट तैयार करता है, और तीन ऑपरेशन मोड (Manual → Semi-Auto → Auto) के जरिए जवाब भेजता है।

### मुख्य विशेषताएं

| विशेषता                                  | विवरण                                                                                    |
| ---------------------------------------- | ---------------------------------------------------------------------------------------- |
| **32-कैटेगरी टैक्सोनॉमी**                | हर ईमेल Card Block, Fraud, Dispute, Reward Points जैसी 32 कैटेगरी में क्लासिफाई होती है  |
| **AI ड्राफ्ट जनरेशन**                    | Claude/DeepSeek/Qwen LLM से ग्राउंडेड जवाब तैयार होता है                                 |
| **PII मास्किंग**                         | PAN, Aadhaar, CVV, फोन नंबर — सब कुछ LLM को भेजने से पहले मास्क होता है                  |
| **ह्यूमन अप्रूवल वर्कफ्लो**              | Monitoring → Semi-Tech → Tech — तीन लेवल का एस्कलेशन                                     |
| **2-Eye रिव्यू**                         | Fraud और बड़े Dispute के लिए दो अप्रूवर्स की मंजूरी अनिवार्य                             |
| **5-सेकंड Undo विंडो**                   | गलती से Approve करने पर 5 सेकंड के अंदर रद्द कर सकते हैं                                 |
| **ऑटो-सेंड (Auto Mode)**                 | जिन कैटेगरी में AI 90%+ कॉन्फिडेंट है, वहां बिना इंसान के जवाब भेजता है                  |
| **मल्टीलिंगुअल**                         | English, Hindi, Tamil, Telugu, Bengali, Marathi, Gujarati                                |
| **सेल्फ-लर्निंग**                        | एजेंट के एडिट से AI हर हफ्ते सीखता है और बेहतर होता है                                   |
| **RAG (Retrieval-Augmented Generation)** | PNB पॉलिसी डॉक्यूमेंट्स, FAQs, और पुराने हल किए गए टिकट से AI के जवाब ग्राउंडेड होते हैं |
| **WORM ऑडिट लॉग**                        | 7 साल का इम्यूटेबल ऑडिट ट्रेल — कोई एंट्री डिलीट या अपडेट नहीं हो सकती                   |

---

## 2. सिस्टम आर्किटेक्चर

### डिप्लॉयमेंट मॉडल — सिंगल JAR

GENIUSMAIL एक **मॉड्यूलर मोनोलिथ** है — एक ही JAR फाइल जिसमें Spring Boot बैकएंड + Angular UI + Flyway माइग्रेशन सब कुछ शामिल है।

```
┌──────────────────────────────────────────────────────────────┐
│  ON-PREM SERVER (बैंक का अपना इंफ्रास्ट्रक्चर)               │
│                                                              │
│  mail-automation-X.Y.Z.jar                                   │
│  ┌────────────────────────────────────────────────────────┐  │
│  │  Embedded Tomcat (Spring Boot)                        │  │
│  │  ┌───────────┐  ┌──────────────────────────────────┐  │  │
│  │  │ /api/*    │  │ /* (Angular UI + static files)   │  │  │
│  │  │ REST API  │  │ Angular SPA bundle               │  │  │
│  │  │ + WebSocket│ │ src/main/resources/static/       │  │  │
│  │  └───────────┘  └──────────────────────────────────┘  │  │
│  │                                                        │  │
│  │  ingestion → classification → generation → approval    │  │
│  │  → delivery → tracker → feedback                       │  │
│  └────────────────────────────────────────────────────────┘  │
│                          │                                   │
│     ┌──────────┐   ┌──────────┐   ┌───────────┐            │
│     │PostgreSQL│   │  Redis   │   │  Kafka    │            │
│     │+ pgvector│   │ (cache)  │   │ (events)  │            │
│     └──────────┘   └──────────┘   └───────────┘            │
│                                                              │
│     External: Microsoft Graph API + Anthropic/DeepSeek API   │
└──────────────────────────────────────────────────────────────┘
```

### पैकेज स्ट्रक्चर (मॉड्यूल मैप)

```
com.bank.mail/
├── MailApplication.java          ← main class, @EnableScheduling
├── ingestion/                    ← मॉड्यूल 1: ईमेल इनजेशन
│   ├── api/                      ← REST कंट्रोलर (webhook + /simulate)
│   ├── domain/                   ← InboundEmail, IngestionResult
│   ├── mailbox/                  ← MailboxStore, MailboxPoller, CustomerMailGenerator
│   └── service/                  ← IngestionService (पाइपलाइन ऑर्केस्ट्रेटर)
├── classification/               ← मॉड्यूल 2: 32-कैटेगरी क्लासिफिकेशन
│   ├── domain/                   ← ClassificationResult, Taxonomy (32 categories)
│   └── service/                  ← ClassificationService
├── banking/                      ← मॉड्यूल 3: कार्ड सिस्टम से लाइव डेटा
│   ├── domain/                   ← CardStatus, LimitInfo, Transaction
│   └── tools/                    ← CardBankingService (@Tool methods)
├── rag/                          ← मॉड्यूल 4: RAG — नॉलेज रिट्रीवल
│   ├── domain/                   ← KnowledgeChunkResult
│   ├── embedding/                ← EmbeddingGateway, EmbeddingBootstrap, Vectors
│   ├── knowledge/                ← KnowledgeApiService (UI से नॉलेज अपलोड)
│   └── service/                  ← RagService (hybrid dense+FTS retrieval)
├── llm/                          ← मॉड्यूल 5: LLM प्रोवाइडर + एडवाइजर्स
│   ├── gateway/                  ← LlmGateway, StubLlmGateway, ClaudeLlmGateway,
│   │                                DeepSeekLlmGateway, LocalLlmGateway
│   └── advisors/                 ← PiiLeakAdvisor, GroundingAdvisor, ToneAdvisor,
│                                    ConfidenceAdvisor, OutputAdvisorChain
├── generation/                   ← मॉड्यूल 6: AI ड्राफ्ट जनरेशन
│   ├── api/                      ← TemplateController, ResolutionController
│   ├── domain/                   ← PromptTemplate, GenerationOutcome
│   ├── repository/               ← PromptTemplateRepository
│   └── service/                  ← GenerationService
├── ticket/                       ← मॉड्यूल 7: टिकट लाइफसाइकिल
│   ├── api/                      ← TicketController + DTOs
│   ├── domain/                   ← Ticket, TicketMessage, TicketStatus, Priority, Level
│   ├── repository/               ← TicketRepository, TicketMessageRepository
│   ├── service/                  ← TicketService, ReopenEvaluator, TicketNumberGenerator
│   └── statemachine/             ← TicketStateMachine
├── approval/                     ← मॉड्यूल 8: अप्रूवल वर्कफ्लो + ऑपरेशन मोड
│   ├── api/                      ← ModeController, PolicyController
│   ├── mode/                     ← OperationMode, OperationModeService,
│   │                                AutoSendDecider, PromotionService
│   ├── policy/                   ← ApprovalPolicy, ApprovalPolicyService
│   └── service/                  ← ApprovalService, AutoDispatchService
├── delivery/                     ← मॉड्यूल 9: ईमेल भेजना + Undo
│   ├── client/                   ← MailSender, StubMailSender, GraphMailSender
│   ├── outbox/                   ← TransactionalOutbox (ट्रांजेक्शन-सेफ भेजना)
│   └── service/                  ← DeliveryService, SendCommand
├── tracker/                      ← मॉड्यूल 10: सेल्फ-ट्रैकर + ऑडिट
│   ├── api/                      ← AnalyticsController, AuditController, IncidentController
│   ├── domain/                   ← GenerationRecord, ApprovalRecord, FeedbackRecord,
│   │                                IncidentRecord, AuditLog
│   ├── repository/               ← सभी के JPA रिपॉजिटरी
│   └── service/                  ← AuditService, IncidentService
├── feedback/                     ← मॉड्यूल 11: सेल्फ-लर्निंग
│   ├── api/                      ← TrainingDataController
│   ├── domain/                   ← TrainingExample
│   ├── repository/               ← TrainingExampleRepository
│   └── service/                  ← FeedbackService, SelfLearningService
├── pii/                          ← मॉड्यूल 12: PII मास्किंग
│   ├── PiiPatterns.java         ← regex पैटर्न (PAN, Aadhaar, CVV, etc.)
│   ├── detector/                 ← PiiDetector, PiiFinding
│   └── masker/                   ← PiiMasker
├── i18n/                         ← मॉड्यूल 13: मल्टीलिंगुअल
│   ├── detector/                 ← LanguageDetector
│   └── translator/               ← AckTranslator
├── web/                          ← static SPA serving + WebSocket
│   ├── StaticResourceConfig.java ← SPA फॉलबैक टू index.html
│   └── realtime/                 ← RealtimeBroadcaster, ChannelWebSocketHandler
└── shared/                       ← क्रॉस-कटिंग
    ├── config/                   ← AppProperties, CorsConfig, SecurityConfig
    ├── event/                    ← DomainEvent, EventPublisher, KafkaEventPublisher
    ├── exception/                ← BusinessException, NotFoundException, GlobalExceptionHandler
    ├── idempotency/              ← IdempotencyService, InMemoryIdempotencyService
    ├── observability/            ← Micrometer gauges + LLM health indicator
    ├── security/                 ← TokenService, RbacFilter, AuthController
    └── util/                     ← Hashing
```

---

## 3. मॉड्यूल विवरण — हर कंपोनेंट कैसे काम करता है

### 3.1 इनजेशन (Ingestion) — mail-platform/src/main/java/com/bank/mail/ingestion/

**ईमेल कैसे आती है:**

ईमेल दो तरीकों से सिस्टम में आ सकती है:

1. **Microsoft Graph Webhook** — `IngestionController.java` में `/api/webhook/graph` एंडपॉइंट
2. **/simulate API** — टेस्टिंग के लिए नकली ईमेल इंजेक्ट करें

**मुख्य फाइलें:**

| फाइल                                           | काम                                                                            |
| ---------------------------------------------- | ------------------------------------------------------------------------------ |
| `ingestion/api/IngestionController.java`       | REST एंडपॉइंट — `/api/v1/ingestion/simulate`, `/api/webhook/graph`             |
| `ingestion/api/MailboxController.java`         | मेलबॉक्स मैनेजमेंट — seed, pump, clear, inbox, sent                            |
| `ingestion/domain/InboundEmail.java`           | ईमेल का डेटा मॉडल (from, subject, body, conversationId, internetMessageId)     |
| `ingestion/domain/IngestionResult.java`        | इनजेशन का रिजल्ट (action: NEW/APPEND/REOPEN, ticketId, autoSent, etc.)         |
| `ingestion/service/IngestionService.java`      | **मुख्य ऑर्केस्ट्रेटर** — पूरी पाइपलाइन यहीं से चलती है                        |
| `ingestion/mailbox/MailboxStore.java`          | इन-मेमोरी मेलबॉक्स (INBOX + SENT फोल्डर)                                       |
| `ingestion/mailbox/MailboxPoller.java`         | हर 15 सेकंड में मेलबॉक्स पोल करता है + हर 2 घंटे में रिकंसिलिएशन स्वीप         |
| `ingestion/mailbox/CustomerMailGenerator.java` | 100 नकली ग्राहक ईमेल जनरेट करता है (सभी 32 कैटेगरी, ग्राउंड-ट्रुथ लेबल के साथ) |
| `ingestion/mailbox/MailboxService.java`        | MailboxStore + IngestionService को जोड़ता है; pump() सिंक्रोनाइज्ड है          |

**MailboxService.pump() का फ्लो:**

```
MailboxStore से unread ईमेल लो
        ↓
हर ईमेल के लिए:
  1. IngestionService.ingest() कॉल
  2. अगर Exception आया → failed++ (ईमेल UNREAD रहती है, अगले पोल में retry होगी)
  3. सक्सेस → ईमेल markRead()
  4. classification accuracy कैलकुलेट (ground truth vs actual)
        ↓
स्टैट्स रिटर्न: { processed, failedForRetry, autoSent, humanQueue, twoEyeQueue,
                   duplicatesCaught, threadAppends, reopened, classificationAccuracy }
```

**डेटाबेस टेबल:** `ticket`, `ticket_message` (INBOUND एंट्री)

---

### 3.2 PII मास्किंग — mail-platform/src/main/java/com/bank/mail/pii/

**क्या मास्क होता है (LLM को भेजने से पहले):**

| डेटा                          | ट्रीटमेंट                        | उदाहरण                             |
| ----------------------------- | -------------------------------- | ---------------------------------- |
| क्रेडिट कार्ड नंबर (16-digit) | आखिरी 4 डिजिट छोड़कर बाकी `****` | `4111111111111234` → `****1234`    |
| CVV / OTP / PIN               | पूरी तरह रिडैक्ट                 | `[CVV_REDACTED]`, `[OTP_REDACTED]` |
| PAN (ABCDE1234F)              | `[PAN_REDACTED]`                 | पूरा हटा दिया जाता है              |
| Aadhaar                       | `[AADHAAR_REDACTED]`             | पूरा हटा दिया जाता है              |
| फोन नंबर                      | `[PHONE_REDACTED]`               | पूरा हटा दिया जाता है              |
| ईमेल                          | `[EMAIL_REDACTED]`               | LLM को नहीं भेजा जाता              |
| डिस्प्ले नेम                  | `A*** K***`                      | UI में मास्क दिखता है              |
| ईमेल (UI)                     | `a***@domain.com`                | UI में मास्क दिखता है              |

**मुख्य फाइलें (pii पैकेज):**

| फाइल                            | काम                                                                                               |
| ------------------------------- | ------------------------------------------------------------------------------------------------- |
| `pii/PiiPatterns.java`          | सभी regex पैटर्न — CVV, OTP, PIN, CARD, AADHAAR, PHONE, PAN, EMAIL                                |
| `pii/masker/PiiMasker.java`     | मास्किंग लॉजिक — `maskForLlm()`, `maskCards()`, `extractCardLast4()`, `maskName()`, `maskEmail()` |
| `pii/detector/PiiDetector.java` | आउटपुट को री-स्कैन करता है कि कहीं PII लीक तो नहीं हुआ                                            |
| `pii/detector/PiiFinding.java`  | PII फाइंडिंग का डेटा मॉडल                                                                         |

**मास्किंग ऑर्डर (PiiMasker.maskForLlm):**

1. सबसे पहले CVV/OTP/PIN — कीवर्ड-लेबल वाले सीक्रेट्स
2. फिर कार्ड नंबर — सबसे लंबे डिजिट रन
3. फिर Aadhaar
4. फिर फोन
5. फिर PAN
6. आखिर में ईमेल

**डेटाबेस:** `customer_email` फील्ड AES-256-GCM एन्क्रिप्टेड है (EncryptedStringConverter), `customer_email_idx` HMAC ब्लाइंड इंडेक्स है।

---

### 3.3 क्लासिफिकेशन — mail-platform/src/main/java/com/bank/mail/classification/

**32 कैटेगरी टैक्सोनॉमी:**

| #   | कैटेगरी                    | प्रायोरिटी |
| --- | -------------------------- | ---------- |
| 1   | Card Block / Unblock       | HIGH       |
| 2   | Card Activation            | MEDIUM     |
| 3   | PIN Issues                 | MEDIUM     |
| 4   | Credit Limit               | MEDIUM     |
| 5   | Transaction Dispute        | HIGH       |
| 6   | Fraud Reporting            | CRITICAL   |
| 7   | Statement Request          | LOW        |
| 8   | Reward Points              | LOW        |
| 9   | EMI / Installments         | MEDIUM     |
| 10  | Balance Transfer           | MEDIUM     |
| 11  | Add-on Card                | MEDIUM     |
| 12  | International Usage        | MEDIUM     |
| 13  | Contactless / NFC          | LOW        |
| 14  | Charges & Fees             | LOW        |
| 15  | Card Replacement           | MEDIUM     |
| 16  | Address / Contact Update   | LOW        |
| 17  | KYC / Documentation        | MEDIUM     |
| 18  | Autopay / Bill Payment     | MEDIUM     |
| 19  | Cash Advance / ATM         | MEDIUM     |
| 20  | Insurance on Card          | MEDIUM     |
| 21  | Loan on Card               | MEDIUM     |
| 22  | Card Closure               | MEDIUM     |
| 23  | CVV / Card Details         | LOW        |
| 24  | Online Transaction Decline | MEDIUM     |
| 25  | Merchant Dispute           | HIGH       |
| 26  | Refund Status              | MEDIUM     |
| 27  | Welcome Kit / Dispatch     | LOW        |
| 28  | Reward Catalogue           | LOW        |
| 29  | General Enquiry            | LOW        |
| 30  | Complaint / Escalation     | CRITICAL   |
| 31  | Praise / Appreciation      | LOW        |
| 32  | Other / Unclassified       | LOW        |

**मुख्य फाइलें:**

| फाइल                                                | काम                                                                                                       |
| --------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| `classification/domain/Taxonomy.java`               | 32 कैटेगरीज की enum + नॉर्मलाइजेशन (LLM गलत लेबल दे तो करेक्ट करता है)                                    |
| `classification/domain/ClassificationResult.java`   | क्लासिफिकेशन आउटपुट — categoryCode, priority, language, sentiment, confidence, entities, suggestedAction  |
| `classification/service/ClassificationService.java` | `classify(ticketId, maskedBody, seedEntities)` → LlmGateway(CLASSIFY) → JSON parse → ClassificationResult |
| `llm/gateway/KeywordClassifier.java`                | स्टब मोड में डिटरमिनिस्टिक कीवर्ड-बेस्ड क्लासिफिकेशन (32 कैटेगरीज के लिए कीवर्ड मैपिंग)                   |

**क्लासिफिकेशन JSON आउटपुट स्कीमा (v3.md §3.3):**

```json
{
  "category_code": "CARD_BLOCK",
  "sub_category_code": "LOST",
  "priority": "HIGH",
  "language": "en",
  "sentiment": "distressed",
  "confidence": 0.92,
  "entities": {
    "card_last4": "1234",
    "amount": null,
    "transaction_id": null,
    "date_mentioned": "2026-06-13T19:00:00",
    "merchant": null
  },
  "suggested_action": "BLOCK_CARD_AND_ISSUE_REPLACEMENT",
  "reasoning": "Customer reports card was stolen..."
}
```

**डेटाबेस टेबल:** `category`, `sub_category` (V3 माइग्रेशन)

---

### 3.4 LLM गेटवे — mail-platform/src/main/java/com/bank/mail/llm/

**LLM प्रोवाइडर स्विचिंग (config-only):**

| प्रोवाइडर  | एक्टिवेशन                         | उपयोग                                      |
| ---------- | --------------------------------- | ------------------------------------------ |
| `stub`     | `app.llm.provider=stub` (default) | बिना क्रेडेंशियल — डिटरमिनिस्टिक, ऑफलाइन   |
| `claude`   | `app.llm.provider=claude`         | Anthropic Claude — ZDR कॉन्ट्रैक्ट के साथ  |
| `deepseek` | `app.llm.provider=deepseek`       | DeepSeek — dev/UAT, कोई ZDR नहीं           |
| `local`    | `app.llm.provider=local`          | Ollama/vLLM — ऑन-प्रेम, फुल डेटा सॉवरिन्टी |

**मुख्य फाइलें:**

| फाइल                                       | काम                                                                                  |
| ------------------------------------------ | ------------------------------------------------------------------------------------ |
| `llm/gateway/LlmGateway.java`              | इंटरफेस — `generate(GenerationRequest)` → `GenerationResult`                         |
| `llm/gateway/StubLlmGateway.java`          | डिफ़ॉल्ट — KeywordClassifier से क्लासिफाई, डिटरमिनिस्टिक ड्राफ्ट                     |
| `llm/gateway/ClaudeLlmGateway.java`        | Anthropic Messages API — RestClient से कॉल, ZDR मॉडल                                 |
| `llm/gateway/DeepSeekLlmGateway.java`      | OpenAI-compatible API — JSON मोड सपोर्ट, कॉस्ट टेलीमेट्री                            |
| `llm/gateway/LocalLlmGateway.java`         | ऑन-प्रेम Ollama/vLLM — `http://localhost:11434`                                      |
| `llm/gateway/KeywordClassifier.java`       | डिटरमिनिस्टिक कीवर्ड क्लासिफायर — 32 कैटेगरीज                                        |
| `llm/gateway/LlmUnavailableException.java` | LLM अनुपलब्ध होने पर थ्रो — मेल UNREAD रहती है, retry होती है                        |
| `llm/gateway/GenerationRequest.java`       | LLM रिक्वेस्ट — purpose (CLASSIFY/DRAFT/REFORMAT), messages, maxTokens, temperature  |
| `llm/gateway/GenerationResult.java`        | LLM रिस्पॉन्स — text, provider, model, inputTokens, outputTokens, costInr, latencyMs |

**DeepSeekLlmGateway का डिग्रेडेशन लैडर:**

1. API key मौजूद है → कॉल करो
2. API key खाली है + `fallback-to-stub=true` → StubLlmGateway (कीवर्ड इंजन)
3. API key खाली है + `fallback-to-stub=false` → LlmUnavailableException थ्रो → मेल UNREAD रहती है, रीट्राई

**डेटाबेस टेबल:** `generation_record` (हर LLM कॉल रिकॉर्ड — prompt_hash, token_input, token_output, cost_inr, llm_provider, llm_model, generation_latency_ms)

---

### 3.5 RAG — रिट्रीवल-ऑगमेंटेड जनरेशन — mail-platform/src/main/java/com/bank/mail/rag/

**RAG कैसे काम करता है:**

AI ड्राफ्ट जनरेट करने से पहले, सिस्टम pgvector से रिलेवेंट नॉलेज चंक्स खोजता है ताकि जवाब PNB की पॉलिसी और पुराने हल किए गए केस पर आधारित हो।

**हाइब्रिड रिट्रीवल (dense + FTS + RRF):**

```
कस्टमर ईमेल (masked)
        ↓
┌─────────────────────────────────────────┐
│ 1. Dense Retrieval (pgvector cosine)   │  ← EmbeddingGateway.embed(query)
│    SELECT * FROM knowledge_chunk        │
│    ORDER BY embedding <=> query_vec     │
│    LIMIT 10                             │
├─────────────────────────────────────────┤
│ 2. Lexical Retrieval (Postgres FTS)    │  ← plainto_tsquery('simple', query)
│    SELECT * FROM knowledge_chunk        │
│    WHERE content_tsv @@ query           │
│    ORDER BY ts_rank DESC                │
│    LIMIT 10                             │
├─────────────────────────────────────────┤
│ 3. Reciprocal Rank Fusion (RRF)        │  ← score = Σ 1/(K + rank_i)
│    दोनों रिजल्ट को मर्ज, RRF स्कोर से  │
│    री-रैंक, top-3 चंक्स रिटर्न          │
├─────────────────────────────────────────┤
│ 4. Fallback: category recency           │  ← अगर दोनों खाली
│    SELECT * FROM knowledge_chunk        │
│    WHERE category_code = :cat           │
│    ORDER BY created_at DESC LIMIT 3     │
└─────────────────────────────────────────┘
        ↓
top-3 knowledge chunks → GenerationService को भेजे जाते हैं
```

**मुख्य फाइलें:**

| फाइल                                         | काम                                                                   |
| -------------------------------------------- | --------------------------------------------------------------------- |
| `rag/service/RagService.java`                | हाइब्रिड रिट्रीवल — `retrieve(query, categoryCode, k)` → top-k चंक्स  |
| `rag/embedding/EmbeddingGateway.java`        | इंटरफेस — `embed(text)` → `float[]` (1024-dim vector)                 |
| `rag/embedding/HashingEmbeddingGateway.java` | स्टब — हैश-बेस्ड डिटरमिनिस्टिक embedding                              |
| `rag/embedding/EmbeddingBootstrap.java`      | स्टार्टअप पर बिना embedding वाले चंक्स को एम्बेड करता है              |
| `rag/embedding/Vectors.java`                 | pgvector CAST सिंटैक्स हेल्पर                                         |
| `rag/domain/KnowledgeChunkResult.java`       | रिट्रीवल रिजल्ट — content, source, sourceRef, score                   |
| `rag/knowledge/KnowledgeApiService.java`     | नॉलेज अपलोड/एडिट/डिलीट — PDF एक्सट्रैक्शन (PDFBox), चंकिंग, एम्बेडिंग |

**RAG नॉलेज के सोर्स:**

| सोर्स          | कैसे आता है                                        |
| -------------- | -------------------------------------------------- |
| `policy_doc`   | Flyway सीड (V5, V6) + UI से अपलोड                  |
| `faq`          | UI से अपलोड                                        |
| `template`     | प्रॉम्प्ट टेम्पलेट से                              |
| `prior_ticket` | SelfLearningService — एजेंट के approve किए गए जवाब |
| `regulatory`   | UI से अपलोड                                        |

**डेटाबेस टेबल:**

- `knowledge_chunk` — id, content, embedding (vector(1024)), embedding_model, category_code, language, source, source_ref, effective_date, metadata, is_active, uploaded_by, content_tsv (generated FTS column)
- `knowledge_document` — id, title, category_code, language, source_type, status (DRAFT/ACTIVE/RETIRED), approved_by, approved_at, version

**इंडेक्स:**

- `idx_knowledge_embedding` — ivfflat (vector_cosine_ops) with lists=100
- `idx_knowledge_content_tsv` — GIN index on content_tsv

---

### 3.6 एडवाइजर्स (Safety Layer) — mail-platform/src/main/java/com/bank/mail/llm/advisors/

**हर AI ड्राफ्ट पर ये 4 एडवाइजर्स चलते हैं:**

```
AI Draft Text
    │
    ├── PiiLeakAdvisor   → PII लीक चेक (regex स्कैन)
    │   ├── लीक मिला → block + incident (type=pii_leak, severity=high)
    │   └── साफ → pass
    │
    ├── GroundingAdvisor  → न्यूमेरिक क्लेम वेरिफिकेशन
    │   ├── "7 business days", "₹500 fee" जैसे क्लेम RAG context में मौजूद हैं?
    │   ├── score = supported_claims / total_claims
    │   ├── score < 0.6 → reject + incident (type=hallucination, severity=medium)
    │   └── score >= 0.6 → pass
    │
    ├── ToneAdvisor       → टोन चेक
    │   ├── गुस्सा/डिस्ट्रेस्ड कस्टमर → जवाब में empathy चाहिए
    │   ├── फेल → confidence कम होती है (ब्लॉक नहीं)
    │   └── पास → normal
    │
    └── ConfidenceAdvisor → कैलिब्रेटेड कॉन्फिडेंस
        ├── classification_confidence + grounding_score + tone_match
        └── final confidence score
                │
                ▼
        OutputAdvisorChain.review() → DraftReview
                │
        accept = piiSafe && groundingPass
        (टोन फेल होने पर भी accept हो सकता है, सिर्फ confidence कम होती है)
```

**मुख्य फाइलें:**

| फाइल                               | काम                                                                     |
| ---------------------------------- | ----------------------------------------------------------------------- |
| `advisors/OutputAdvisorChain.java` | चारों एडवाइजर्स को चलाकर DraftReview बनाता है                           |
| `advisors/PiiLeakAdvisor.java`     | PiiDetector से आउटपुट स्कैन — लीक मिला तो block                         |
| `advisors/GroundingAdvisor.java`   | NUMERIC_CLAIM regex से नंबर निकालकर RAG context से मैच करता है          |
| `advisors/ToneAdvisor.java`        | कस्टमर sentiment के हिसाब से टोन चेक                                    |
| `advisors/ConfidenceAdvisor.java`  | calibrate(classConfidence, groundingScore, tonePass) → final confidence |
| `advisors/AdvisorResult.java`      | हर एडवाइजर का रिजल्ट — name, pass, score, detail                        |
| `advisors/DraftReview.java`        | फाइनल रिव्यू — accept, piiSafe, groundingScore, toneMatch, confidence   |

---

### 3.7 जनरेशन — mail-platform/src/main/java/com/bank/mail/generation/

**AI ड्राफ्ट कैसे बनता है:**

```
GenerationService.generateReply(ticket, maskedCustomerMessage)
    │
    ├── 1. Prompt Template रिजॉल्व
    │      resolveTemplate(categoryCode) →
    │        DB से active template ढूंढो (category-specific → '*' wildcard → 'tpl-default-v1' fallback)
    │
    ├── 2. RAG Retrieval
    │      rag.retrieve(ragQuery, categoryCode, 3) → top-3 knowledge chunks
    │
    ├── 3. Live Banking Data
    │      CardBankingService.getCardStatus(last4) → CardStatus
    │      CardBankingService.getCreditLimit(last4) → LimitInfo
    │
    ├── 4. Prompt Render
    │      template में {{customer_message}}, {{category}}, {{retrieved}}, {{live_data}} रिप्लेस
    │
    ├── 5. LLM Call
    │      llm.generate(request) → GenerationResult
    │
    ├── 6. Advisor Safety Check
    │      advisors.review(draft, chunks, sentiment, classConfidence) → DraftReview
    │      ├── !piiSafe → incident (pii_leak, high)
    │      ├── !grounded → incident (hallucination, medium)
    │      └── accept = piiSafe && grounded
    │
    ├── 7. Generation Record Persist
    │      generation_record INSERT (purpose, prompt_hash, tokens, cost_inr, confidence, grounding_score...)
    │
    └── 8. AI Draft Message Persist
           ticket_message INSERT (direction=OUTBOUND, senderType=AI, aiDraft=true, bodyHash)
```

**मुख्य फाइलें:**

| फाइल                                                  | काम                                                                                 |
| ----------------------------------------------------- | ----------------------------------------------------------------------------------- |
| `generation/service/GenerationService.java`           | पूरा ड्राफ्ट जनरेशन फ्लो — `generateReply()`, `generateFromResolution()`            |
| `generation/domain/PromptTemplate.java`               | DB-वर्जन्ड प्रॉम्प्ट टेम्पलेट — systemPrompt, userTemplate, toneProfile             |
| `generation/domain/GenerationOutcome.java`            | जनरेशन रिजल्ट — messageId, draftText, accepted, confidence, piiSafe, groundingScore |
| `generation/repository/PromptTemplateRepository.java` | JPA रिपॉजिटरी — findByCategoryCodeAndActiveTrue                                     |
| `generation/api/TemplateController.java`              | प्रॉम्प्ट टेम्पलेट CRUD API                                                         |
| `generation/api/ResolutionController.java`            | Resolution Prompt Box — rootCause से नया AI ड्राफ्ट                                 |

**डेटाबेस टेबल:**

- `prompt_template` — id, category_code, version, system_prompt, user_template, tone_profile, is_active, created_by, approved_at
- `generation_record` — purpose, retrieval_chunks, prompt_template_id, prompt_hash, live_data_snapshot, llm_request_redacted, llm_response, confidence, grounding_score, pii_safe, tone_match, token_input, token_output, cost_inr, llm_provider, llm_model

---

### 3.8 टिकट स्टेट मशीन — mail-platform/src/main/java/com/bank/mail/ticket/

**टिकट लाइफसाइकिल:**

```
     NEW
      │
      ▼
    OPEN ──► IN_PROGRESS ──► ESCALATED ──► (अगला लेवल)
      │          │              │
      │          ▼              ▼
      │     PENDING_SECOND_APPROVAL ──► (2-eye गेट)
      │          │
      │          ▼
      │     PENDING_SEND ──► (5-sec undo विंडो)
      │          │
      ▼          ▼
   RESOLVED ◄───┘
      │
      ▼
    CLOSED
      │
      ▼ (कस्टमर ने reopen विंडो के अंदर जवाब दिया)
   REOPENED ──► IN_PROGRESS
```

**स्टेट ट्रांजिशन रूल्स (TicketStateMachine):**

| From                    | To (Allowed)                                                 |
| ----------------------- | ------------------------------------------------------------ |
| NEW                     | OPEN, IN_PROGRESS                                            |
| OPEN                    | IN_PROGRESS, ESCALATED, RESOLVED                             |
| IN_PROGRESS             | ESCALATED, PENDING_SECOND_APPROVAL, PENDING_SEND, RESOLVED   |
| ESCALATED               | IN_PROGRESS, PENDING_SECOND_APPROVAL, PENDING_SEND, RESOLVED |
| PENDING_SECOND_APPROVAL | PENDING_SEND, IN_PROGRESS                                    |
| PENDING_SEND            | RESOLVED, IN_PROGRESS                                        |
| RESOLVED                | CLOSED, REOPENED                                             |
| CLOSED                  | REOPENED                                                     |
| REOPENED                | IN_PROGRESS                                                  |

**रीओपन लॉजिक (ReopenEvaluator):**

```
इनबाउंड ईमेल → (customerEmail + conversationId) से मैच
    │
    ├── कोई मैच नहीं → NEW टिकट
    ├── CLOSED/RESOLVED + window के अंदर → REOPEN
    ├── CLOSED/RESOLVED + window के बाहर → NEW टिकट
    └── लाइव (OPEN/IN_PROGRESS/...) → APPEND (मौजूदा टिकट में जुड़ता है)
```

रीओपन विंडो कैटेगरी के हिसाब से:

- Fraud: 90 दिन
- Legal Notice: 180 दिन
- General: 14 दिन
- Default: 30 दिन

**तीन-लेवल एस्कलेशन:**

| लेवल       | रोल                 | क्या कर सकता है                                          |
| ---------- | ------------------- | -------------------------------------------------------- |
| MONITORING | फर्स्ट-लाइन ट्राइएज | लो/मीडियम कैटेगरीज अप्रूव, एस्कलेट                       |
| SEMI_TECH  | डोमेन एक्सपर्ट      | हाई कैटेगरीज अप्रूव, Resolution Prompt Box, AI रीफॉर्मेट |
| TECH       | डीप टेक्निकल        | सब कुछ अप्रूव, 2-eye co-sign, सिस्टम क्वेरी              |

**मुख्य फाइलें:**

| फाइल                                          | काम                                                                                                                               |
| --------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `ticket/domain/Ticket.java`                   | JPA एंटिटी — @Version optimistic lock, EncryptedStringConverter (customer_email)                                                  |
| `ticket/domain/TicketStatus.java`             | एनम — NEW, OPEN, IN_PROGRESS, ESCALATED, PENDING_SECOND_APPROVAL, PENDING_SEND, RESOLVED, CLOSED, REOPENED                        |
| `ticket/domain/Priority.java`                 | एनम — CRITICAL, HIGH, MEDIUM, LOW                                                                                                 |
| `ticket/domain/Level.java`                    | एनम — MONITORING, SEMI_TECH, TECH (next() से अगला लेवल)                                                                           |
| `ticket/domain/TicketMessage.java`            | JPA एंटिटी — direction (INBOUND/OUTBOUND), senderType, aiDraft flag, attachmentsMeta                                              |
| `ticket/statemachine/TicketStateMachine.java` | ALLOWED Map → canTransition(from, to), assertTransition(from, to)                                                                 |
| `ticket/service/ReopenEvaluator.java`         | decide(status, closedAt, windowDays, now) → NEW/APPEND/REOPEN                                                                     |
| `ticket/service/TicketService.java`           | createInbound, applyClassification, reopen, transition, latestThreadMatch                                                         |
| `ticket/service/TicketNumberGenerator.java`   | DB sequence `ticket_number_seq` से CC-YYYY-MM-NNNN फॉर्मेट में टिकट नंबर                                                          |
| `ticket/api/TicketController.java`            | REST API — list, get, messages, generation, diff, approve, manual, escalate, undo, co-sign, reject, reopen, csat, erase           |
| `ticket/api/TicketQueryService.java`          | JPA Specifications बिल्डर — डायनामिक फिल्टरिंग (status, category, priority, level, language, sentiment, mode, date range, search) |
| `ticket/repository/TicketRepository.java`     | JPA + JpaSpecificationExecutor + custom queries                                                                                   |

**डेटाबेस टेबल:**

- `ticket` — id, ticket_number, conversation_id, internet_message_id, customer_email (encrypted), customer_email_idx (HMAC blind index), customer_name_masked, category_code, sub_category_code, priority, language, sentiment, entities (JSONB), status, assigned_level, assigned_user_id, operation_mode, confidence, reopen_count, opened_at, reopened_at, last_message_at, resolved_at, closed_at, sla_due_at, sla_breached, version (@Version optimistic lock)
- `ticket_message` — ticket_id, direction, sender_type, sender_id, body_redacted, body_hash, attachments_meta (JSONB), ai_draft, is_internal_note, sent_at

---

### 3.9 अप्रूवल वर्कफ्लो — mail-platform/src/main/java/com/bank/mail/approval/

**तीन एक्शन:**

| एक्शन                  | इफेक्ट                                                                |
| ---------------------- | --------------------------------------------------------------------- |
| **Approve & Send (A)** | AI ड्राफ्ट → PENDING_SEND (5-sec undo) → Graph API से भेजो → RESOLVED |
| **Manual Reply (M)**   | AI ड्राफ्ट डिस्कार्ड, एजेंट का लिखा जवाब भेजो                         |
| **Escalate (E)**       | टिकट अगले लेवल पर भेजो (Monitoring → Semi-Tech → Tech)                |

**2-Eye रिव्यू फ्लो:**

```
पहला अप्रूवर [Approve & Send] क्लिक
        ↓
Policy चेक: requiresTwoEye = true?
        ↓ YES
PENDING_SECOND_APPROVAL
        ↓
WebSocket नोटिफिकेशन → TECH अप्रूवर को
        ↓
दूसरा अप्रूवर:
  [Co-sign] → PENDING_SEND → भेजो → RESOLVED
  [Reject]  → IN_PROGRESS (पहले अप्रूवर के पास वापस)
```

**ऑपरेशन मोड (Manual → Semi-Auto → Auto):**

| मोड       | मतलब                                                        | Approve & Send जरूरी?           |
| --------- | ----------------------------------------------------------- | ------------------------------- |
| MANUAL    | हर टिकट इंसान अप्रूव करेगा                                  | ✅ हमेशा                        |
| SEMI_AUTO | हाई-कॉन्फिडेंस ड्राफ्ट ऑटो-सेंड; लो-कॉन्फिडेंस इंसान के पास | ✅ सिर्फ confidence < threshold |
| AUTO      | कॉन्फिडेंट ड्राफ्ट बिना इंसान के भेजो                       | ❌ जरूरी नहीं                   |

**AutoSendDecider लॉजिक:**

```
AutoSendDecider.decide(mode, confidence, threshold, requiresTwoEye, safetyNetTriggered)
    │
    ├── requiresTwoEye → TWO_EYE_REQUIRED
    ├── safetyNetTriggered → HUMAN_REQUIRED
    ├── mode == MANUAL → HUMAN_REQUIRED
    └── mode == SEMI_AUTO / AUTO:
        ├── confidence >= threshold → AUTO_SEND
        └── confidence < threshold → HUMAN_REQUIRED
```

**सेफ्टी नेट्स (§11A.7) — ऑटो-सेंड ब्लॉक करने वाले ट्रिगर:**

- गुस्सा/धमकी वाला customer sentiment
- PII लीक या hallucination (draft.accepted() == false)
- Banking API अनुपलब्ध
- लीगल नोटिस कीवर्ड ("legal notice", "consumer court", "ombudsman", "rbi complaint")
- SLA ब्रीच imminent (30 मिनट के अंदर)
- टिकट 3+ बार reopen हुआ हो

**पॉलिसी सीलिंग (max_mode_allowed):**

| कैटेगरी                | मैक्स मोड                           |
| ---------------------- | ----------------------------------- |
| Fraud Reporting        | MANUAL (कभी ऑटो नहीं हो सकती)       |
| Legal Notice           | MANUAL                              |
| Complaint / Escalation | MANUAL                              |
| Dispute > ₹50K         | MANUAL (हमेशा इंसान + 2-eye + TECH) |
| General Enquiry        | AUTO                                |

**मुख्य फाइलें:**

| फाइल                                         | काम                                                                                                             |
| -------------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `approval/service/ApprovalService.java`      | approve(), manual(), escalate(), coSign(), reject(), undo()                                                     |
| `approval/service/AutoDispatchService.java`  | dispatch() — ऑटो-सेंड या human queue डिसीजन                                                                     |
| `approval/mode/AutoSendDecider.java`         | decide() — MANUAL/SEMI_AUTO/AUTO + सेफ्टी नेट लॉजिक                                                             |
| `approval/mode/OperationMode.java`           | एनम — MANUAL, SEMI_AUTO, AUTO                                                                                   |
| `approval/mode/OperationModeService.java`    | effectiveMode(), autoThreshold() — max_mode_allowed चेक करता है                                                 |
| `approval/mode/PromotionService.java`        | promote() — 7-day shadow + history + readiness चेक                                                              |
| `approval/mode/OperationModeConfig.java`     | JPA एंटिटी — per-category mode config                                                                           |
| `approval/mode/OperationModeHistory.java`    | JPA एंटिटी — append-only mode change history                                                                    |
| `approval/policy/ApprovalPolicy.java`        | JPA एंटिटी — autoAck, defaultMode, maxModeAllowed, minApproverLevel, requiresTwoEye, reopenWindowDays, slaHours |
| `approval/policy/ApprovalPolicyService.java` | forCategory(), minApproverLevel(), slaHours(), reopenWindowDays()                                               |
| `approval/api/ModeController.java`           | REST API — mode read/set, promote, readiness, history                                                           |
| `approval/api/PolicyController.java`         | REST API — policy read/edit                                                                                     |

**डेटाबेस टेबल:**

- `approval_policy` — category_code, sub_category_code, auto_ack, default_mode, auto_confidence_threshold, max_mode_allowed, min_approver_level, requires_two_eye, reopen_window_days, sla_hours
- `operation_mode_config` — category_code, mode, auto_confidence_threshold, promoted_at, shadow_until
- `operation_mode_history` — category_code, old_mode, new_mode, changed_by, reason (append-only)
- `approval_record` — ticket_id, generation_id, action (APPROVE_SEND/MANUAL_REPLY/ESCALATE/CO_SIGN/REJECT), required_level, decision_by, edited_body, decision_reason, second_approver_id, second_approval_at, manual_override

---

### 3.10 डिलीवरी और Undo — mail-platform/src/main/java/com/bank/mail/delivery/

**ईमेल कैसे भेजी जाती है:**

```
DeliveryService
    │
    ├── autoSend()           ← Auto/Semi-Auto मोड — तुरंत भेजो (बिना undo विंडो)
    │   └── MailSender.send() → ticket.transition(RESOLVED)
    │
    ├── sendAutoAck()        ← ऑटो-एक्नॉलेजमेंट — तुरंत भेजो
    │   └── MailSender.send() → recordMessage(SYSTEM)
    │
    └── scheduleApprovedSend() ← human approve — 5-sec undo विंडो
        ├── ticket.transition(PENDING_SEND)
        ├── UndoRegistry.schedule(undoToken, 5s, performSend)
        └── 5 सेकंड बाद:
            ├── अगर cancel नहीं हुआ → performSend()
            │   ├── MailSender.send()
            │   ├── recordMessage(HUMAN)
            │   └── ticket.transition(RESOLVED)
            └── अगर undo() कॉल हुआ → cancel, ticket.transition(IN_PROGRESS)
```

**MailSender इंप्लीमेंटेशन:**

| इंप्ल             | एक्टिवेशन                           | काम                                                                              |
| ----------------- | ----------------------------------- | -------------------------------------------------------------------------------- |
| `StubMailSender`  | `app.graph.enabled=false` (default) | लॉग करता है, MailboxStore SENT में रिकॉर्ड                                       |
| `GraphMailSender` | `app.graph.enabled=true` + Azure AD | Microsoft Graph `sendMail` API, client-credentials flow, `saveToSentItems: true` |

**Transactional Outbox (V9 माइग्रेशन):**

- `outbox_message` टेबल — pending sends का durable स्टोरेज
- हर send एक outbox एंट्री के तौर पर पहले DB में लिखा जाता है (उसी ट्रांजेक्शन में)
- OutboxPoller हर 2 सेकंड में pending मैसेज उठाकर भेजता है
- यह सुनिश्चित करता है कि DB ट्रांजेक्शन के अंदर कभी भी बाहरी API कॉल न हो

**मुख्य फाइलें:**

| फाइल                                        | काम                                                                          |
| ------------------------------------------- | ---------------------------------------------------------------------------- |
| `delivery/service/DeliveryService.java`     | autoSend(), sendAutoAck(), scheduleApprovedSend(), undo()                    |
| `delivery/service/SendCommand.java`         | रिकॉर्ड — ticketId, to, subject, body, conversationId, decisionBy, outboxKey |
| `delivery/client/MailSender.java`           | इंटरफेस — send(to, subject, body, conversationId) → messageId                |
| `delivery/client/StubMailSender.java`       | स्टब — लॉग + MailboxStore.recordSent()                                       |
| `delivery/client/GraphMailSender.java`      | Microsoft Graph — acquireToken() → POST /users/{mailbox}/sendMail            |
| `delivery/outbox/OutboxPoller.java`         | @Scheduled — outbox_message से pending निकालकर भेजो                          |
| `delivery/outbox/OutboxMessageService.java` | outbox_message CRUD                                                          |

**डेटाबेस टेबल:**

- `outbox_message` — id, ticket_id, payload (JSONB — to, subject, body, conversationId), status (PENDING/SENT), attempt_count, next_attempt_at, created_at

---

### 3.11 सेल्फ-ट्रैकर और ऑडिट — mail-platform/src/main/java/com/bank/mail/tracker/

**self-tracker क्या ट्रैक करता है:**

| टेबल                | क्या स्टोर होता है                                                                          |
| ------------------- | ------------------------------------------------------------------------------------------- |
| `generation_record` | हर LLM कॉल — prompt, response, tokens, cost, confidence, grounding score                    |
| `approval_record`   | हर human decision — approve/manual/escalate/co-sign/reject                                  |
| `feedback_record`   | सेल्फ-लर्निंग सिग्नल — agent_edit, customer_csat, customer_re_reply                         |
| `incident_record`   | सिक्योरिटी इवेंट — hallucination, pii_leak, wrong_send, sla_breach, duplicate, system_error |
| `audit_log`         | WORM ऑडिट ट्रेल — हर एक्शन (actor, action, resource, details, timestamp)                    |

**ऑडिट लॉग — DB-enforced WORM:**

```sql
CREATE OR REPLACE FUNCTION block_audit_mutation() RETURNS trigger AS $$
BEGIN
  RAISE EXCEPTION 'audit_log is append-only (WORM) — UPDATE/DELETE rejected';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER audit_log_worm
  BEFORE UPDATE OR DELETE ON audit_log
  FOR EACH ROW EXECUTE FUNCTION block_audit_mutation();
```

**मुख्य फाइलें:**

| फाइल                                   | काम                                                                                                            |
| -------------------------------------- | -------------------------------------------------------------------------------------------------------------- |
| `tracker/domain/AuditLog.java`         | JPA एंटिटी — actorId, actorType, action, resourceType, resourceId, details (JSONB)                             |
| `tracker/domain/GenerationRecord.java` | JPA एंटिटी — prompt, response, tokens, cost                                                                    |
| `tracker/domain/ApprovalRecord.java`   | JPA एंटिटी — action, decisionBy, editedBody, secondApproval                                                    |
| `tracker/domain/FeedbackRecord.java`   | JPA एंटिटी — source, signalType, signalValue (JSONB)                                                           |
| `tracker/domain/IncidentRecord.java`   | JPA एंटिटी — type, severity, detectedBy, description, resolution, rootCause                                    |
| `tracker/service/AuditService.java`    | record() — REQUIRES_NEW ट्रांजेक्शन (बिजनेस ट्रांजेक्शन रोलबैक होने पर भी ऑडिट सेव होता है)                    |
| `tracker/service/IncidentService.java` | raise() — नया incident बनाओ; open() — severity फिल्टर से unresolved incidents                                  |
| `tracker/api/AuditController.java`     | REST API — dynamic filters (actorType, action, resourceType, resourceId, from, to, search, page, size)         |
| `tracker/api/IncidentController.java`  | REST API — open incidents list                                                                                 |
| `tracker/api/AnalyticsController.java` | REST API — overview (totalTickets, resolvedCount, totalGenerations, totalCostInr, knowledgeChunks), byCategory |

---

### 3.12 सेल्फ-लर्निंग — mail-platform/src/main/java/com/bank/mail/feedback/

**सेल्फ-लर्निंग साइकिल (हर Monday 02:00 AM):**

```
SelfLearningService.weeklyCycle()  ← @Scheduled(cron = "0 0 2 * * MON")
    │
    ├── 1. feedback_record से unused entries लो
    │      findByUsedInTrainingAtIsNull()
    │
    ├── 2. agent_edit फिल्टर (source=agent_edit, changed=true)
    │      एजेंट ने AI ड्राफ्ट में बदलाव किया था
    │
    ├── 3. training_example बनाओ
    │      inputRedacted = customer का original masked email
    │      expectedOutput = agent का edited reply
    │      qualityScore = 4
    │      approvedForTrainingAt = now
    │
    ├── 4. RAG कॉर्पस में पब्लिश (publishToKnowledge)
    │      knowledge_chunk INSERT
    │      content = "Prior resolved case (category). Customer issue: ... Approved resolution: ..."
    │      embedding = embedder.embed(content)
    │      source = 'prior_ticket'
    │      → अगली बार similar email आने पर RAG यह agent-approved resolution retrieve करेगा
    │
    └── 5. feedback_record mark as used
           usedInTrainingAt = now
```

**फीडबैक सिग्नल सोर्स:**

| सोर्स               | कब कैप्चर होता है                                              |
| ------------------- | -------------------------------------------------------------- |
| `agent_edit`        | ApprovalService.approve() — एजेंट ने ड्राफ्ट एडिट किया         |
| `customer_csat`     | TicketController.csat() — 1-5★ रेटिंग                          |
| `customer_re_reply` | IngestionService — कस्टमर ने RESOLVED टिकट पर दोबारा जवाब दिया |

**मुख्य फाइलें:**

| फाइल                                        | काम                                                                                                     |
| ------------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| `feedback/service/SelfLearningService.java` | weeklyCycle(), promoteAgentEdits(), publishToKnowledge()                                                |
| `feedback/service/FeedbackService.java`     | captureAgentEdit(), captureCsat()                                                                       |
| `feedback/domain/TrainingExample.java`      | JPA एंटिटी — categoryCode, language, inputRedacted, expectedOutput, qualityScore, approvedForTrainingAt |
| `feedback/api/TrainingDataController.java`  | REST API — feedback list, training examples, run self-learning cycle                                    |

---

### 3.13 बैंकिंग टूल्स — mail-platform/src/main/java/com/bank/mail/banking/

**CardBankingService — लाइव कार्ड डेटा (स्टब):**

```java
getCardStatus("1234")    → CardStatus("1234", "Visa Platinum", "ACTIVE", "2026-07-07 10:30 IST")
getCreditLimit("1234")   → LimitInfo("1234", ₹2,00,000, ₹1,43,500, "2026-07-07 10:30 IST")
getRecentTransactions("1234", 30) → [TXN10481 AMAZON ₹2,499, TXN10477 SWIGGY ₹612, TXN10460 IRCTC ₹1,840]
```

यह डेटा GenerationService में `{{live_data}}` के रूप में प्रॉम्प्ट में इंजेक्ट होता है। Phase 2 में यह `@Tool` methods के रूप में real banking systems को कॉल करेगा।

**मुख्य फाइलें:**

| फाइल                                    | काम                                                          |
| --------------------------------------- | ------------------------------------------------------------ |
| `banking/tools/CardBankingService.java` | getCardStatus(), getCreditLimit(), getRecentTransactions()   |
| `banking/domain/CardStatus.java`        | रिकॉर्ड — cardLast4, productName, status, checkedAt          |
| `banking/domain/LimitInfo.java`         | रिकॉर्ड — cardLast4, totalLimit, availableBalance, checkedAt |
| `banking/domain/Transaction.java`       | रिकॉर्ड — txnId, date, merchant, amount, status              |

---

### 3.14 i18n (मल्टीलिंगुअल) — mail-platform/src/main/java/com/bank/mail/i18n/

**भाषा डिटेक्शन:**

1. ClassificationService क्लासिफिकेशन के साथ language भी डिटेक्ट करता है
2. `LanguageDetector.java` — स्क्रिप्ट-बेस्ड डिटेक्शन (Devanagari → hi, Tamil → ta, etc.)
3. `AckTranslator.java` — कस्टमर की भाषा में ऑटो-एक्नॉलेजमेंट जनरेट करता है

**सपोर्टेड भाषाएं:**

| टियर   | भाषाएं                                    |
| ------ | ----------------------------------------- |
| Tier 1 | English, Hindi                            |
| Tier 2 | Tamil, Telugu, Bengali, Marathi, Gujarati |

**मुख्य फाइलें:**

| फाइल                                  | काम                                                           |
| ------------------------------------- | ------------------------------------------------------------- |
| `i18n/detector/LanguageDetector.java` | स्क्रिप्ट-बेस्ड language डिटेक्शन                             |
| `i18n/translator/AckTranslator.java`  | ack(language, ticketNumber) → भाषा-विशेष एक्नॉलेजमेंट टेक्स्ट |

---

## 4. डेटाबेस स्कीमा

### Flyway माइग्रेशन (mail-platform/src/main/resources/db/migration/)

| फाइल                                 | कंटेंट                                                                                                                                                                                                 |
| ------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `V1__extensions_and_core.sql`        | pgcrypto, vector एक्सटेंशन; `user_account`, `ticket`, `ticket_message` टेबल                                                                                                                            |
| `V2__llm_workflow_audit.sql`         | `generation_record`, `approval_record`, `feedback_record`, `incident_record`, `audit_log` (+ WORM trigger)                                                                                             |
| `V3__knowledge_policy_mode.sql`      | `category`, `sub_category`, `knowledge_chunk` (pgvector + tsvector + ivfflat/gin indexes), `prompt_template`, `approval_policy`, `operation_mode_config`, `operation_mode_history`, `training_example` |
| `V4__seed_taxonomy_policy.sql`       | 32 कैटेगरीज की सीडिंग, per-category approval policy (max_mode_allowed ceilings), MANUAL mode for all, 3 seed users                                                                                     |
| `V5__seed_prompts_knowledge.sql`     | default prompt template + 7 starter knowledge chunks                                                                                                                                                   |
| `V6__pnb_knowledge.sql`              | ~32 PNB-specific knowledge chunks (policy docs in English)                                                                                                                                             |
| `V7__ticket_sequence.sql`            | `ticket_number_seq` DB sequence — CC-YYYY-MM-NNNN फॉर्मेट                                                                                                                                              |
| `V8__auth_rbac.sql`                  | 6 रोल्स के यूजर्स (Geniusmail@123 पासवर्ड)                                                                                                                                                             |
| `V9__outbox_locking_dedup.sql`       | `outbox_message` टेबल + idempotency keys + locking                                                                                                                                                     |
| `V10__knowledge_embedding_model.sql` | `embedding_model` कॉलम on knowledge_chunk                                                                                                                                                              |
| `V11__encrypt_customer_email.sql`    | `customer_email_idx` HMAC blind index                                                                                                                                                                  |
| `V12__flexible_embedding_dim.sql`    | vector dimension flexible column                                                                                                                                                                       |
| `V13__knowledge_documents.sql`       | `knowledge_document` governance table                                                                                                                                                                  |

### कम्पलीट ER डायग्राम

```
ticket (1) ──< (N) ticket_message
ticket (1) ──< (N) generation_record
ticket (1) ──< (N) approval_record
ticket (1) ──< (N) feedback_record
ticket (1) ──< (N) incident_record

feedback_record (N) ──> (1) training_example
knowledge_document (1) ──< (N) knowledge_chunk

user_account
audit_log (WORM)
approval_policy
operation_mode_config
operation_mode_history (append-only)
prompt_template
outbox_message
category
sub_category
```

### प्रमुख इंडेक्स

| इंडेक्स                     | टेबल              | टाइप                                                        |
| --------------------------- | ----------------- | ----------------------------------------------------------- |
| `idx_ticket_status`         | ticket            | B-tree on status                                            |
| `idx_ticket_conversation`   | ticket            | B-tree on conversation_id                                   |
| `idx_ticket_customer_idx`   | ticket            | B-tree on customer_email_idx                                |
| `idx_ticket_sla`            | ticket            | B-tree on sla_due_at WHERE status NOT IN (CLOSED, RESOLVED) |
| `idx_msg_ticket`            | ticket_message    | B-tree on (ticket_id, created_at)                           |
| `idx_knowledge_embedding`   | knowledge_chunk   | ivfflat (vector_cosine_ops)                                 |
| `idx_knowledge_content_tsv` | knowledge_chunk   | GIN on content_tsv                                          |
| `idx_knowledge_filter`      | knowledge_chunk   | B-tree on (category_code, language)                         |
| `idx_feedback_unused`       | feedback_record   | B-tree on used_in_training_at WHERE NULL                    |
| `idx_incident_unresolved`   | incident_record   | B-tree on resolved_at WHERE NULL                            |
| `idx_gen_ticket`            | generation_record | B-tree on (ticket_id, generated_at)                         |
| `idx_approval_ticket`       | approval_record   | B-tree on (ticket_id, decision_at)                          |
| `idx_outbox_pending`        | outbox_message    | B-tree on (status, next_attempt_at)                         |

---

## 5. एंड-टू-एंड पाइपलाइन

### कम्पलीट फ्लो (स्टेप बाय स्टेप):

```
कस्टमर ईमेल (Outlook से या /simulate API से)
    │
    ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. DEDUP                IngestionService.ingest()                   │
│    IdempotencyService.firstSeen(SHA256(internetMessageId|receivedAt))│
│    └── Duplicate → 200 OK (नो-ऑप)                                    │
│                                                                      │
│ 2. PII MASK              PiiMasker.maskForLlm()                     │
│    CVV/OTP/PIN → [*_REDACTED], Card → ****1234,                      │
│    PAN/Aadhaar/Phone/Email → [*_REDACTED]                            │
│    └── extractCardLast4() → seedEntities                             │
│                                                                      │
│ 3. THREAD MATCH          TicketService.latestThreadMatch()           │
│    (customerEmailIdx + conversationId) से मैच                        │
│                                                                      │
│ 4. REOPEN DECISION       ReopenEvaluator.decide()                    │
│    ├── No match → NEW                                                │
│    ├── CLOSED + within window → REOPEN                               │
│    ├── CLOSED + outside window → NEW                                 │
│    └── Live ticket → APPEND                                          │
│                                                                      │
│ 5. TICKET SHELL          TicketService.createInbound()               │
│    ticket_number (sequence), status=NEW, level=MONITORING            │
│    └── recordMessage(INBOUND, CUSTOMER)                              │
│                                                                      │
│ 6. CLASSIFY              ClassificationService.classify()            │
│    LlmGateway(CLASSIFY) → JSON → ClassificationResult                │
│    └── Taxonomy.normalise() validation                               │
│                                                                      │
│ 7. APPLY                 TicketService.applyClassification()         │
│    category, priority, language, sentiment, entities, confidence     │
│    └── SLA due_at = now + policy.slaHours                            │
│    └── operation_mode = modeService.effectiveMode(category)          │
│    └── transition(NEW → IN_PROGRESS)                                 │
│                                                                      │
│ 8. RAG RETRIEVE          RagService.retrieve(query, category, 3)     │
│    hybrid search: pgvector cosine + Postgres FTS + RRF               │
│    └── top-3 knowledge chunks                                        │
│                                                                      │
│ 9. GENERATE DRAFT        GenerationService.generateReply()           │
│    ┌── resolveTemplate(category)                                     │
│    ├── buildLiveData (CardBankingService)                            │
│    ├── render prompt ({{customer_message}}, {{retrieved}}, ...)      │
│    ├── llm.generate(DRAFT)                                           │
│    ├── OutputAdvisorChain.review()                                   │
│    │   ├── PiiLeakAdvisor (leak → block + incident)                  │
│    │   ├── GroundingAdvisor (unsupported → reject + incident)        │
│    │   ├── ToneAdvisor (tone mismatch → lower confidence)            │
│    │   └── ConfidenceAdvisor (calibrated confidence)                 │
│    ├── persist generation_record                                     │
│    └── persist AI draft ticket_message (aiDraft=true)                │
│                                                                      │
│ 10. AUTO-DISPATCH         AutoDispatchService.dispatch()             │
│     ┌── AutoSendDecider.decide(mode, confidence, threshold, 2eye)    │
│     ├── AUTO_SENT: autoSend() → RESOLVED                             │
│     ├── TWO_EYE: ticket stays, 2-eye required                        │
│     └── HUMAN_QUEUE: maybeAutoAck() → agent को दिखाओ                 │
│                                                                      │
│ 11. REALTIME              RealtimeBroadcaster.broadcast()            │
│     WebSocket → "inbox", "ticket.new"                                │
│     └── Angular UI update (signal-based reactivity)                  │
│                                                                      │
│ 12. EVENT LOG             EventPublisher.publish()                   │
│     Kafka / Spring Events → "ticket.created"                         │
└─────────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────────┐
│ HUMAN APPROVAL (Manual / Semi-Auto low-conf / safety net)            │
│                                                                      │
│ ApprovalService.approve(ticketId, editedBody)                        │
│   ├── assertApproverLevel(policy.minApproverLevel)                   │
│   ├── agent edit? → captureAgentEdit (feedback_record + self-learn)  │
│   ├── requiresTwoEye? → PENDING_SECOND_APPROVAL                      │
│   │   └── coSign() or reject()                                       │
│   └── scheduleAndRespond() → PENDING_SEND                            │
│       ├── DeliveryService.scheduleApprovedSend()                     │
│       │   └── UndoRegistry.schedule(undoToken, 5s, performSend)      │
│       ├── [5 सेकंड इंतजार]                                           │
│       └── performSend()                                              │
│           ├── MailSender.send() → Microsoft Graph sendMail           │
│           ├── recordMessage(OUTBOUND, HUMAN)                         │
│           └── ticket.transition(RESOLVED)                            │
│                                                                      │
│ CSAT (24h बाद): TicketController.csat(score, comment)                │
│   └── FeedbackService.captureCsat() → feedback_record                │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 6. UI स्क्रीन और फ्रंटएंड

### Angular आर्किटेक्चर

| फाइल/डायरेक्टरी                     | काम                                                                                                                                                     |
| ----------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `app.component.ts`                  | रूट कंपोनेंट — sidebar, header, theme toggle, role-based menu                                                                                           |
| `app.config.ts`                     | प्रोवाइडर्स, HTTP client, router                                                                                                                        |
| `app.routes.ts`                     | लेज़ी-लोडेड फीचर रूट्स (सभी features/ के लिए)                                                                                                           |
| `core/api/ticket-api.service.ts`    | सारे REST API कॉल्स — tickets, mailbox, audit, incidents, policies, modes, templates, training, analytics, knowledge                                    |
| `core/auth/auth.service.ts`         | लॉगिन, लॉगआउट, टोकन मैनेजमेंट, रोल चेक                                                                                                                  |
| `core/auth/auth.guard.ts`           | रूट गार्ड — CanActivate, रोल-बेस्ड एक्सेस                                                                                                               |
| `core/auth/auth.interceptor.ts`     | HTTP इंटरसेप्टर — JWT अटैच, 401/403 हैंडलिंग                                                                                                            |
| `core/realtime/realtime.service.ts` | WebSocket — `/ws/inbox`, `/ws/approval`, `/ws/incident`, `/ws/dashboard`                                                                                |
| `core/models/ticket.ts`             | सारे TypeScript इंटरफेस — Ticket, TicketMessage, AuditEntry, Incident, Policy, ModeConfig, MailView, PumpStats, AnalyticsOverview, KnowledgeChunk, etc. |
| `core/theme/theme.service.ts`       | light/dark mode — CSS variables स्विच                                                                                                                   |
| `shared/format-enum.pipe.ts`        | enum वैल्यू को Title Case में बदलने वाला पाइप (IN_PROGRESS → "In Progress")                                                                             |
| `shared/toast.service.ts`           | टोस्ट नोटिफिकेशन सर्विस                                                                                                                                 |
| `shared/toast.component.ts`         | टोस्ट UI कंपोनेंट                                                                                                                                       |

### 10 फीचर स्क्रीन

| स्क्रीन           | फाइल                                          | क्या दिखाता है                                                                                        |
| ----------------- | --------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| **Login**         | `features/login/login.component.ts`           | बैंकिंग-थीम लॉगिन फॉर्म, RBAC लॉगिन                                                                   |
| **Dashboard**     | `features/dashboard/dashboard.component.ts`   | KPIs — total tickets, resolved, LLM cost, RAG chunks, status बार                                      |
| **Inbox**         | `features/inbox/inbox.component.ts`           | टिकट लिस्ट + AI analysis + conversation thread + action bar + resolution prompt box + manual composer |
| **Mailbox**       | `features/mailbox/mailbox.component.ts`       | डमी Outlook — inbox/sent, seed 100 mails, process all, stats                                          |
| **Incidents**     | `features/incidents/incidents.component.ts`   | खुले incidents — hallucination, PII leak, SLA breach                                                  |
| **Automation**    | `features/automation/automation.component.ts` | ऑपरेशन मोड per category — Manual/Semi-Auto/Auto टॉगल + readiness check                                |
| **Self-Learning** | `features/learning/learning.component.ts`     | Pending feedback, training examples, "Run cycle now" बटन                                              |
| **Policies**      | `features/policies/policies.component.ts`     | Approval policy matrix — min approver, 2-eye, mode ceiling, SLA                                       |
| **Templates**     | `features/templates/templates.component.ts`   | Prompt template क्रिएट/एडिट/एक्टिवेट                                                                  |
| **Audit**         | `features/audit/audit.component.ts`           | WORM ऑडिट ट्रेल — filterable (actor, action, resource, date range), paginated                         |
| **Knowledge**     | `features/knowledge/knowledge.component.ts`   | RAG नॉलेज लाइब्रेरी — upload PDF, edit, activate/retire, bulk import                                  |

### UI डिजाइन सिस्टम (Tailwind CSS Classes)

| CSS Class                                                                              | उपयोग                                       |
| -------------------------------------------------------------------------------------- | ------------------------------------------- |
| `.heading`                                                                             | h1/h2 हेडिंग्स                              |
| `.card`                                                                                | कार्ड कंटेनर (shadow, rounded, background)  |
| `.input`                                                                               | सारे input, select, textarea                |
| `.btn`                                                                                 | बटन बेस                                     |
| `.btn-primary`, `.btn-success`, `.btn-ghost`, `.btn-accent`                            | बटन वेरिएंट्स                               |
| `.pill`                                                                                | छोटा badge/टैग                              |
| `.pill-primary`, `.pill-success`, `.pill-warn`, `.pill-accent`                         | पिल वेरिएंट्स                               |
| `.label`                                                                               | फॉर्म लेबल                                  |
| `.table-base`                                                                          | टेबल स्टाइलिंग                              |
| `.mono`                                                                                | मोनोस्पेस फॉन्ट (ticket IDs)                |
| `.muted`                                                                               | म्यूटेड/सेकंडरी टेक्स्ट                     |
| `.link`                                                                                | लिंक स्टाइल                                 |
| `--primary`, `--success`, `--warn`, `--accent`, `--ink`, `--line`, `--hover`, `--card` | CSS variables (light/dark थीम के साथ स्विच) |

---

## 7. सिक्योरिटी और कंप्लायंस

### RBAC (6 रोल्स)

| रोल        | क्या कर सकता है                                                             |
| ---------- | --------------------------------------------------------------------------- |
| MONITORING | Queue review, low/medium approve, escalate                                  |
| SEMI_TECH  | + high categories, Resolution Prompt Box                                    |
| TECH       | + all categories, 2-eye co-sign                                             |
| COMPLIANCE | Policies, templates, mode promotion, self-learning, audit, knowledge upload |
| ADMIN      | Everything + mailbox test harness                                           |
| AUDITOR    | Read-only + full audit trail                                                |

### PII प्रोटेक्शन

- **Pre-LLC मास्किंग**: हर LLM कॉल से पहले PiiMasker.maskForLlm()
- **Post-LLC स्कैनिंग**: हर आउटपुट पर PiiLeakAdvisor रन
- **AES-256-GCM एन्क्रिप्शन**: customer_email फील्ड EncryptedStringConverter से एन्क्रिप्ट
- **HMAC ब्लाइंड इंडेक्स**: customer_email_idx — बिना डिक्रिप्ट किए थ्रेड मैचिंग
- **CVV/OTP/PIN**: कभी स्टोर नहीं, कभी ट्रांसमिट नहीं

### कंप्लायंस (RBI + DPDP)

| कंट्रोल           | इंप्लीमेंटेशन                                                                 |
| ----------------- | ----------------------------------------------------------------------------- |
| Data Localization | सब कुछ on-prem — JAR, Postgres, Redis, Kafka                                  |
| ZDR LLM Boundary  | Anthropic ZDR कॉन्ट्रैक्ट — कोई प्रॉम्प्ट/रिस्पॉन्स Anthropic स्टोर नहीं करता |
| WORM Audit        | DB trigger — UPDATE/DELETE ब्लॉक                                              |
| 7-Year Retention  | audit_log हॉट 90 दिन, कोल्ड आर्काइव आफ्टर                                     |
| Right to Erasure  | TicketController.erase() — customer content purge, audit metadata retain      |
| Policy Ceiling    | Fraud/Legal/Complaint = MANUAL forever (max_mode_allowed)                     |
| Tokenization      | PII → tokens before LLM call                                                  |

### लॉगिंग PII मास्किंग (logback-spring.xml)

```
logback में PII मास्किंग फिल्टर:
%msg में मौजूद PAN, Aadhaar, CVV, फोन नंबर ऑटोमैटिकली **** से रिप्लेस
```

---

## 8. डिप्लॉयमेंट

### Docker Compose (रेकमेंडेड)

```bash
cp .env.example .env
docker compose up --build

# Services:
# - postgres (pgvector/pgvector:pg16, healthchecked)
# - redis (7-alpine)
# - kafka (apache/kafka:3.8.1, KRaft)
# - app (port 8080, SPRING_PROFILES_ACTIVE=docker)
```

### Local Development

```bash
# Backend only
mvn -DskipUI spring-boot:run -Dspring-boot.run.profiles=dev

# Backend + Angular UI
mvn -Pwith-ui clean package
java -jar mail-platform/target/mail-automation-*.jar
```

### प्रोडक्शन के लिए LLM/Graph स्विच

```bash
# Claude (ZDR)
export ANTHROPIC_API_KEY=sk-ant-...
export APP_LLM_PROVIDER=claude

# Microsoft Graph
export APP_GRAPH_ENABLED=true
export APP_GRAPH_TENANT_ID=...
export APP_GRAPH_CLIENT_ID=...
export APP_GRAPH_CLIENT_SECRET=...

# On-prem LLM (Qwen via vLLM)
export APP_LLM_PROVIDER=local
export APP_LLM_LOCAL_BASE_URL=http://localhost:11434/v1
```

### हेल्थ चेक

```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8080/actuator/prometheus   # मेट्रिक्स
```

---

## 9. API रेफरेंस

### REST API (`/api/v1`)

| Method | Path                         | Purpose                                                                                                                  |
| ------ | ---------------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| POST   | `/ingestion/simulate`        | नकली ईमेल इंजेक्ट करो                                                                                                    |
| GET    | `/tickets/search`            | फिल्टर्ड टिकट लिस्ट (status, category, priority, level, language, sentiment, mode, date range, search, page, size, sort) |
| GET    | `/tickets/facets`            | फिल्टर ड्रॉपडाउन के लिए उपलब्ध वैल्यूज                                                                                   |
| GET    | `/tickets/{id}`              | टिकट डिटेल                                                                                                               |
| GET    | `/tickets/{id}/messages`     | कन्वर्सेशन थ्रेड                                                                                                         |
| GET    | `/tickets/{id}/generation`   | LLM जनरेशन टेलीमेट्री                                                                                                    |
| GET    | `/tickets/{id}/diff`         | AI ड्राफ्ट vs current ड्राफ्ट                                                                                            |
| POST   | `/tickets/{id}/approve`      | Approve & Send                                                                                                           |
| POST   | `/tickets/{id}/manual`       | Manual reply                                                                                                             |
| POST   | `/tickets/{id}/escalate`     | अगले लेवल पर एस्कलेट                                                                                                     |
| POST   | `/tickets/{id}/undo`         | Undo (5-sec विंडो के अंदर)                                                                                               |
| POST   | `/tickets/{id}/co-sign`      | 2-eye co-sign                                                                                                            |
| POST   | `/tickets/{id}/reject`       | 2-eye reject                                                                                                             |
| POST   | `/tickets/{id}/reopen`       | टिकट रीओपन                                                                                                               |
| POST   | `/tickets/{id}/csat`         | CSAT कैप्चर (1-5★)                                                                                                       |
| POST   | `/tickets/{id}/resolution`   | Resolution Prompt Box → नया AI ड्राफ्ट                                                                                   |
| GET    | `/policies`                  | Approval policy matrix                                                                                                   |
| POST   | `/policies`                  | Policy edit                                                                                                              |
| GET    | `/mode`                      | Per-category mode config                                                                                                 |
| POST   | `/mode`                      | Mode set                                                                                                                 |
| POST   | `/mode/promote`              | Category promote (Semi-Auto/Auto)                                                                                        |
| GET    | `/mode/readiness/{category}` | Promotion readiness metrics                                                                                              |
| GET    | `/mode/history`              | Mode change history                                                                                                      |
| GET    | `/templates`                 | Prompt templates list                                                                                                    |
| POST   | `/templates`                 | Template create/edit                                                                                                     |
| GET    | `/incidents`                 | Open incidents (severity filter)                                                                                         |
| GET    | `/training-data/feedback`    | Unused feedback signals                                                                                                  |
| GET    | `/training-data`             | Approved training examples                                                                                               |
| POST   | `/training-data/run`         | Self-learning cycle trigger                                                                                              |
| GET    | `/analytics/overview`        | Live KPIs                                                                                                                |
| GET    | `/analytics/by-category`     | Per-category breakdown                                                                                                   |
| GET    | `/audit`                     | Audit trail (actor, action, resource, date range, search)                                                                |
| GET    | `/audit/facets`              | Audit filter dropdown values                                                                                             |
| GET    | `/knowledge`                 | Knowledge chunks list                                                                                                    |
| POST   | `/knowledge/upload`          | Knowledge document upload (PDF supported)                                                                                |
| POST   | `/knowledge/pipeline-sync`   | Bulk pipeline sync                                                                                                       |

### WebSocket चैनल्स

| चैनल            | इवेंट्स                                                                                                         |
| --------------- | --------------------------------------------------------------------------------------------------------------- |
| `/ws/inbox`     | `ticket.new`, `ticket.status_changed`, `ticket.sla_warning`                                                     |
| `/ws/approval`  | `approval.assigned`, `approval.sla_warning`, `approval.breached`, `approval.2eye_required`, `approval.rejected` |
| `/ws/incident`  | `incident.detected`, `incident.resolved`                                                                        |
| `/ws/dashboard` | kpi deltas                                                                                                      |

---

## सारांश — GENIUSMAIL आर्किटेक्चर एक नज़र में

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│   INGESTION  │────▶│CLASSIFICATION│────▶│  GENERATION  │
│  (मॉड्यूल 1) │     │  (मॉड्यूल 2) │     │  (मॉड्यूल 6) │
│              │     │              │     │              │
│ Dedup        │     │ 32 Category  │     │ RAG Retrieve │
│ PII Mask     │     │ Priority     │     │ Prompt Build │
│ Thread Match │     │ Language     │     │ LLM Call     │
│ Reopen Logic │     │ Sentiment    │     │ Advisor Chain│
└──────┬───────┘     └──────┬───────┘     └──────┬───────┘
       │                    │                     │
       │     ┌──────────────┴─────────────────────┘
       │     │
       ▼     ▼
┌──────────────────┐     ┌──────────────┐     ┌──────────────┐
│   APPROVAL       │────▶│   DELIVERY   │────▶│   TRACKER    │
│  (मॉड्यूल 8)     │     │  (मॉड्यूल 9) │     │  (मॉड्यूल 10)│
│                  │     │              │     │              │
│ Approve/Manual/  │     │ Outbox       │     │ Audit Log    │
│ Escalate/2-Eye   │     │ Undo Window  │     │ Incidents    │
│ AutoSendDecider  │     │ Graph/Stub   │     │ Analytics    │
└──────────────────┘     └──────────────┘     └──────────────┘
       │
       ▼
┌──────────────────┐
│   FEEDBACK       │
│  (मॉड्यूल 11)    │
│                  │
│ Agent Edit →     │
│ Training Example │
│ → RAG Knowledge  │
│ (Monday 02:00)   │
└──────────────────┘

सुरक्षा लेयर: PII मास्किंग (मॉड्यूल 12) — हर LLM कॉल के पहले और बाद में
भाषा लेयर: i18n (मॉड्यूल 13) — auto-ack customer की भाषा में
डेटा लेयर: PostgreSQL + pgvector — OLTP, vectors, FTS, WORM audit
इवेंट लेयर: Kafka — लॉन्ग-टर्म इवेंट स्टोरेज + रीप्ले
```

---

_GENIUSMAIL v0.6.0 — प्रिंसिपल आर्किटेक्ट रिव्यू द्वारा वेरिफाइड_
_सभी मॉड्यूल, फाइलें और डेटाबेस टेबल के साथ कम्पलीट डॉक्यूमेंटेशन_
