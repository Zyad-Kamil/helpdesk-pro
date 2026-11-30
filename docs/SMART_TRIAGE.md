
# Smart Ticket Triage

## 1. Overview

Smart Ticket Triage is an intelligent decision-support
module integrated into HelpDesk Pro.

Its purpose is to assist IT support teams in analyzing,
classifying, prioritizing and assigning incoming tickets.

The system generates explainable recommendations while
keeping the final decision under human control.

## 2. Main Features

- Automatic priority recommendation.
- Dynamic category recommendation.
- Technician recommendation based on technical skills.
- Technician workload balancing.
- Historical ticket retrieval.
- Cosine similarity-based text comparison.
- French and English technical vocabulary recognition.
- Explainable recommendations.
- REST endpoint for ticket analysis.
- Integration into the ticket creation interface.

## 3. Technical Architecture

The module follows a layered architecture and integrates
with the existing Spring Boot application.

### Components

| Component | Responsibility |
|---|---|
| SmartTriageService | Priority classification |
| CategoryRecommendationService | Category recommendation |
| TechnicianRecommendationService | Technician matching and workload balancing |
| SimilarTicketService | Historical ticket retrieval |
| TechnicalVocabulary | Shared bilingual text normalization |
| SmartTriageOrchestrator | Recommendation orchestration |
| SmartTriageController | REST communication |
| TriageRequest | Analysis input DTO |
| TriageSuggestion | Recommendation output DTO |
| smart-triage.js | Frontend interaction |

## 4. Recommendation Algorithms

### 4.1 Priority Classification

The priority engine analyzes the ticket title and
description using weighted urgency-related keywords.

Supported priority levels:

- CRITICAL
- HIGH
- MEDIUM
- LOW

The engine uses deterministic classification rules.

### 4.2 Category Recommendation

Categories are dynamically retrieved from the database.

The algorithm compares normalized ticket tokens with
category names and descriptions.

Category names receive a higher weight than descriptions.

When no relevant category exists or multiple categories
have identical best scores, no recommendation is returned.

### 4.3 Technician Recommendation

Technician selection considers:

- Technical specialization.
- Professional biography.
- Current active ticket workload.
- Technician availability.

Inactive technicians and technicians without a profile
are excluded from the recommendation process.

### 4.4 Historical Ticket Similarity

The system compares incoming tickets with previously
resolved or closed tickets using cosine similarity.

Cosine similarity is defined as:

    similarity(A, B) = (A . B) / (||A|| * ||B||)

Text normalization and tokenization are applied before
the similarity calculation.

Relevant historical tickets can assist support teams
in identifying recurring incidents.

### 4.5 Bilingual Technical Vocabulary

TechnicalVocabulary centralizes text normalization
and technical synonym recognition.

It supports French and English technical terminology,
allowing equivalent concepts to be compared consistently.

This shared component reduces code duplication and
improves recommendation consistency.

## 5. Explainability

The module provides explanations alongside its
recommendations.

Users can understand why a priority, category or
technician has been suggested.

Historical ticket similarity scores also provide
additional context.

The system does not automatically impose its decisions.

## 6. Technologies

- Java 21
- Spring Boot
- Spring MVC
- Spring Data JPA
- H2 Database
- Thymeleaf
- JavaScript
- Bootstrap
- JUnit 5
- Mockito
- Maven
- Git and GitHub

## 7. Software Engineering Principles

The implementation follows:

- Separation of concerns.
- Single Responsibility Principle.
- Dependency injection.
- Don't Repeat Yourself (DRY).
- Layered architecture.
- DTO-based communication.
- Automated testing.
- Human-in-the-loop decision-making.

## 8. Testing

Automated tests cover:

- Priority classification.
- Category recommendation.
- Technician recommendation.
- Workload balancing.
- Cosine similarity.
- Historical ticket filtering.
- Bilingual vocabulary.
- Recommendation orchestration.
- Recommendation explanations.
- Empty and null input scenarios.

Run the complete test suite:

    ./mvnw clean verify

On Windows:

    .\mvnw.cmd clean verify

## 9. Limitations

The current implementation uses deterministic rules,
weighted lexical matching and vector similarity.

It does not rely on a trained machine learning model
or an external large language model.

Recommendation quality depends on the available
categories, technician profiles and historical tickets.

## 10. Future Improvements

- Semantic embeddings.
- Machine learning-based ticket classification.
- Automatic resolution suggestions.
- Recommendation feedback collection.
- Continuous improvement using historical data.
- Advanced recommendation performance metrics.

## 11. Conclusion

Smart Ticket Triage extends HelpDesk Pro beyond
traditional CRUD operations by introducing automated,
explainable and bilingual decision-support capabilities.

The module helps reduce manual ticket classification
effort and supports more consistent IT service management.
