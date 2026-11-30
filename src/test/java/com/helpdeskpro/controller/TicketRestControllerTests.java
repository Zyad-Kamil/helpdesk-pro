
package com.helpdeskpro.controller;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketPriority;
import com.helpdeskpro.entity.TicketStatus;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebTest
class TicketRestControllerTests extends AbstractWebTests {

    private static final String BASE_URL = "/api/v1/tickets";

    private static final long UNKNOWN_ID = Long.MAX_VALUE;

    private static final String VALID_JSON = """
            {
                "title": "Network incident",
                "description": "Internet connection unavailable",
                "requesterName": "Alice Martin",
                "requesterEmail": "alice@example.com",
                "priority": "HIGH"
            }
            """;

    // ==================================================
    // READ
    // ==================================================

    @Test
    void emptyListReturnsEmptyJsonArray() throws Exception {
        this.mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listReturnsExistingTickets() throws Exception {
        newTicket("Network incident");
        newTicket("Printer incident");

        this.mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void findByIdReturnsExistingTicket() throws Exception {
        TicketResponse ticket = newTicket("Network incident");

        this.mockMvc.perform(get(BASE_URL + "/" + ticket.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ticket.id()))
                .andExpect(jsonPath("$.title").value("Network incident"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void unknownTicketReturns404() throws Exception {
        this.mockMvc.perform(get(BASE_URL + "/" + UNKNOWN_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.path")
                        .value(BASE_URL + "/" + UNKNOWN_ID));
    }

    // ==================================================
    // CREATE
    // ==================================================

    @Test
    void createReturns201AndPersistsTicket() throws Exception {
        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Network incident"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("HIGH"));

        assertThat(this.ticketService.findAll()).hasSize(1);

        TicketResponse created =
                this.ticketService.findAll().getFirst();

        assertThat(created.title()).isEqualTo("Network incident");
        assertThat(created.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(created.priority()).isEqualTo(TicketPriority.HIGH);
    }

    @Test
    void creationReturnsLocationHeader() throws Exception {
        var result = this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();

        TicketResponse created =
                this.ticketService.findAll().getFirst();

        assertThat(result.getResponse().getHeader("Location"))
                .isEqualTo(BASE_URL + "/" + created.id());
    }

    @Test
    void missingPriorityDefaultsToMedium() throws Exception {
        String json = """
                {
                    "title": "Printer incident",
                    "description": "Printer unavailable",
                    "requesterName": "Alice Martin",
                    "requesterEmail": "alice@example.com"
                }
                """;

        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    // ==================================================
    // UPDATE
    // ==================================================

    @Test
    void updateReturns200AndPersistsChanges() throws Exception {
        TicketResponse ticket = newTicket("Before update");

        this.mockMvc.perform(put(BASE_URL + "/" + ticket.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ticket.id()))
                .andExpect(jsonPath("$.title").value("Network incident"))
                .andExpect(jsonPath("$.priority").value("HIGH"));

        TicketResponse updated =
                this.ticketService.findById(ticket.id());

        assertThat(updated.title()).isEqualTo("Network incident");
        assertThat(updated.priority()).isEqualTo(TicketPriority.HIGH);
    }

    @Test
    void updateUnknownTicketReturns404() throws Exception {
        this.mockMvc.perform(put(BASE_URL + "/" + UNKNOWN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void closedTicketCannotBeUpdated() throws Exception {
        TicketResponse ticket = closedTicket("Closed incident");

        this.mockMvc.perform(put(BASE_URL + "/" + ticket.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value(containsString("clôturé")));

        assertThat(this.ticketService.findById(ticket.id()).title())
                .isEqualTo("Closed incident");
    }

    // ==================================================
    // DELETE
    // ==================================================

    @Test
    void deleteReturns204AndRemovesTicket() throws Exception {
        TicketResponse ticket = newTicket("To delete");

        this.mockMvc.perform(delete(BASE_URL + "/" + ticket.id()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(this.ticketService.findAll()).isEmpty();

        this.mockMvc.perform(get(BASE_URL + "/" + ticket.id()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteUnknownTicketReturns404() throws Exception {
        this.mockMvc.perform(delete(BASE_URL + "/" + UNKNOWN_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ==================================================
    // VALIDATION
    // ==================================================

    @Test
    void blankTitleReturns400() throws Exception {
        String json = """
                {
                    "title": "",
                    "description": "Network issue",
                    "requesterName": "Alice Martin",
                    "requesterEmail": "alice@example.com",
                    "priority": "HIGH"
                }
                """;

        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        assertThat(this.ticketService.findAll()).isEmpty();
    }

    @Test
    void invalidEmailReturns400() throws Exception {
        String json = VALID_JSON.replace(
                "alice@example.com", "invalid-email");

        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.requesterEmail").exists());

        assertThat(this.ticketService.findAll()).isEmpty();
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void invalidPriorityReturns400() throws Exception {
        String json = VALID_JSON.replace("HIGH", "UNKNOWN");

        this.mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nonNumericIdentifierReturns400() throws Exception {
        this.mockMvc.perform(get(BASE_URL + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists());
    }
}
