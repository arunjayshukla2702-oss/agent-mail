package com.bank.mail.ingestion.service;

import com.bank.mail.approval.policy.ApprovalPolicyService;
import com.bank.mail.approval.service.AutoDispatchService;
import com.bank.mail.classification.domain.ClassificationCompute;
import com.bank.mail.classification.service.ClassificationService;
import com.bank.mail.delivery.service.DeliveryService;
import com.bank.mail.generation.domain.DraftCompute;
import com.bank.mail.generation.domain.GenerationOutcome;
import com.bank.mail.generation.service.GenerationService;
import com.bank.mail.i18n.translator.AckTranslator;
import com.bank.mail.ingestion.domain.InboundEmail;
import com.bank.mail.ingestion.domain.IngestionResult;
import com.bank.mail.shared.event.DomainEvent;
import com.bank.mail.shared.event.EventPublisher;
import com.bank.mail.ticket.domain.Direction;
import com.bank.mail.ticket.domain.SenderType;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.service.TicketService;
import com.bank.mail.tracker.service.AuditService;
import com.bank.mail.web.realtime.RealtimeBroadcaster;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * The single transactional commit at the end of ingestion (§B fix). The LLM calls
 * (classification + generation) already ran in {@link IngestionService} OUTSIDE any
 * transaction; here everything is persisted atomically and the outbound send is
 * <b>enqueued</b> (never sent) so it commits with the state change. A separate bean
 * so Spring's {@code @Transactional} proxy actually applies (no self-invocation).
 */
@Service
public class IngestionCommitService {

    private final TicketService ticketService;
    private final ClassificationService classificationService;
    private final GenerationService generationService;
    private final AutoDispatchService autoDispatch;
    private final ApprovalPolicyService policyService;
    private final AckTranslator ackTranslator;
    private final DeliveryService deliveryService;
    private final RealtimeBroadcaster broadcaster;
    private final EventPublisher eventPublisher;
    private final AuditService auditService;

    public IngestionCommitService(TicketService ticketService, ClassificationService classificationService,
                                  GenerationService generationService, AutoDispatchService autoDispatch,
                                  ApprovalPolicyService policyService, AckTranslator ackTranslator,
                                  DeliveryService deliveryService, RealtimeBroadcaster broadcaster,
                                  EventPublisher eventPublisher, AuditService auditService) {
        this.ticketService = ticketService;
        this.classificationService = classificationService;
        this.generationService = generationService;
        this.autoDispatch = autoDispatch;
        this.policyService = policyService;
        this.ackTranslator = ackTranslator;
        this.deliveryService = deliveryService;
        this.broadcaster = broadcaster;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Transactional
    public IngestionResult persistNew(InboundEmail email, String maskedBody, String maskedName,
                                      ClassificationCompute cc, DraftCompute dc) {
        Ticket ticket = ticketService.createInbound(email.from(), maskedName,
                email.conversationId(), email.internetMessageId());
        ticketService.recordMessage(ticket, Direction.INBOUND, SenderType.CUSTOMER, null, maskedBody, false, false);

        ticket = ticketService.applyClassification(ticket, cc.result());
        classificationService.persist(ticket.getId(), cc.record());
        GenerationOutcome draft = generationService.persistDraft(ticket, dc);

        auditService.record(null, "ai", "TICKET_CREATED", "ticket", ticket.getId().toString(),
                Map.of("ticketNumber", ticket.getTicketNumber(), "category", cc.result().categoryCode()));
        broadcaster.broadcast("inbox", "ticket.new", summary(ticket));
        eventPublisher.publish(DomainEvent.of("ticket.created", "ticket", ticket.getId().toString(),
                Map.of("category", cc.result().categoryCode(), "priority", cc.result().priority().name())));

        AutoDispatchService.Result dispatch = decideDispatch(ticket, draft);
        return result("NEW", ticket, draft, dispatch);
    }

    @Transactional
    public IngestionResult persistReopen(Ticket match, String maskedBody, ClassificationCompute cc, DraftCompute dc) {
        Ticket ticket = ticketService.reopen(match);
        ticketService.recordMessage(ticket, Direction.INBOUND, SenderType.CUSTOMER, null, maskedBody, false, false);

        ticket = ticketService.applyClassification(ticket, cc.result());
        classificationService.persist(ticket.getId(), cc.record());
        GenerationOutcome draft = generationService.persistDraft(ticket, dc);

        auditService.record(null, "ai", "TICKET_REOPENED", "ticket", ticket.getId().toString(),
                Map.of("ticketNumber", ticket.getTicketNumber(), "reopenCount", ticket.getReopenCount()));
        broadcaster.broadcast("inbox", "ticket.status_changed", summary(ticket));
        AutoDispatchService.Result dispatch = decideDispatch(ticket, draft);
        return result("REOPEN", ticket, draft, dispatch);
    }

    @Transactional
    public IngestionResult persistAppend(Ticket match, String maskedBody, DraftCompute dc) {
        ticketService.recordMessage(match, Direction.INBOUND, SenderType.CUSTOMER, null, maskedBody, false, false);
        GenerationOutcome draft = generationService.persistDraft(match, dc);
        broadcaster.broadcast("inbox", "ticket.status_changed", summary(match));
        AutoDispatchService.Result dispatch = decideDispatch(match, draft);
        return result("APPEND", match, draft, dispatch);
    }

    private AutoDispatchService.Result decideDispatch(Ticket ticket, GenerationOutcome draft) {
        AutoDispatchService.Result dispatch = autoDispatch.dispatch(ticket, draft);
        if (dispatch != AutoDispatchService.Result.AUTO_SENT) {
            maybeAutoAck(ticket);
        }
        return dispatch;
    }

    private void maybeAutoAck(Ticket ticket) {
        if (policyService.forCategory(ticket.getCategoryCode()).isAutoAck()) {
            deliveryService.sendAutoAck(ticket, ackTranslator.ack(ticket.getLanguage(), ticket.getTicketNumber()));
        }
    }

    private IngestionResult result(String action, Ticket ticket, GenerationOutcome draft,
                                   AutoDispatchService.Result dispatch) {
        return new IngestionResult(false, action, ticket.getId(), ticket.getTicketNumber(),
                ticket.getCategoryCode(), priorityName(ticket), ticket.getLanguage(), draft.confidence(),
                draft.messageId(), draft.accepted(), dispatch.name(),
                dispatch == AutoDispatchService.Result.AUTO_SENT);
    }

    private Map<String, Object> summary(Ticket ticket) {
        Map<String, Object> map = new HashMap<>();
        map.put("ticketId", ticket.getId().toString());
        map.put("ticketNumber", ticket.getTicketNumber());
        map.put("category", ticket.getCategoryCode());
        map.put("priority", priorityName(ticket));
        map.put("status", ticket.getStatus().name());
        map.put("customer", ticket.getCustomerNameMasked());
        return map;
    }

    private String priorityName(Ticket ticket) {
        return ticket.getPriority() == null ? null : ticket.getPriority().name();
    }
}
