
package com.helpdeskpro.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Input data submitted to the Smart Ticket Triage engine.
 */
public record TriageRequest(

        @NotBlank(message = "The ticket title is required.")
        String title,

        String description,

        Long currentTicketId

) {
}
