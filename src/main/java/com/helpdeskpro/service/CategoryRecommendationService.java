
package com.helpdeskpro.service;

import com.helpdeskpro.dto.CategoryResponse;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class CategoryRecommendationService {

    private final CategoryService categoryService;

    private static final Set<String> STOP_WORDS = Set.of(
            "le", "la", "les", "de", "des", "du",
            "un", "une", "et", "en", "pour", "dans",
            "avec", "sur", "est", "sont", "par",
            "the", "a", "an", "of", "and", "for",
            "in", "on", "with", "is", "are",
            "probleme", "problem", "incident",
            "ticket", "demande", "request"
    );

    public CategoryRecommendationService(
            CategoryService categoryService
    ) {
        this.categoryService = categoryService;
    }

    public Optional<CategoryResponse> recommendCategory(
            String title,
            String description
    ) {
        Set<String> ticketWords = tokenize(
                normalize(title) + " "
                        + normalize(description)
        );

        List<CategoryResponse> categories =
                categoryService.findAll();

        CategoryResponse bestCategory = null;
        int bestScore = 0;
        boolean tied = false;

        for (CategoryResponse category : categories) {

            int score = calculateScore(
                    ticketWords,
                    category
            );

            if (score > bestScore) {
                bestScore = score;
                bestCategory = category;
                tied = false;
            } else if (score > 0 && score == bestScore) {
                tied = true;
            }
        }

        if (tied || bestScore == 0) {
            return Optional.empty();
        }

        return Optional.ofNullable(bestCategory);
    }

    private int calculateScore(
            Set<String> ticketWords,
            CategoryResponse category
    ) {
        Set<String> nameWords =
                tokenize(category.name());

        Set<String> descriptionWords =
                tokenize(category.description());

        int nameMatches =
                countCommonWords(ticketWords, nameWords);

        int descriptionMatches =
                countCommonWords(ticketWords, descriptionWords);

        return nameMatches * 5 + descriptionMatches * 2;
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
