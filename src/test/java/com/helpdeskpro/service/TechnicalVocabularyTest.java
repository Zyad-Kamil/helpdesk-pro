
package com.helpdeskpro.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TechnicalVocabularyTest {

    @Test
    void shouldHandleNullInput() {
        assertEquals(
                "",
                TechnicalVocabulary.canonicalize(null)
        );
    }

    @Test
    void shouldHandleBlankInput() {
        assertEquals(
                "",
                TechnicalVocabulary.canonicalize("   ")
        );
    }

    @Test
    void shouldRemoveAccentsAndPunctuation() {
        assertEquals(
                "reseau connexion",
                TechnicalVocabulary.normalize(
                        "RÉSEAU, Connexion !"
                )
        );
    }

    @Test
    void shouldTranslateFrenchTechnicalWords() {
        assertEquals(
                "network server connection",
                TechnicalVocabulary.canonicalize(
                        "Réseau serveur connexion"
                )
        );
    }

    @Test
    void shouldPreserveEnglishTechnicalWords() {
        assertEquals(
                "network server connection",
                TechnicalVocabulary.canonicalize(
                        "Network server connection"
                )
        );
    }

    @Test
    void shouldNormalizeMultiWordExpressions() {
        assertEquals(
                "database password firewall",
                TechnicalVocabulary.canonicalize(
                        "Base de données, mot de passe, pare-feu"
                )
        );
    }

    @Test
    void shouldNormalizePluralForms() {
        assertEquals(
                "network server connection",
                TechnicalVocabulary.canonicalize(
                        "Réseaux serveurs connexions"
                )
        );
    }

    @Test
    void shouldNormalizeMixedLanguages() {
        assertEquals(
                "network server backup deployment",
                TechnicalVocabulary.canonicalize(
                        "Network serveur sauvegarde deployment"
                )
        );
    }

    @Test
    void shouldNormalizeWifiVariants() {
        assertEquals(
                "wifi wifi wifi",
                TechnicalVocabulary.canonicalize(
                        "Wi-Fi WIFI wi fi"
                )
        );
    }

    @Test
    void shouldPreserveUnknownTechnicalTerms() {
        assertEquals(
                "kubernetes docker postgresql",
                TechnicalVocabulary.canonicalize(
                        "Kubernetes Docker PostgreSQL"
                )
        );
    }

    @Test
    void shouldRespectWordBoundaries() {
        assertEquals(
                "serveurxyz",
                TechnicalVocabulary.canonicalize(
                        "serveurxyz"
                )
        );
    }

    @Test
    void shouldBeIdempotent() {

        String first =
                TechnicalVocabulary.canonicalize(
                        "Connexion serveur et base de données"
                );

        String second =
                TechnicalVocabulary.canonicalize(first);

        assertEquals(first, second);
    }

    @Test
    void shouldProduceEquivalentBilingualVocabulary() {

        String french =
                TechnicalVocabulary.canonicalize(
                        "Réseau serveur sécurité sauvegarde"
                );

        String english =
                TechnicalVocabulary.canonicalize(
                        "Network server security backup"
                );

        assertEquals(french, english);
    }

    @Test
    void shouldNormalizeSecurityExpressions() {
        assertEquals(
                "databreach ransomware cyberattack",
                TechnicalVocabulary.canonicalize(
                        "Fuite de données rançongiciel cyberattaque"
                )
        );
    }
}
