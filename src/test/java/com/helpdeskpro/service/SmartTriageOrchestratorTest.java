
package com.helpdeskpro.service;

import com.helpdeskpro.dto.CategoryResponse;
import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.dto.TriageSuggestion;
import com.helpdeskpro.entity.TicketPriority;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SmartTriageOrchestratorTest {

    private SmartTriageService priorityService;

    private CategoryRecommendationService categoryService;

    private TechnicianRecommendationService technicianService;

    private SimilarTicketService similarTicketService;

    private SmartTriageOrchestrator orchestrator;

    private static final String TITLE = "Network error";

    private static final String DESCRIPTION =
            "Wi-Fi connection unavailable";

    @BeforeEach
    void setUp() {

        priorityService =
                mock(SmartTriageService.class);

        categoryService =
                mock(CategoryRecommendationService.class);

        technicianService =
                mock(TechnicianRecommendationService.class);

        similarTicketService =
                mock(SimilarTicketService.class);

        orchestrator = new SmartTriageOrchestrator(
                priorityService,
                categoryService,
                technicianService,
                similarTicketService
        );

        when(priorityService.recommendPriority(
                anyString(), anyString()
        )).thenReturn(TicketPriority.MEDIUM);

        when(categoryService.recommendCategory(
                anyString(), anyString()
        )).thenReturn(Optional.empty());

        when(technicianService.recommendTechnician(
                anyString(),
                anyString(),
                anyString(),
                nullable(Long.class)
        )).thenReturn(Optional.empty());

        when(similarTicketService.findSimilarTickets(
                anyString(),
                anyString(),
                nullable(Long.class)
        )).thenReturn(List.of());
    }

    private CategoryResponse createCategory() {

        CategoryResponse category =
                mock(CategoryResponse.class);

        when(category.id()).thenReturn(1L);

        when(category.name()).thenReturn("Network");

        return category;
    }

    private SimilarTicketService.SimilarTicket
    createSimilarTicket(Long id, double similarity) {

        TicketResponse ticket =
                mock(TicketResponse.class);

        when(ticket.id()).thenReturn(id);

        return new SimilarTicketService.SimilarTicket(
                ticket,
                similarity
        );
    }

    @Test
    void shouldReturnRecommendedPriority() {

        when(priorityService.recommendPriority(
                TITLE, DESCRIPTION
        )).thenReturn(TicketPriority.HIGH);

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertEquals(
                TicketPriority.HIGH,
                result.recommendedPriority()
        );
    }

    @Test
    void shouldReturnRecommendedCategory() {

        CategoryResponse category = createCategory();

        when(categoryService.recommendCategory(
                TITLE, DESCRIPTION
        )).thenReturn(Optional.of(category));

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertEquals(
                1L,
                result.recommendedCategoryId()
        );

        assertEquals(
                "Network",
                result.recommendedCategoryName()
        );

        verify(technicianService)
                .recommendTechnician(
                        TITLE,
                        DESCRIPTION,
                        "Network",
                        null
                );
    }

    @Test
    void shouldHandleMissingCategory() {

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertNull(result.recommendedCategoryId());

        assertNull(result.recommendedCategoryName());

        assertEquals(
                TicketPriority.MEDIUM,
                result.recommendedPriority()
        );

        verify(technicianService)
                .recommendTechnician(
                        TITLE,
                        DESCRIPTION,
                        "",
                        null
                );
    }

    @Test
    void shouldHandleMissingTechnician() {

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertNull(result.recommendedTechnicianId());

        assertNull(result.recommendedTechnicianName());

        assertNotNull(result.recommendedPriority());
    }

    @Test
    void shouldReturnSimilarTicketIds() {

        var first = createSimilarTicket(10L, 0.90);

        var second = createSimilarTicket(20L, 0.75);

        when(similarTicketService.findSimilarTickets(
                TITLE, DESCRIPTION, null
        )).thenReturn(List.of(first, second));

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertEquals(
                List.of(10L, 20L),
                result.similarTicketIds()
        );
    }

    @Test
    void shouldGenerateExplanations() {

        var similarTicket =
                createSimilarTicket(10L, 0.85);

        when(similarTicketService.findSimilarTickets(
                TITLE, DESCRIPTION, null
        )).thenReturn(List.of(similarTicket));

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertFalse(result.explanations().isEmpty());

        assertTrue(
                result.explanations()
                        .stream()
                        .anyMatch(text ->
                                text.startsWith("Priorité ")                        )
        );

        assertTrue(
                result.explanations()
                        .stream()
                        .anyMatch(text ->
                                text.contains("Ticket n°10 : 85 %")                        )
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.explanations().add("Invalid")
        );
    }

    @Test
    void shouldForwardCurrentTicketId() {

        orchestrator.analyzeTicket(
                TITLE,
                DESCRIPTION,
                42L
        );

        verify(technicianService)
                .recommendTechnician(
                        TITLE,
                        DESCRIPTION,
                        "",
                        42L
                );

        verify(similarTicketService)
                .findSimilarTickets(
                        TITLE,
                        DESCRIPTION,
                        42L
                );
    }

    @Test
    void shouldAggregateRecommendationResults() {

        CategoryResponse category = createCategory();

        var similarTicket =
                createSimilarTicket(15L, 0.92);

        when(priorityService.recommendPriority(
                TITLE, DESCRIPTION
        )).thenReturn(TicketPriority.HIGH);

        when(categoryService.recommendCategory(
                TITLE, DESCRIPTION
        )).thenReturn(Optional.of(category));

        when(similarTicketService.findSimilarTickets(
                TITLE, DESCRIPTION, null
        )).thenReturn(List.of(similarTicket));

        TriageSuggestion result =
                orchestrator.analyzeTicket(
                        TITLE, DESCRIPTION
                );

        assertAll(
                () -> assertEquals(
                        TicketPriority.HIGH,
                        result.recommendedPriority()
                ),

                () -> assertEquals(
                        1L,
                        result.recommendedCategoryId()
                ),

                () -> assertEquals(
                        "Network",
                        result.recommendedCategoryName()
                ),

                () -> assertEquals(
                        List.of(15L),
                        result.similarTicketIds()
                ),

                () -> assertFalse(
                        result.explanations().isEmpty()
                )
        );
    }
}
