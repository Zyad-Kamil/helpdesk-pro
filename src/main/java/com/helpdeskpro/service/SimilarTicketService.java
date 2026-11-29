
package com.helpdeskpro.service;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SimilarTicketService {

    private final TicketService ticketService;

    private static final double MIN_SIMILARITY = 0.30;

    private static final int MAX_RESULTS = 5;

    private static final Set<String> STOP_WORDS = Set.of(
            "le", "la", "les", "de", "des", "du",
            "un", "une", "et", "en", "pour", "dans",
            "avec", "sur", "est", "sont", "par", "au",
            "aux", "je", "mon", "ma", "mes", "ce",
            "ces", "cette", "il", "elle", "nous",
            "the", "a", "an", "of", "and", "for",
            "in", "on", "with", "is", "are", "to",
            "my", "i", "it", "this", "that",
            "probleme", "problem", "incident",
            "ticket", "demande", "request"
    );

    public SimilarTicketService(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    public record SimilarTicket(
            TicketResponse ticket,
            double similarity
    ) {
        public int similarityPercentage() {
            return (int) Math.round(similarity * 100);
        }
    }

    public List<SimilarTicket> findSimilarTickets(
            String title,
            String description
    ) {
        return findSimilarTickets(
                title, description, null
        );
    }

    public List<SimilarTicket> findSimilarTickets(
            String title,
            String description,
            Long currentTicketId
    ) {
        Map<String, Integer> queryVector =
                buildVector(title, description);

        if (queryVector.isEmpty()) {
            return List.of();
        }

        return ticketService.findAll()
                .stream()

                // Exclude the current ticket.
                .filter(ticket ->
                        currentTicketId == null
                                || !currentTicketId.equals(ticket.id())
                )

                // Only resolved or closed incidents.
                .filter(ticket ->
                        ticket.status() == TicketStatus.RESOLVED
                                || ticket.status() == TicketStatus.CLOSED
                )

                // Calculate cosine similarity.
                .map(ticket -> new SimilarTicket(
                        ticket,
                        cosineSimilarity(
                                queryVector,
                                buildVector(
                                        ticket.title(),
                                        ticket.description()
                                )
                        )
                ))

                // Remove irrelevant results.
                .filter(match ->
                        match.similarity() >= MIN_SIMILARITY
                )

                // Sort from most to least similar.
                .sorted(
                        Comparator
                                .comparingDouble(
                                        SimilarTicket::similarity
                                )
                                .reversed()
                                .thenComparing(
                                        match -> match.ticket().id()
                                )
                )

                // Keep the five best matches.
                .limit(MAX_RESULTS)

                .toList();
    }

    public double calculateSimilarity(
            String firstText,
            String secondText
    ) {
        return cosineSimilarity(
                buildVector(firstText, ""),
                buildVector(secondText, "")
        );
    }

    private Map<String, Integer> buildVector(
            String title,
            String description
    ) {
        Map<String, Integer> vector = new HashMap<>();

        // Title words receive a higher weight.
        addWords(vector, title, 2);

        // Description words receive a standard weight.
        addWords(vector, description, 1);

        return vector;
    }

    private void addWords(
            Map<String, Integer> vector,
            String text,
            int weight
    ) {
        String normalized = normalize(text);

        if (normalized.isEmpty()) {
            return;
        }

        for (String word : normalized.split("\\s+")) {

            if (word.length() < 2
                    || STOP_WORDS.contains(word)) {
                continue;
            }

            vector.merge(
                    word,
                    weight,
                    Integer::sum
            );
        }
    }

    private double cosineSimilarity(
            Map<String, Integer> first,
            Map<String, Integer> second
    ) {
        if (first.isEmpty() || second.isEmpty()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double firstNorm = 0.0;
        double secondNorm = 0.0;

        for (Map.Entry<String, Integer> entry
                : first.entrySet()) {

            double firstValue = entry.getValue();

            double secondValue =
                    second.getOrDefault(entry.getKey(), 0);

            dotProduct += firstValue * secondValue;

            firstNorm += firstValue * firstValue;
        }

        for (int value : second.values()) {
            secondNorm += (double) value * value;
        }

        if (firstNorm == 0.0 || secondNorm == 0.0) {
            return 0.0;
        }

        double similarity =
                dotProduct
                        / (Math.sqrt(firstNorm)
                        * Math.sqrt(secondNorm));

        return Math.max(
                0.0,
                Math.min(1.0, similarity)
        );
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }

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
