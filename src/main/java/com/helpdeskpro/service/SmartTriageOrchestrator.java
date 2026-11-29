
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

    private final CategoryRecommendationService
            categoryRecommendationService;

    private final TechnicianRecommendationService
            technicianRecommendationService;

    private final SimilarTicketService similarTicketService;

    public SmartTriageOrchestrator(
            SmartTriageService smartTriageService,
            CategoryRecommendationService categoryRecommendationService,
            TechnicianRecommendationService technicianRecommendationService,
            SimilarTicketService similarTicketService
    ) {
        this.smartTriageService = smartTriageService;

        this.categoryRecommendationService =
                categoryRecommendationService;

        this.technicianRecommendationService =
                technicianRecommendationService;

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

        // 1. Recommend priority.

        TicketPriority priority =
                smartTriageService.recommendPriority(
                        title,
                        description
                );

        explanations.add(
                "Recommended priority: " + priority
                        + ". Based on urgency-related keywords "
                        + "or the default priority."
        );

        // 2. Recommend category.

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
                    "Recommended category: " + categoryName
                            + ". Selected through keyword matching."
            );

        } else {

            explanations.add(
                    "No unambiguous category recommendation "
                            + "could be generated."
            );
        }

        // 3. Recommend technician.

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

            var selectedTechnician =
                    recommendation.technician();

            technicianId = selectedTechnician.id();

            technicianName =
                    selectedTechnician.firstName()
                            + " "
                            + selectedTechnician.lastName();

            explanations.add(
                    "Recommended technician: "
                            + technicianName
                            + ". Specialization matches: "
                            + recommendation.specializationMatches()
                            + ", biography matches: "
                            + recommendation.biographyMatches()
                            + ", active tickets: "
                            + recommendation.activeTickets()
                            + "."
            );

        } else {

            explanations.add(
                    "No active technician with relevant "
                            + "skills could be recommended."
            );
        }

        // 4. Retrieve similar historical tickets.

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
                    "No sufficiently similar resolved "
                            + "or closed tickets were found."
            );

        } else {

            explanations.add(
                    similarTickets.size()
                            + " similar historical ticket(s) found "
                            + "using cosine similarity."
            );

            for (var match : similarTickets) {

                explanations.add(
                        "Ticket #" + match.ticket().id()
                                + ": "
                                + match.similarityPercentage()
                                + "% textual similarity."
                );
            }
        }

        // 5. Aggregate all recommendations.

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
}
