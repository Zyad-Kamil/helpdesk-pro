
package com.helpdeskpro.service;

import com.helpdeskpro.dto.TechnicianResponse;
import com.helpdeskpro.dto.TechnicianProfileResponse;
import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class TechnicianRecommendationService {

    private final TechnicianService technicianService;
    private final TicketService ticketService;

    private static final Set<String> STOP_WORDS = Set.of(
            "le", "la", "les", "de", "des", "du",
            "un", "une", "et", "en", "pour", "dans",
            "avec", "sur", "est", "sont", "par", "au",
            "the", "a", "an", "of", "and", "for",
            "in", "on", "with", "is", "are",
            "probleme", "problem", "incident",
            "ticket", "demande", "request"
    );

    public TechnicianRecommendationService(
            TechnicianService technicianService,
            TicketService ticketService
    ) {
        this.technicianService = technicianService;
        this.ticketService = ticketService;
    }

    public record TechnicianMatch(
            TechnicianResponse technician,
            int specializationMatches,
            int biographyMatches,
            long activeTickets,
            double score
    ) {
    }

    public Optional<TechnicianMatch> recommendTechnician(
            String title,
            String description,
            String categoryName
    ) {
        return recommendTechnician(
                title, description, categoryName, null
        );
    }

    public Optional<TechnicianMatch> recommendTechnician(
            String title,
            String description,
            String categoryName,
            Long currentTicketId
    ) {
        Set<String> ticketWords = tokenize(
                normalize(title) + " "
                        + normalize(description) + " "
                        + normalize(categoryName)
        );

        if (ticketWords.isEmpty()) {
            return Optional.empty();
        }

        Map<Long, Long> workload =
                calculateWorkload(currentTicketId);

        return technicianService.findAll()
                .stream()
                .filter(TechnicianResponse::active)
                .filter(t -> t.profile() != null)
                .map(t -> calculateMatch(
                        t,
                        ticketWords,
                        workload.getOrDefault(t.id(), 0L)
                ))
                .filter(match -> match.score() > 0)
                .sorted(
                        Comparator
                                .comparingDouble(
                                        TechnicianMatch::score
                                )
                                .reversed()
                                .thenComparingLong(
                                        TechnicianMatch::activeTickets
                                )
                                .thenComparing(
                                        match -> match.technician().id()
                                )
                )
                .findFirst();
    }

    private Map<Long, Long> calculateWorkload(
            Long currentTicketId
    ) {
        Map<Long, Long> workload = new HashMap<>();

        for (TicketResponse ticket : ticketService.findAll()) {

            if (currentTicketId != null
                    && currentTicketId.equals(ticket.id())) {
                continue;
            }

            boolean activeTicket =
                    ticket.status() == TicketStatus.OPEN
                            || ticket.status() == TicketStatus.IN_PROGRESS;

            if (activeTicket && ticket.technicianId() != null) {
                workload.merge(
                        ticket.technicianId(),
                        1L,
                        Long::sum
                );
            }
        }

        return workload;
    }

    private TechnicianMatch calculateMatch(
            TechnicianResponse technician,
            Set<String> ticketWords,
            long activeTickets
    ) {
        TechnicianProfileResponse profile =
                technician.profile();

        Set<String> specializationWords =
                tokenize(profile.specialization());

        Set<String> biographyWords =
                tokenize(profile.biography());

        int specializationMatches = countCommonWords(
                ticketWords, specializationWords
        );

        int biographyMatches = countCommonWords(
                ticketWords, biographyWords
        );

        double skillScore =
                specializationMatches * 10.0
                        + biographyMatches * 3.0;

        double workloadFactor =
                1.0 + 0.25 * activeTickets;

        double finalScore =
                skillScore / workloadFactor;

        return new TechnicianMatch(
                technician,
                specializationMatches,
                biographyMatches,
                activeTickets,
                finalScore
        );
    }

    private int countCommonWords(
            Set<String> first,
            Set<String> second
    ) {
        Set<String> intersection = new HashSet<>(first);
        intersection.retainAll(second);
        return intersection.size();
    }

    private Set<String> tokenize(String text) {
        Set<String> words = new HashSet<>(
                Arrays.asList(normalize(text).split("\\s+"))
        );

        words.removeIf(word ->
                word.length() < 2
                        || STOP_WORDS.contains(word)
        );

        return words;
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
