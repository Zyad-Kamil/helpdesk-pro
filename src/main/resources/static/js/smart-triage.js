
document.addEventListener("DOMContentLoaded", function () {
    "use strict";

    const panel = document.getElementById("smart-triage");

    // The script only runs on ticket forms.
    if (!panel) {
        return;
    }

    const titleInput = document.getElementById("title");
    const descriptionInput = document.getElementById("description");
    const priorityInput = document.getElementById("priority");

    const analyzeButton = document.getElementById("triage-analyze");
    const applyButton = document.getElementById("triage-apply");

    const loading = document.getElementById("triage-loading");
    const errorBox = document.getElementById("triage-error");
    const successBox = document.getElementById("triage-success");
    const results = document.getElementById("triage-results");

    const priorityResult = document.getElementById("triage-priority");
    const categoryResult = document.getElementById("triage-category");
    const technicianResult = document.getElementById("triage-technician");

    const explanationsList =
        document.getElementById("triage-explanations");

    const similarList =
        document.getElementById("triage-similar");

    const priorityLabels = {
        LOW: "Basse",
        MEDIUM: "Moyenne",
        HIGH: "Haute",
        CRITICAL: "Critique"
    };

    const priorityColors = {
        LOW: "text-success",
        MEDIUM: "text-info",
        HIGH: "text-warning",
        CRITICAL: "text-danger"
    };

    let latestSuggestion = null;
    let requestVersion = 0;

    function showError(message) {
        errorBox.textContent = message;
        errorBox.hidden = false;
    }

    function resetResults() {
        latestSuggestion = null;
        results.hidden = true;
        errorBox.hidden = true;
        successBox.hidden = true;
        applyButton.disabled = true;
    }

    function invalidateResults() {
        requestVersion++;
        resetResults();
        loading.hidden = true;
        analyzeButton.disabled = false;
    }

    function appendTextItem(list, text, className) {
        const item = document.createElement("li");

        if (className) {
            item.className = className;
        }

        item.textContent = text;
        list.appendChild(item);
    }

    function renderSuggestion(suggestion) {

        latestSuggestion = suggestion;

        const priority = suggestion.recommendedPriority;

        priorityResult.textContent =
            priorityLabels[priority] || "Non déterminée";

        priorityResult.className =
            "fw-bold mt-1 " + (priorityColors[priority] || "");

        categoryResult.textContent =
            suggestion.recommendedCategoryName
            || "Aucune catégorie pertinente";

        technicianResult.textContent =
            suggestion.recommendedTechnicianName
            || "Aucun technicien pertinent";

        explanationsList.replaceChildren();

        const explanations = suggestion.explanations || [];

        if (explanations.length === 0) {
            appendTextItem(
                explanationsList,
                "Aucune justification disponible."
            );
        } else {
            explanations.forEach(function (explanation) {
                appendTextItem(explanationsList, explanation);
            });
        }

        similarList.replaceChildren();

        const similarIds = suggestion.similarTicketIds || [];

        if (similarIds.length === 0) {
            appendTextItem(
                similarList,
                "Aucun ticket similaire trouvé.",
                "list-group-item text-body-secondary"
            );
        } else {
            similarIds.forEach(function (id) {

                if (!/^\d+$/.test(String(id))) {
                    return;
                }

                const item = document.createElement("li");
                item.className = "list-group-item";

                const link = document.createElement("a");

                link.href =
                    panel.dataset.ticketBase
                    + encodeURIComponent(id);

                link.textContent = "Consulter le ticket n°" + id;
                link.target = "_blank";
                link.rel = "noopener noreferrer";

                item.appendChild(link);
                similarList.appendChild(item);
            });
        }

        applyButton.disabled =
            !Object.hasOwn(priorityLabels, priority);

        results.hidden = false;
    }

    analyzeButton.addEventListener("click", async function () {

        const version = ++requestVersion;

        resetResults();

        const title = titleInput.value.trim();
        const description = descriptionInput.value.trim();

        if (!title) {
            showError(
                "Veuillez renseigner le titre du ticket."
            );

            titleInput.focus();
            return;
        }

        const ticketId = panel.dataset.ticketId;

        const payload = {
            title: title,
            description: description,
            currentTicketId: ticketId ? Number(ticketId) : null
        };

        analyzeButton.disabled = true;
        loading.hidden = false;

        try {

            const response = await fetch(
                panel.dataset.endpoint,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        "Accept": "application/json"
                    },
                    body: JSON.stringify(payload)
                }
            );

            if (!response.ok) {
                throw new Error(
                    "Erreur HTTP " + response.status
                );
            }

            const suggestion = await response.json();

            // Ignore outdated responses if the ticket changed.
            if (version !== requestVersion) {
                return;
            }

            renderSuggestion(suggestion);

        } catch (error) {

            if (version !== requestVersion) {
                return;
            }

            console.error("Smart Triage:", error);

            showError(
                "Impossible d'analyser le ticket. "
                + "Veuillez réessayer."
            );

        } finally {

            if (version === requestVersion) {
                loading.hidden = true;
                analyzeButton.disabled = false;
            }
        }
    });

    applyButton.addEventListener("click", function () {

        if (!latestSuggestion) {
            return;
        }

        const recommendedPriority =
            latestSuggestion.recommendedPriority;

        const optionExists = Array.from(
            priorityInput.options
        ).some(function (option) {
            return option.value === recommendedPriority;
        });

        if (!optionExists) {
            showError("La priorité recommandée est invalide.");
            return;
        }

        priorityInput.value = recommendedPriority;

        priorityInput.dispatchEvent(
            new Event("change", { bubbles: true })
        );

        successBox.hidden = false;
    });

    titleInput.addEventListener("input", invalidateResults);

    descriptionInput.addEventListener(
        "input",
        invalidateResults
    );

    priorityInput.addEventListener("change", function () {
        successBox.hidden = true;
    });

    resetResults();
});
