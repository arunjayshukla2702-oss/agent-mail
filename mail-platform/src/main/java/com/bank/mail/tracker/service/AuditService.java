package com.bank.mail.tracker.service;

import com.bank.mail.tracker.domain.AuditLog;
import com.bank.mail.tracker.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Writes to the append-only WORM audit log (§16.2). Runs in its own transaction
 * so an audit entry is never rolled back with a failing business transaction.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID actorId, String actorType, String action,
                       String resourceType, String resourceId, Map<String, Object> details) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setActorType(actorType);
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setDetails(details);
        repository.save(log);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> trail(String resourceType, String resourceId) {
        return repository.findTop500ByResourceTypeAndResourceIdOrderByOccurredAtDesc(resourceType, resourceId);
    }
}
