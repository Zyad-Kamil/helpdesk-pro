
package com.helpdeskpro.service;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimilarTicketServiceTest {

    private TicketService ticketService;
    private SimilarTicketService similarTicketService;

    private static final double DELTA = 0.0001;

    @BeforeEach
    void setUp() {
        ticketService = mock(TicketService.class);

        similarTicketService =
                new SimilarTicketService(ticketService);

        when(ticketService.findAll())
                .thenReturn(List.of());
    }

    private TicketResponse createTicket(
            Long id,
            String title,
            String description,
            TicketStatus status
    ) {
        TicketResponse ticket = mock(TicketResponse.class);

        when(ticket.id()).thenReturn(id);
        when(ticket.title()).thenReturn(title);
        when(ticket.description()).thenReturn(description);
        when(ticket.status()).thenReturn(status);

        return ticket;
    }

    @Test
    void shouldReturnOneForIdenticalTexts() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Network connection error",
                        "Network connection error"
                );

        assertEquals(1.0, similarity, DELTA);
    }

    @Test
    void shouldReturnZeroForDifferentTexts() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Network connection",
                        "Keyboard hardware"
                );

        assertEquals(0.0, similarity, DELTA);
    }

    @Test
    void shouldCalculatePartialSimilarityCorrectly() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Erreur connexion réseau",
                        "Erreur connexion Wi-Fi"
                );

        // Both texts contain three canonical tokens.
        // Two tokens are shared: error and connection.
        // Wi-Fi is normalized into a single token: wifi.
        double expected =
                2.0 / (Math.sqrt(3) * Math.sqrt(3));

        assertEquals(expected, similarity, DELTA);
    }

    @Test
    void shouldNormalizeAccentsAndCase() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "RÉSEAU CONNEXION",
                        "reseau connexion"
                );

        assertEquals(1.0, similarity, DELTA);
    }

    @Test
    void shouldHandleNullAndEmptyTexts() {

        assertEquals(
                0.0,
                similarTicketService.calculateSimilarity(
                        null, null
                ),
                DELTA
        );

        assertEquals(
                0.0,
                similarTicketService.calculateSimilarity(
                        "", "Network"
                ),
                DELTA
        );

        assertEquals(
                0.0,
                similarTicketService.calculateSimilarity(
                        "Network", null
                ),
                DELTA
        );
    }

    @Test
    void shouldIgnoreStopWords() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Le réseau et la connexion",
                        "réseau connexion"
                );

        assertEquals(1.0, similarity, DELTA);
    }

    @Test
    void shouldOnlyReturnResolvedAndClosedTickets() {

        TicketResponse resolved = createTicket(
                1L, "Network error", "",
                TicketStatus.RESOLVED
        );

        TicketResponse closed = createTicket(
                2L, "Network error", "",
                TicketStatus.CLOSED
        );

        TicketResponse open = createTicket(
                3L, "Network error", "",
                TicketStatus.OPEN
        );

        TicketResponse inProgress = createTicket(
                4L, "Network error", "",
                TicketStatus.IN_PROGRESS
        );

        when(ticketService.findAll()).thenReturn(
                List.of(resolved, closed, open, inProgress)
        );

        var results =
                similarTicketService.findSimilarTickets(
                        "Network error", ""
                );

        assertEquals(2, results.size());
        assertEquals(1L, results.get(0).ticket().id());
        assertEquals(2L, results.get(1).ticket().id());
    }

    @Test
    void shouldExcludeCurrentTicket() {

        TicketResponse current = createTicket(
                1L, "Network error", "",
                TicketStatus.RESOLVED
        );

        TicketResponse previous = createTicket(
                2L, "Network error", "",
                TicketStatus.RESOLVED
        );

        when(ticketService.findAll()).thenReturn(
                List.of(current, previous)
        );

        var results =
                similarTicketService.findSimilarTickets(
                        "Network error", "", 1L
                );

        assertEquals(1, results.size());
        assertEquals(2L, results.getFirst().ticket().id());
    }

    @Test
    void shouldRankTicketsBySimilarity() {

        TicketResponse partial = createTicket(
                1L, "Network connection", "",
                TicketStatus.RESOLVED
        );

        TicketResponse exact = createTicket(
                2L, "Network connection error", "",
                TicketStatus.RESOLVED
        );

        when(ticketService.findAll()).thenReturn(
                List.of(partial, exact)
        );

        var results =
                similarTicketService.findSimilarTickets(
                        "Network connection error", ""
                );

        assertEquals(2, results.size());

        assertEquals(2L, results.get(0).ticket().id());
        assertEquals(1L, results.get(1).ticket().id());

        assertTrue(
                results.get(0).similarity()
                        > results.get(1).similarity()
        );

        assertEquals(
                100,
                results.getFirst().similarityPercentage()
        );
    }

    @Test
    void shouldLimitResultsToFiveTickets() {

        List<TicketResponse> tickets = new ArrayList<>();

        for (long id = 1; id <= 8; id++) {

            tickets.add(createTicket(
                    id,
                    "Network connection error",
                    "",
                    TicketStatus.RESOLVED
            ));
        }

        when(ticketService.findAll())
                .thenReturn(tickets);

        var results =
                similarTicketService.findSimilarTickets(
                        "Network connection error", ""
                );

        assertEquals(5, results.size());

        assertEquals(1L, results.getFirst().ticket().id());
        assertEquals(5L, results.getLast().ticket().id());
    }

    @Test
    void shouldExcludeTicketsBelowSimilarityThreshold() {

        TicketResponse relevant = createTicket(
                1L, "Network connection error", "",
                TicketStatus.RESOLVED
        );

        TicketResponse irrelevant = createTicket(
                2L, "Keyboard hardware failure", "",
                TicketStatus.RESOLVED
        );

        TicketResponse weakMatch = createTicket(
                3L,
                "Network printer keyboard screen mouse hardware",
                "",
                TicketStatus.RESOLVED
        );

        when(ticketService.findAll()).thenReturn(
                List.of(relevant, irrelevant, weakMatch)
        );

        var results =
                similarTicketService.findSimilarTickets(
                        "Network connection error", ""
                );

        assertEquals(1, results.size());
        assertEquals(1L, results.getFirst().ticket().id());
    }

    @Test
    void shouldReturnEmptyWhenNoTicketsExist() {

        var results =
                similarTicketService.findSimilarTickets(
                        "Network connection error", ""
                );

        assertTrue(results.isEmpty());
    }
    @Test
    void shouldCalculatePerfectBilingualNetworkSimilarity() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Erreur connexion réseau",
                        "Network connection error"
                );

        assertEquals(1.0, similarity, DELTA);
    }

    @Test
    void shouldRecognizeBilingualDatabaseExpressions() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Base de données sauvegarde",
                        "Database backup"
                );

        assertEquals(1.0, similarity, DELTA);
    }

    @Test
    void shouldRejectUnrelatedBilingualTickets() {

        double similarity =
                similarTicketService.calculateSimilarity(
                        "Panne serveur",
                        "Printer configuration"
                );

        assertEquals(0.0, similarity, DELTA);
    }
}
