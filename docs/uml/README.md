# HelpDesk Pro — Documentation UML

## Présentation

Cette documentation présente la modélisation fonctionnelle, structurelle, comportementale et technique de HelpDesk Pro, une application de gestion des incidents informatiques développée dans le cadre d'un projet universitaire JEE.

Elle décrit également Smart Ticket Triage, un moteur de recommandation explicable intégré à l'application.

## Catalogue des diagrammes

| Nº | Diagramme | Source PlantUML |
|---|---|---|
| 01 | Cas d'utilisation | [Source](01-use-case.puml) |
| 02 | Classes métier | [Source](02-domain-class.puml) |
| 03 | Classes techniques | [Source](03-technical-class.puml) |
| 04 | Séquence — Création d'un ticket | [Source](04-sequence-ticket.puml) |
| 05 | Séquence — Smart Ticket Triage | [Source](05-sequence-smart-triage.puml) |
| 06 | Séquence — API REST CRUD | [Source](06-sequence-rest-api.puml) |
| 07 | États-transitions | [Source](07-state-machine.puml) |
| 08 | Activités — Smart Ticket Triage | [Source](08-activity-triage.puml) |
| 09 | Composants | [Source](09-component.puml) |
| 10 | Déploiement | [Source](10-deployment.puml) |

## Organisation

- Les fichiers `.puml` constituent les sources modifiables des diagrammes.
- Le dossier `exports/` est destiné aux représentations graphiques au format SVG.

## Périmètre architectural

La documentation couvre :

- L'architecture monolithique en couches.
- Le modèle relationnel et les associations JPA.
- Les contrôleurs Spring MVC et REST.
- Les services et les règles métier.
- Le cycle de vie des tickets.
- Le moteur Smart Ticket Triage et ses algorithmes.
- La persistance H2 embarquée.
- Le déploiement local de l'application.

## Technologies de modélisation

- UML 2
- PlantUML
- SVG

## Maintenance

Les diagrammes doivent être actualisés lors de toute modification significative du modèle de données, des règles métier, des interfaces ou de l'architecture technique.

La documentation représente la version cible intégrant les contributions des différentes branches de développement. Sa conformité doit être vérifiée après leur fusion.
