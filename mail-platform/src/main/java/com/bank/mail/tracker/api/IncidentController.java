package com.bank.mail.tracker.api;

import com.bank.mail.tracker.domain.IncidentRecord;
import com.bank.mail.tracker.service.IncidentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Incident dashboard API (§19.1 /incidents). */
@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public List<IncidentRecord> open(@RequestParam(required = false) String severity) {
        return incidentService.open(severity);
    }
}
