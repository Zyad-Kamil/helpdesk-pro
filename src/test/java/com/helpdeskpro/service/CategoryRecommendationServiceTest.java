
package com.helpdeskpro.service;

import com.helpdeskpro.dto.CategoryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoryRecommendationServiceTest {

    private CategoryService categoryService;
    private CategoryRecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        categoryService = mock(CategoryService.class);

        recommendationService =
                new CategoryRecommendationService(categoryService);

        when(categoryService.findAll()).thenReturn(List.of(
                new CategoryResponse(
                        1L,
                        "Network",
                        "Network connection Wi-Fi internet réseau connexion"
                ),
                new CategoryResponse(
                        2L,
                        "Hardware",
                        "Computer keyboard screen matériel écran clavier"
                ),
                new CategoryResponse(
                        3L,
                        "Software",
                        "Application software bug logiciel erreur"
                ),
                new CategoryResponse(
                        4L,
                        "Security",
                        "Cyberattack ransomware sécurité cyberattaque"
                )
        ));
    }

    @Test
    void shouldRecommendNetworkCategory() {
        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Problème réseau",
                        "Connexion Wi-Fi impossible."
                );

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().id());
        assertEquals("Network", result.get().name());
    }

    @Test
    void shouldRecommendHardwareCategory() {
        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Écran cassé",
                        "Le clavier ne fonctionne plus."
                );

        assertTrue(result.isPresent());
        assertEquals("Hardware", result.get().name());
    }

    @Test
    void shouldRecommendSoftwareCategory() {
        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Application bug",
                        "Software error detected."
                );

        assertTrue(result.isPresent());
        assertEquals("Software", result.get().name());
    }

    @Test
    void shouldRecommendSecurityCategory() {
        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Cyberattaque",
                        "Un ransomware a été détecté."
                );

        assertTrue(result.isPresent());
        assertEquals("Security", result.get().name());
    }

    @Test
    void shouldReturnEmptyForUnknownIncident() {
        assertTrue(
                recommendationService.recommendCategory(
                        "Situation inhabituelle",
                        "Comportement inattendu."
                ).isEmpty()
        );
    }

    @Test
    void shouldHandleNullInputs() {
        assertTrue(
                recommendationService.recommendCategory(
                        null, null
                ).isEmpty()
        );
    }

    @Test
    void shouldHandleEmptyCategoryList() {
        when(categoryService.findAll())
                .thenReturn(List.of());

        assertTrue(
                recommendationService.recommendCategory(
                        "Network",
                        "Connection issue"
                ).isEmpty()
        );
    }

    @Test
    void shouldReturnEmptyWhenCategoriesAreTied() {
        when(categoryService.findAll()).thenReturn(List.of(
                new CategoryResponse(
                        1L, "Network", "connection"
                ),
                new CategoryResponse(
                        2L, "Software", "connection"
                )
        ));

        assertTrue(
                recommendationService.recommendCategory(
                        "Connection", ""
                ).isEmpty()
        );
    }

    @Test
    void shouldGiveMoreWeightToCategoryName() {
        when(categoryService.findAll()).thenReturn(List.of(
                new CategoryResponse(
                        1L, "Network", "Infrastructure"
                ),
                new CategoryResponse(
                        2L, "Software", "Network"
                )
        ));

        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Network", ""
                );

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().id());
    }

    @Test
    void shouldUseNewCategoriesDynamically() {
        when(categoryService.findAll()).thenReturn(List.of(
                new CategoryResponse(
                        5L,
                        "Cloud",
                        "Azure AWS Kubernetes Docker"
                )
        ));

        Optional<CategoryResponse> result =
                recommendationService.recommendCategory(
                        "Kubernetes",
                        "Docker deployment issue."
                );

        assertTrue(result.isPresent());
        assertEquals("Cloud", result.get().name());

        verify(categoryService).findAll();
    }
    @Test
    void shouldRecommendEnglishCategoryForFrenchTicket() {

        var category = mock(
                com.helpdeskpro.dto.CategoryResponse.class
        );

        when(category.id()).thenReturn(1L);
        when(category.name()).thenReturn("Network");
        when(category.description())
                .thenReturn("Server connection");

        when(categoryService.findAll())
                .thenReturn(List.of(category));

        var result = recommendationService.recommendCategory(
                "Problème réseau",
                "Erreur de connexion au serveur"
        ).orElseThrow();

        assertEquals(1L, result.id());
    }

    @Test
    void shouldRecommendFrenchCategoryForEnglishTicket() {

        var category = mock(
                com.helpdeskpro.dto.CategoryResponse.class
        );

        when(category.id()).thenReturn(2L);
        when(category.name()).thenReturn("Sécurité");
        when(category.description())
                .thenReturn("Pare-feu et chiffrement");

        when(categoryService.findAll())
                .thenReturn(List.of(category));

        var result = recommendationService.recommendCategory(
                "Security incident",
                "Firewall encryption error"
        ).orElseThrow();

        assertEquals(2L, result.id());
    }

    @Test
    void shouldRecognizeBilingualMultiWordExpressions() {

        var category = mock(
                com.helpdeskpro.dto.CategoryResponse.class
        );

        when(category.id()).thenReturn(3L);
        when(category.name()).thenReturn("Database");
        when(category.description())
                .thenReturn("Database backup");

        when(categoryService.findAll())
                .thenReturn(List.of(category));

        var result = recommendationService.recommendCategory(
                "Base de données",
                "Erreur de sauvegarde"
        ).orElseThrow();

        assertEquals(3L, result.id());
    }
}
