package com.bank.mail.generation.api;

import com.bank.mail.generation.domain.GenerationOutcome;
import com.bank.mail.generation.service.GenerationService;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.service.TicketService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Resolution Prompt Box (§20.5) — Semi-Tech/Tech types a plain-English root cause
 * and the system reformats it into an on-brand customer reply (a new AI draft).
 */
@RestController
@RequestMapping("/api/v1/tickets")
public class ResolutionController {

    private final TicketService ticketService;
    private final GenerationService generationService;

    public ResolutionController(TicketService ticketService, GenerationService generationService) {
        this.ticketService = ticketService;
        this.generationService = generationService;
    }

    @PostMapping("/{id}/resolution")
    public GenerationOutcome generate(@PathVariable UUID id, @RequestBody ResolutionRequest request) {
        Ticket ticket = ticketService.require(id);
        return generationService.generateFromResolution(ticket, request.rootCause());
    }

    public record ResolutionRequest(@NotBlank String rootCause) { }
}
