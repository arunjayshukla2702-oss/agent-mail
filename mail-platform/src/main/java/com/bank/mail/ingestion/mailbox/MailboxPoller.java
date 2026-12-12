package com.bank.mail.ingestion.mailbox;

import com.bank.mail.shared.config.AppProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the dummy Outlook mailbox on a fixed cadence — the §5.1 "polling fallback"
 * path, running against the stub instead of Microsoft Graph. Disabled when the real
 * Graph integration is enabled or {@code app.mailbox.stub-enabled=false}.
 *
 * <p>Live-demo effect: seed 100 mails, then watch the inbox drain batch-by-batch
 * every poll cycle while tickets stream into the UI over WebSocket.
 */
@Component
@ConditionalOnProperty(name = "app.mailbox.stub-enabled", havingValue = "true", matchIfMissing = true)
public class MailboxPoller {

    private final MailboxService mailboxService;
    private final AppProperties props;

    public MailboxPoller(MailboxService mailboxService, AppProperties props) {
        this.mailboxService = mailboxService;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${app.mailbox.poll-ms:15000}", initialDelayString = "${app.mailbox.poll-ms:15000}")
    public void poll() {
        if (props.getGraph().isEnabled()) {
            return;   // real Graph ingestion owns the mailbox
        }
        mailboxService.pump(props.getMailbox().getBatchSize());
    }

    /**
     * Reliability sweep (default: every 2 hours). Re-scans the whole mailbox and
     * drains anything the incremental poll missed — mails whose LLM call failed
     * (left unread for retry), notifications lost during a crash, etc. Batch pull
     * on a time basis complements the fast poll; it does not replace it, so the
     * <30s acknowledgement SLA (§1) is unaffected.
     */
    @Scheduled(cron = "${app.mailbox.reconcile-cron:0 0 */2 * * *}")
    public void reconcile() {
        if (props.getGraph().isEnabled()) {
            return;
        }
        var stats = mailboxService.pump(Integer.MAX_VALUE);
        org.slf4j.LoggerFactory.getLogger(MailboxPoller.class)
                .info("Mailbox reconciliation sweep: {}", stats);
    }
}
