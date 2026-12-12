package com.bank.mail.tracker.service;

import com.bank.mail.tracker.domain.IncidentRecord;
import com.bank.mail.tracker.repository.IncidentRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Raises and lists incidents (§15) — PII leaks, hallucinations, wrong sends, etc. */
@Service
public class IncidentService {

    private final IncidentRecordRepository repository;

    public IncidentService(IncidentRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public IncidentRecord raise(UUID ticketId, String type, String severity, String detectedBy, String description) {
        IncidentRecord incident = new IncidentRecord();
        incident.setTicketId(ticketId);
        incident.setType(type);
        incident.setSeverity(severity);
        incident.setDetectedBy(detectedBy);
        incident.setDescription(description);
        return repository.save(incident);
    }

    @Transactional(readOnly = true)
    public List<IncidentRecord> open(String severity) {
        return severity == null
                ? repository.findByResolvedAtIsNullOrderByDetectedAtDesc()
                : repository.findBySeverityAndResolvedAtIsNull(severity);
    }
}
