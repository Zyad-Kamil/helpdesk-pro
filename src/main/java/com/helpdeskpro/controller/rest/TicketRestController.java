
package com.helpdeskpro.controller.rest;

import com.helpdeskpro.dto.TicketRequest;
import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.service.TicketService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketRestController {

    private final TicketService ticketService;

    public TicketRestController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    // READ ALL
    @GetMapping
    public ResponseEntity<List<TicketResponse>> findAll() {
        return ResponseEntity.ok(ticketService.findAll());
    }

    // READ ONE
    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> findById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ticketService.findById(id));
    }

    // CREATE
    @PostMapping
    public ResponseEntity<TicketResponse> create(
            @Valid @RequestBody TicketRequest request
    ) {
        TicketResponse ticket = ticketService.create(request);

        URI location = URI.create(
                "/api/v1/tickets/" + ticket.id()
        );

        return ResponseEntity
                .created(location)
                .body(ticket);
    }

    // UPDATE
    @PutMapping("/{id}")
    public ResponseEntity<TicketResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody TicketRequest request
    ) {
        return ResponseEntity.ok(
                ticketService.update(id, request)
        );
    }

    // DELETE
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id
    ) {
        ticketService.delete(id);

        return ResponseEntity.noContent().build();
    }
}
