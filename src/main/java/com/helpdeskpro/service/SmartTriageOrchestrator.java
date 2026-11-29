
package com.helpdeskpro.service;

import com.helpdeskpro.dto.CategoryResponse;
import com.helpdeskpro.dto.TriageSuggestion;
import com.helpdeskpro.entity.TicketPriority;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SmartTriageOrchestrator {

    private final SmartTriageService smartTriageService;
    private final CategoryRecommendationService categoryRecommendationService;
    private final TechnicianRecommendationService technicianRecommendationService;
    private final SimilarTicketService similarTicketService;

    public SmartTriageOrchestrator(
            SmartTriageService smartTriageService,
            CategoryRecommendationService categoryRecommendationService,
            TechnicianRecommendationService technicianRecommendationService,
            SimilarTicketService similarTicketService
    ) {
        this.smartTriageService = smartTriageService;
        this.categoryRecommendationService = categoryRecommendationService;
        this.technicianRecommendationService = technicianRecommendationService;
        this.similarTicketService = similarTicketService;
    }

    public TriageSuggestion analyzeTicket(
            String title,
            String description
    ) {
        return analyzeTicket(title, description, null);
    }

    public TriageSuggestion analyzeTicket(
            String title,
            String description,
            Long currentTicketId
    ) {

        List<String> explanations = new ArrayList<>();

        // 1. Analyse de la priorité.

        TicketPriority priority =
                smartTriageService.recommendPriority(
                        title,
                        description
                );

        explanations.add(explainPriority(priority));

        // 2. Classification du ticket.

        var category =
                categoryRecommendationService.recommendCategory(
                        title,
                        description
                );

        Long categoryId = category
                .map(CategoryResponse::id)
                .orElse(null);

        String categoryName = category
                .map(CategoryResponse::name)
                .orElse(null);

        if (category.isPresent()) {

            explanations.add(
                    "Catégorie recommandée : "
                            + categoryName
                            + ". Cette catégorie présente la meilleure "
                            + "correspondance lexicale avec le ticket."
            );

        } else {

            explanations.add(
                    "Aucune catégorie suffisamment pertinente "
                            + "ou non ambiguë n'a été identifiée. "
                            + "Une sélection manuelle est recommandée."
            );
        }

        // 3. Recommandation du technicien.

        var technician =
                technicianRecommendationService
                        .recommendTechnician(
                                title,
                                description,
                                categoryName == null
                                        ? ""
                                        : categoryName,
                                currentTicketId
                        );

        Long technicianId = null;
        String technicianName = null;

        if (technician.isPresent()) {

            var recommendation = technician.get();
            var selectedTechnician = recommendation.technician();

            technicianId = selectedTechnician.id();

            technicianName =
                    selectedTechnician.firstName()
                            + " "
                            + selectedTechnician.lastName();

            explanations.add(
                    "Technicien recommandé : "
                            + technicianName
                            + ". Correspondances avec la spécialisation : "
                            + recommendation.specializationMatches()
                            + ", correspondances avec la biographie : "
                            + recommendation.biographyMatches()
                            + ", tickets actifs : "
                            + recommendation.activeTickets()
                            + "."
            );

        } else {

            explanations.add(
                    "Aucun technicien actif disposant de "
                            + "compétences suffisamment pertinentes "
                            + "n'a été identifié."
            );
        }

        // 4. Recherche des incidents historiques.

        var similarTickets =
                similarTicketService.findSimilarTickets(
                        title,
                        description,
                        currentTicketId
                );

        List<Long> similarTicketIds =
                similarTickets.stream()
                        .map(match -> match.ticket().id())
                        .toList();

        if (similarTickets.isEmpty()) {

            explanations.add(
                    "Aucun ticket résolu ou fermé présentant "
                            + "une similarité textuelle suffisante "
                            + "n'a été trouvé."
            );

        } else {

            explanations.add(
                    similarTickets.size()
                            + " ticket(s) historique(s) similaire(s) "
                            + "identifié(s) grâce à la similarité cosinus."
            );

            for (var match : similarTickets) {

                explanations.add(
                        "Ticket n°" + match.ticket().id()
                                + " : "
                                + match.similarityPercentage()
                                + " % de similarité textuelle."
                );
            }
        }

        // 5. Agrégation des recommandations.

        return new TriageSuggestion(
                priority,
                categoryId,
                categoryName,
                technicianId,
                technicianName,
                List.copyOf(explanations),
                similarTicketIds
        );
    }

    private String explainPriority(TicketPriority priority) {

        return switch (priority) {

            case CRITICAL ->
                    "Priorité critique : des mots-clés associés "
                            + "à des incidents critiques ont été détectés. "
                            + "Une intervention immédiate est recommandée.";

            case HIGH ->
                    "Priorité haute : des mots-clés associés "
                            + "à des incidents urgents ont été détectés. "
                            + "Un traitement rapide est recommandé.";

            case MEDIUM ->
                    "Priorité moyenne : des termes associés "
                            + "à des incidents courants ont été détectés "
                            + "ou la priorité par défaut a été retenue.";

            case LOW ->
                    "Priorité basse : le contenu correspond "
                            + "à une demande non urgente selon "
                            + "les règles de classification.";
        };
    }
}
