# État du projet

Dernière mise à jour : 30/11/2026, mission 06.

## Exigences du cahier des charges

| Exigence | État |
|---|---|
| Spring Boot, MVC, Data JPA, Thymeleaf | Implémenté : interface MVC complète |
| H2 embarquée | Implémenté (fichier) |
| H2 présente dans le repository | Implémenté : `data/demo/helpdesk.mv.db` (80 tickets fictifs), versionnable, copiée au premier démarrage |
| Cinq entités JPA minimum | Implémenté |
| OneToOne, OneToMany/ManyToOne, ManyToMany | Implémenté au niveau JPA, testé |
| Association et dissociation graphiques 1-N et N-N | Implémenté et testé (tickets, technicien, catégorie, tags, depuis les deux côtés) |
| CRUD | Implémenté et testé pour les cinq entités (écrans) ; API REST à faire |
| Recherche | Implémenté et testé (écrans) |
| Logique métier | Implémenté et testé (statuts, affectations, délais de résolution) |
| API REST CRUD complète | À faire |
| Tests Bruno | À faire |
| Interface Bootstrap | Implémenté : design system propriétaire, thèmes sombre et clair, responsive, accessible |
| Commits réguliers de chaque membre | En cours |

## Progression

| Mission | Contenu | État |
|---|---|---|
| 01 | Audit technique initial | Validée avec réserves |
| 02 | Initialisation Spring Boot et modèle de données | Réalisée, en attente de validation |
| 02.1 | Correction de régression H2 (2.5.252, CHECK rétablies) | Réalisée, en attente de validation |
| 03 | Couche Service, DTO, règles métier, délais de résolution | Réalisée, en attente de validation |
| 04 | Interface web Spring MVC, Thymeleaf et Bootstrap | Réalisée, en attente de validation |
| 04.1 | Identité visuelle : design system, thèmes, Bento, Kanban, palette de commandes | Réalisée, en attente de validation |
| 06 | Base H2 de démonstration générée, versionnable et portable | Réalisée, en attente de validation |

## Décisions

| Sujet | Décision |
|---|---|
| Versions | Spring Boot 4.1.3, Java 21 (direction) |
| Console H2 | Écartée : `spring-boot-h2console`, ajoutée par Initializr, est hors liste autorisée |
| Base de démonstration | Copiée au démarrage si la base de travail est absente, sans écrasement ; produite par `DemoDataGenerator` (profil `demo-generator`, sans serveur web), contenu reproductible, dates relatives au jour de génération ; voir [data/README.md](../data/README.md) |
| Schéma | `ddl-auto=update` |
| Contraintes CHECK | Conservées, dialecte H2 standard ; H2 fixée à 2.5.252 (correctif de l'issue 4302) |
| Validation du modèle | Obligatoires : titre, description, demandeur et e-mail du ticket ; nom, prénom et e-mail du technicien ; nom de catégorie et de tag. Les champs du profil sont facultatifs |
| Valeurs par défaut | Ticket `OPEN` et `MEDIUM`, technicien actif |
| Couche Service | Les services renvoient des DTO (jamais d'entité) construits dans la transaction ; messages d'erreur en français ; règles détaillées dans [architecture.md](architecture.md) |
| Délais de résolution | LOW 72 h, MEDIUM 48 h, HIGH 24 h, CRITICAL 4 h, en heures calendaires ; horloge `Clock` injectable |
| Interprétations à valider | Réaffectation refusée dès que le ticket est `RESOLVED` ; catégorie et tags modifiables sur un ticket résolu, pas sur un ticket clôturé ; activation d'un technicien toujours permise |
| Interface web | Formulaires sans validation propre (le service valide) ; Post/Redirect/Get ; refus métier renvoyés à la page d'origine par l'en-tête `Referer` ; Bootstrap et Bootstrap Icons versionnés dans `static/vendor/` ; détails dans [architecture.md](architecture.md) |
| Intervention urgente (tableau de bord) | Ticket ouvert ou en cours, en retard ou de priorité critique |
| Identité visuelle | Palette Midnight, Slate, Electric Violet, Cyan, Cloud ; sombre par défaut, clair mémorisé dans `localStorage` ; JavaScript natif ; Bootstrap conservé comme fondation ; détails dans [architecture.md](architecture.md) |
| Kanban | Boutons d'étape suivante (pas de glisser-déposer) passant par `TicketService` ; la résolution renvoie à la fiche pour saisir la solution |
| Cache des ressources | URL versionnées par empreinte de contenu |

Les choix de mapping sont détaillés dans [architecture.md](architecture.md).

## Risques

| Risque | Parade |
|---|---|
| Défaut H2 sur les CHECK | Corrigé par H2 2.5.252 ; test de non-régression conservé |
| `ddl-auto=update` ne renomme ni ne supprime de colonne | Régénérer la base de démonstration si le modèle change |
| Unicité sensible à la casse dans la base (catégorie, tag) | Contrôlée sans casse par les services ; la base seule n'empêche pas deux créations simultanées. E-mails stockés en minuscules |
| Accès de l'évaluateur au dépôt GitHub non vérifié | À confirmer par la direction |
| Commits authentiques de chaque membre | Organisation à définir par l'équipe |
| Branches `feature/lina` et `Smart-Reporting` non fusionnées | Intégration à valider par la direction ; la base de démonstration devra être régénérée si elles changent le schéma |
| Tickets ouverts de la démonstration | Ils passent en retard avec le temps (dates relatives à la génération) : régénérer la base avant une soutenance |

## Tâches restantes

1. Intégrer les branches `feature/lina` (Smart Triage, API REST Tickets) et `Smart-Reporting` après validation, puis régénérer la base de démonstration si nécessaire.
2. Compléter l'API REST et la collection Bruno.
3. Documentation finale.
