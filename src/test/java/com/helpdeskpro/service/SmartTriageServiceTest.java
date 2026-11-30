
package com.helpdeskpro.service;

import com.helpdeskpro.entity.TicketPriority;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SmartTriageServiceTest {

    private final SmartTriageService service =
            new SmartTriageService();

    @Test
    void shouldRecommendCriticalForCyberattack() {
        assertEquals(
                TicketPriority.CRITICAL,
                service.recommendPriority(
                        "Cyberattaque",
                        "Un ransomware a été détecté."
                )
        );
    }

    @Test
    void shouldRecommendCriticalForDataBreach() {
        assertEquals(
                TicketPriority.CRITICAL,
                service.recommendPriority(
                        "FUITE DE DONNÉES",
                        "Incident de sécurité détecté."
                )
        );
    }

    @Test
    void shouldRecommendHighForServerOutage() {
        assertEquals(
                TicketPriority.HIGH,
                service.recommendPriority(
                        "Serveur inaccessible",
                        "Impossible de se connecter."
                )
        );
    }

    @Test
    void shouldSupportEnglishDescriptions() {
        assertEquals(
                TicketPriority.HIGH,
                service.recommendPriority(
                        "Service unavailable",
                        "Users cannot access the application."
                )
        );
    }

    @Test
    void shouldRecommendMediumForConnectionError() {
        assertEquals(
                TicketPriority.MEDIUM,
                service.recommendPriority(
                        "Erreur de connexion",
                        "Problème de mot de passe."
                )
        );
    }

    @Test
    void shouldRecommendLowForDocumentation() {
        assertEquals(
                TicketPriority.LOW,
                service.recommendPriority(
                        "Documentation",
                        "Demande d'information."
                )
        );
    }

    @Test
    void shouldDefaultToMediumForUnknownIncident() {
        assertEquals(
                TicketPriority.MEDIUM,
                service.recommendPriority(
                        "Incident inhabituel",
                        "Comportement inattendu."
                )
        );
    }

    @Test
    void shouldHandleNullInputs() {
        assertEquals(
                TicketPriority.MEDIUM,
                service.recommendPriority(null, null)
        );

        assertEquals(
                TicketPriority.MEDIUM,
                service.recommendPriority("", "")
        );
    }

    @Test
    void shouldPrioritizeMostSevereIncident() {
        assertEquals(
                TicketPriority.CRITICAL,
                service.recommendPriority(
                        "Erreur urgente",
                        "Un ransomware a été détecté."
                )
        );
    }

    @Test
    void shouldAvoidPartialWordMatches() {
        assertEquals(
                TicketPriority.LOW,
                service.recommendPriority(
                        "Documentation",
                        "Information about debugging."
                )
        );
    }
}
