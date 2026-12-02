
package com.helpdeskpro.controller;

import com.helpdeskpro.dto.TriageRequest;
import com.helpdeskpro.dto.TriageSuggestion;
import com.helpdeskpro.service.SmartTriageOrchestrator;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoint for Smart Ticket Triage recommendations.
 *
 * The analysis does not modify or persist tickets.
 */
@RestController
@RequestMapping("/api/v1/triage")
public class SmartTriageController {

    private final SmartTriageOrchestrator orchestrator;

    public SmartTriageController(
            SmartTriageOrchestrator orchestrator
    ) {
        this.orchestrator = orchestrator;
    }

    @PostMapping(
            value = "/analyze",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<TriageSuggestion> analyze(
            @Valid @RequestBody TriageRequest request
    ) {

        TriageSuggestion suggestion =
                orchestrator.analyzeTicket(
                        request.title(),
                        request.description(),
                        request.currentTicketId()
                );

        return ResponseEntity.ok(suggestion);
    }
}
