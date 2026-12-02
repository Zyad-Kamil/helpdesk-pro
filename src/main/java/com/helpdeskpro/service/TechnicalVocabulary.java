
package com.helpdeskpro.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shared bilingual technical vocabulary used by
 * the Smart Ticket Triage recommendation engine.
 */
public final class TechnicalVocabulary {

    private TechnicalVocabulary() {
    }

    private static final Map<String, String> PHRASES =
            Map.ofEntries(
                    Map.entry("base de donnees", "database"),
                    Map.entry("bases de donnees", "database"),
                    Map.entry("mot de passe", "password"),
                    Map.entry("mots de passe", "password"),
                    Map.entry("pare feu", "firewall"),
                    Map.entry("disque dur", "harddisk"),
                    Map.entry("hard disk", "harddisk"),
                    Map.entry("adresse ip", "ip"),
                    Map.entry("ip address", "ip"),
                    Map.entry("courrier electronique", "email"),
                    Map.entry("e mail", "email"),
                    Map.entry("wi fi", "wifi"),
                    Map.entry("machine virtuelle", "vm"),
                    Map.entry("virtual machine", "vm"),
                    Map.entry("fuite de donnees", "databreach"),
                    Map.entry("data breach", "databreach"),
                    Map.entry("mise a jour", "update"),
                    Map.entry("mises a jour", "update"),
                    Map.entry("update", "update")
            );

    private static final Map<String, String> WORDS =
            Map.ofEntries(
                    Map.entry("reseau", "network"),
                    Map.entry("reseaux", "network"),
                    Map.entry("networks", "network"),

                    Map.entry("serveur", "server"),
                    Map.entry("serveurs", "server"),
                    Map.entry("servers", "server"),

                    Map.entry("connexion", "connection"),
                    Map.entry("connexions", "connection"),
                    Map.entry("connections", "connection"),

                    Map.entry("logiciel", "software"),
                    Map.entry("logiciels", "software"),

                    Map.entry("materiel", "hardware"),
                    Map.entry("equipement", "hardware"),

                    Map.entry("securite", "security"),
                    Map.entry("cybersecurite", "cybersecurity"),

                    Map.entry("cyberattaque", "cyberattack"),
                    Map.entry("rancongiciel", "ransomware"),

                    Map.entry("deploiement", "deployment"),
                    Map.entry("sauvegarde", "backup"),
                    Map.entry("sauvegardes", "backup"),

                    Map.entry("restauration", "restore"),
                    Map.entry("stockage", "storage"),

                    Map.entry("imprimante", "printer"),
                    Map.entry("imprimantes", "printer"),
                    Map.entry("impression", "printing"),

                    Map.entry("erreur", "error"),
                    Map.entry("erreurs", "error"),
                    Map.entry("errors", "error"),

                    Map.entry("panne", "outage"),
                    Map.entry("lenteur", "slow"),
                    Map.entry("lent", "slow"),
                    Map.entry("lente", "slow"),

                    Map.entry("acces", "access"),
                    Map.entry("bloque", "blocked"),
                    Map.entry("indisponible", "unavailable"),

                    Map.entry("authentification", "authentication"),
                    Map.entry("autorisation", "authorization"),

                    Map.entry("utilisateur", "user"),
                    Map.entry("utilisateurs", "user"),
                    Map.entry("users", "user"),

                    Map.entry("application", "application"),
                    Map.entry("applications", "application"),

                    Map.entry("messagerie", "email"),
                    Map.entry("courriel", "email"),

                    Map.entry("maintenance", "maintenance"),
                    Map.entry("configuration", "configuration"),

                    Map.entry("conteneur", "container"),
                    Map.entry("conteneurs", "container"),
                    Map.entry("containers", "container"),

                    Map.entry("virtualisation", "virtualization"),
                    Map.entry("chiffrement", "encryption"),
                    Map.entry("certificat", "certificate"),

                    Map.entry("routeur", "router"),
                    Map.entry("commutateur", "switch"),

                    Map.entry("navigateur", "browser"),
                    Map.entry("systeme", "system"),
                    Map.entry("systemes", "system"),

                    Map.entry("fichier", "file"),
                    Map.entry("fichiers", "file"),
                    Map.entry("files", "file"),

                    Map.entry("probleme", "problem"),
                    Map.entry("problemes", "problem"),
                    Map.entry("demande", "request"),

                    Map.entry("amelioration", "improvement")
            );

    private record PhraseRule(
            Pattern pattern,
            String replacement
    ) {
    }

    private static final List<PhraseRule> PHRASE_RULES =
            PHRASES.entrySet()
                    .stream()
                    .sorted((first, second) ->
                            Integer.compare(
                                    second.getKey().length(),
                                    first.getKey().length()
                            )
                    )
                    .map(entry -> new PhraseRule(
                            Pattern.compile(
                                    "\\b"
                                            + Pattern.quote(entry.getKey())
                                            + "\\b"
                            ),
                            entry.getValue()
                    ))
                    .toList();

    /**
     * Normalizes text without changing its vocabulary.
     */
    public static String normalize(String text) {

        if (text == null) {
            return "";
        }

        return Normalizer.normalize(
                        text,
                        Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Converts French and English technical terms
     * into a shared canonical vocabulary.
     */
    public static String canonicalize(String text) {

        String normalized = normalize(text);

        if (normalized.isEmpty()) {
            return "";
        }

        // Process multi-word expressions first.
        for (PhraseRule rule : PHRASE_RULES) {

            normalized = rule.pattern()
                    .matcher(normalized)
                    .replaceAll(rule.replacement());
        }

        String[] tokens = normalized.split("\\s+");

        // Convert individual technical words.
        for (int i = 0; i < tokens.length; i++) {

            tokens[i] = WORDS.getOrDefault(
                    tokens[i],
                    tokens[i]
            );
        }

        return String.join(" ", tokens);
    }
}
