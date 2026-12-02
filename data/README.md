# Bases de données H2

| Emplacement | Rôle | Git |
|---|---|---|
| `data/demo/helpdesk.mv.db` | Base de démonstration, données fictives uniquement | **Versionnée** |
| `data/runtime/helpdesk.mv.db` | Base de travail locale, propre à chaque poste | Ignorée |

Les fichiers `.trace.db` (journaux H2), `.lock.db` et toute autre base `*.mv.db` sont ignorés par Git.

## Premier démarrage

Au démarrage, `DemoDatabaseInstaller` copie la base de démonstration vers `data/runtime/` **seulement si** la base de travail n'existe pas encore. Une base de travail existante n'est jamais écrasée ; la base de démonstration n'est jamais modifiée par l'application (elle n'est ouverte qu'à travers sa copie).

Les chemins sont relatifs à la racine du projet : aucun chemin propre à un ordinateur n'est nécessaire.

## Contenu de la base de démonstration

Données entièrement fictives : techniciens en `@helpdesk-demo.example`, demandeurs en `@example.com` (domaines réservés à la documentation), numéros `+33 1 00 00 00 xx`.

| Entité | Nombre | Détail |
|---|---|---|
| Tickets | 80 | 22 ouverts (dont 10 non affectés), 16 en cours, 18 résolus, 24 clôturés ; quatre priorités ; créés sur environ six semaines |
| Techniciens | 10 | 8 actifs, 2 inactifs (ils ne gardent que des tickets terminés) |
| Profils | 10 | Un par technicien, spécialités variées |
| Catégories | 8 | Réseau, VPN et accès distant, Cybersécurité, Impression, Matériel, Logiciels, Messagerie, Comptes et accès |
| Tags | 15 | Utilisés par 141 associations ticket-tag |

Les incidents reviennent par familles (VPN, Wi-Fi, hameçonnage, imprimantes, comptes…) avec des solutions réelles : cet historique d'incidents similaires pourra servir au tri intelligent. Les tickets résolus ou clôturés respectent ou dépassent leur échéance (environ 6 sur 10 dans les délais). Les dates sont relatives au jour de la génération : avec le temps, les tickets encore ouverts passent en retard.

## Repartir de la base de démonstration

Arrêter l'application, renommer ou déplacer `data/runtime/helpdesk.mv.db` (gardez-le si vous tenez à vos données), puis redémarrer : la base de démonstration est recopiée.

## Régénérer la base de démonstration

La base est produite par `DemoDataGenerator`, actif uniquement avec le profil `demo-generator`, sans serveur web. Toutes les données passent par les services, donc par les règles métier ; seules les dates sont ajustées ensuite. Le contenu est reproductible (graine aléatoire fixe), seules les dates changent.

```powershell
.\mvnw.cmd clean spring-boot:run "-Dspring-boot.run.profiles=demo-generator" "-Dspring-boot.run.arguments=--helpdesk.demo-generator.replace=true"
```

- La génération a lieu dans `target/demo-generation/`, jamais dans `data/runtime/`. `clean` garantit une base de génération vide.
- Sans `--helpdesk.demo-generator.replace=true`, le générateur refuse d'écraser un fichier `data/demo/helpdesk.mv.db` existant.
- À la fin, la base est fermée et compactée (`SHUTDOWN COMPACT`), puis publiée par copie atomique.
- Lancer ensuite `.\mvnw.cmd clean verify` : `DemoDatabaseTests` contrôle le contenu et `DemoDataGeneratorTests` vérifie que la régénération reproduit le fichier versionné.

## Données personnelles

- Ne jamais copier `data/runtime/helpdesk.mv.db` vers `data/demo/` : la base de travail peut contenir des saisies réelles.
- Ne modifier les données fictives que dans `DemoDataGenerator`, puis régénérer.
- Vérifier `git status` avant un commit : seul `data/demo/helpdesk.mv.db` doit apparaître sous `data/`.
