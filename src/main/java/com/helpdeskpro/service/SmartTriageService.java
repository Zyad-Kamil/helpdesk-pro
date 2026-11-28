
package com.helpdeskpro.service;

import com.helpdeskpro.entity.TicketPriority;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class SmartTriageService {

    private static final List<String> CRITICAL_KEYWORDS = List.of(
            "ransomware",
            "cyberattack",
            "cyberattaque",
            "data breach",
            "fuite de donnees",
            "complete outage",
            "panne generale",
            "production down"
    );

    private static final List<String> HIGH_KEYWORDS = List.of(
            "server down",
            "serveur inaccessible",
            "serveur indisponible",
            "service unavailable",
            "service indisponible",
            "database down",
            "network outage",
            "access blocked",
            "acces bloque",
            "urgent"
    );

    private static final List<String> MEDIUM_KEYWORDS = List.of(
            "error",
            "erreur",
            "bug",
            "connection",
            "connexion",
            "slow",
            "lenteur",
            "timeout",
            "login",
            "password",
            "mot de passe"
    );

    private static final List<String> LOW_KEYWORDS = List.of(
            "information",
            "question",
            "documentation",
            "suggestion",
            "improvement",
            "amelioration",
            "feature request"
    );

    public TicketPriority recommendPriority(
            String title,
            String description
    ) {
        String text = normalize(
                (title == null ? "" : title) + " "
                        + (description == null ? "" : description)
        );

        int criticalScore = countMatches(
                text, CRITICAL_KEYWORDS
        ) * 10;

        int highScore = countMatches(
                text, HIGH_KEYWORDS
        ) * 5;

        int mediumScore = countMatches(
                text, MEDIUM_KEYWORDS
        ) * 2;

        int lowScore = countMatches(
                text, LOW_KEYWORDS
        );

        if (criticalScore >= 10) {
            return TicketPriority.CRITICAL;
        }

        if (highScore >= 5) {
            return TicketPriority.HIGH;
        }

        if (mediumScore >= 2) {
            return TicketPriority.MEDIUM;
        }

        if (lowScore >= 1) {
            return TicketPriority.LOW;
        }

        return TicketPriority.MEDIUM;
    }

    private int countMatches(
            String text,
            List<String> keywords
    ) {
        int matches = 0;

        for (String keyword : keywords) {
            String regex = "\\b"
                    + Pattern.quote(keyword)
                    + "\\b";

            if (Pattern.compile(regex)
                    .matcher(text)
                    .find()) {
                matches++;
            }
        }

        return matches;
    }

    private String normalize(String text) {
        return Normalizer.normalize(
                        text, Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
