
package com.helpdeskpro.service;

import com.helpdeskpro.dto.TechnicianResponse;
import com.helpdeskpro.dto.TechnicianProfileResponse;
import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TechnicianRecommendationServiceTest {

    private TechnicianService technicianService;
    private TicketService ticketService;

    private TechnicianRecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        technicianService = mock(TechnicianService.class);
        ticketService = mock(TicketService.class);

        recommendationService =
                new TechnicianRecommendationService(
                        technicianService,
                        ticketService
                );

        when(technicianService.findAll())
                .thenReturn(List.of());

        when(ticketService.findAll())
                .thenReturn(List.of());
    }

    private TechnicianResponse createTechnician(
            Long id,
            boolean active,
            String specialization,
            String biography
    ) {
        TechnicianProfileResponse profile =
                new TechnicianProfileResponse(
                        id,
                        id,
                        "Technician " + id,
                        "0600000000",
                        specialization,
                        biography
                );

        return new TechnicianResponse(
                id,
                "Technician",
                String.valueOf(id),
                "technician" + id + "@example.com",
                active,
                profile
        );
    }

    private TicketResponse createTicket(
            Long id,
            Long technicianId,
            TicketStatus status
    ) {
        TicketResponse ticket = mock(TicketResponse.class);

        when(ticket.id()).thenReturn(id);
        when(ticket.technicianId()).thenReturn(technicianId);
        when(ticket.status()).thenReturn(status);

        return ticket;
    }

    @Test
    void shouldRecommendRelevantSpecialization() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, true, "Network Wi-Fi", ""),
                createTechnician(2L, true, "Software Java", "")
        ));

        var result = recommendationService.recommendTechnician(
                "Network problem",
                "Wi-Fi connection",
                "Network"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
        assertTrue(result.specializationMatches() > 0);
    }

    @Test
    void shouldUseBiographyForMatching() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(
                        1L, true,
                        "IT Support",
                        "Experienced in Kubernetes Docker"
                )
        ));

        var result = recommendationService.recommendTechnician(
                "Kubernetes",
                "Docker deployment",
                "Cloud"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
        assertEquals(2, result.biographyMatches());
        assertEquals(6.0, result.score(), 0.0001);
    }

    @Test
    void shouldExcludeInactiveTechnicians() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, false, "Network Wi-Fi", ""),
                createTechnician(2L, true, "Network", "")
        ));

        var result = recommendationService.recommendTechnician(
                "Network",
                "Wi-Fi",
                "Network"
        ).orElseThrow();

        assertEquals(2L, result.technician().id());
    }

    @Test
    void shouldExcludeTechniciansWithoutProfile() {

        TechnicianResponse technician =
                new TechnicianResponse(
                        1L,
                        "John",
                        "Doe",
                        "john@example.com",
                        true,
                        null
                );

        when(technicianService.findAll())
                .thenReturn(List.of(technician));

        assertTrue(
                recommendationService.recommendTechnician(
                        "Network", "Wi-Fi", "Network"
                ).isEmpty()
        );
    }

    @Test
    void shouldPreferLessBusyTechnician() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, true, "Network", ""),
                createTechnician(2L, true, "Network", "")
        ));

        TicketResponse ticket1 =
                createTicket(10L, 1L, TicketStatus.OPEN);

        TicketResponse ticket2 =
                createTicket(11L, 1L, TicketStatus.IN_PROGRESS);

        when(ticketService.findAll())
                .thenReturn(List.of(ticket1, ticket2));

        var result = recommendationService.recommendTechnician(
                "Network", "", "Network"
        ).orElseThrow();

        assertEquals(2L, result.technician().id());
        assertEquals(0L, result.activeTickets());
        assertEquals(10.0, result.score(), 0.0001);
    }


    @Test
    void shouldIgnoreResolvedAndClosedTickets() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, true, "Network", "")
        ));

        TicketResponse ticket1 =
                createTicket(10L, 1L, TicketStatus.RESOLVED);

        TicketResponse ticket2 =
                createTicket(11L, 1L, TicketStatus.CLOSED);

        TicketResponse ticket3 =
                createTicket(12L, 1L, TicketStatus.OPEN);

        when(ticketService.findAll())
                .thenReturn(List.of(ticket1, ticket2, ticket3));

        var result = recommendationService.recommendTechnician(
                "Network", "", "Network"
        ).orElseThrow();

        assertEquals(1L, result.activeTickets());
        assertEquals(8.0, result.score(), 0.0001);
    }



    @Test
    void shouldExcludeCurrentTicketFromWorkload() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, true, "Network", "")
        ));

        TicketResponse ticket1 =
                createTicket(10L, 1L, TicketStatus.OPEN);

        TicketResponse ticket2 =
                createTicket(11L, 1L, TicketStatus.IN_PROGRESS);

        when(ticketService.findAll())
                .thenReturn(List.of(ticket1, ticket2));

        var result = recommendationService.recommendTechnician(
                "Network", "", "Network", 10L
        ).orElseThrow();

        assertEquals(1L, result.activeTickets());
        assertEquals(8.0, result.score(), 0.0001);
    }


    @Test
    void shouldReturnEmptyWithoutRelevantSkills() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(1L, true, "Accounting", "Finance")
        ));

        assertTrue(
                recommendationService.recommendTechnician(
                        "Kubernetes", "Docker", "Cloud"
                ).isEmpty()
        );
    }

    @Test
    void shouldReturnEmptyWithoutTechnicians() {

        assertTrue(
                recommendationService.recommendTechnician(
                        "Network", "Wi-Fi", "Network"
                ).isEmpty()
        );
    }

    @Test
    void shouldResolvePerfectTieByTechnicianId() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(2L, true, "Network", ""),
                createTechnician(1L, true, "Network", "")
        ));

        var result = recommendationService.recommendTechnician(
                "Network", "", "Network"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
    }
    @Test
    void shouldRecommendEnglishTechnicianForFrenchTicket() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(
                        1L, true,
                        "Network Server",
                        "Firewall configuration"
                ),
                createTechnician(
                        2L, true,
                        "Accounting",
                        "Finance"
                )
        ));

        var result = recommendationService.recommendTechnician(
                "Panne réseau",
                "Erreur de connexion au serveur",
                "Réseau"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
        assertTrue(result.specializationMatches() > 0);
    }

    @Test
    void shouldRecommendFrenchTechnicianForEnglishTicket() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(
                        1L, true,
                        "Sécurité réseau",
                        "Configuration de pare-feu"
                ),
                createTechnician(
                        2L, true,
                        "Développement logiciel",
                        "Java Spring Boot"
                )
        ));

        var result = recommendationService.recommendTechnician(
                "Network security incident",
                "Firewall configuration error",
                "Security"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
        assertTrue(result.specializationMatches() > 0);
        assertTrue(result.biographyMatches() > 0);
    }

    @Test
    void shouldRecognizeBilingualDatabaseSkills() {

        when(technicianService.findAll()).thenReturn(List.of(
                createTechnician(
                        1L, true,
                        "Database PostgreSQL",
                        "Backup and restore"
                ),
                createTechnician(
                        2L, true,
                        "Hardware",
                        "Printer maintenance"
                )
        ));

        var result = recommendationService.recommendTechnician(
                "Base de données PostgreSQL",
                "Erreur de sauvegarde et restauration",
                "Base de données"
        ).orElseThrow();

        assertEquals(1L, result.technician().id());
        assertTrue(result.specializationMatches() > 0);
        assertTrue(result.biographyMatches() > 0);
    }
}

