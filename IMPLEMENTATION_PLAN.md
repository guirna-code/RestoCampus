# Plan de migration de RestoCampus

Le projet Maven conserve le module backend et son point d’entrée Java 21. Les exercices et la logique métier existants servent de base à la migration.

| Étape | Travail | Vérification |
|---|---|---|
| Analyse | Identifier les dépendances manquantes, le contrat HTTP et le schéma PostgreSQL | Compilation initiale et inventaire des tests |
| Modèles | Retirer les annotations de persistance, garder les constructeurs et les règles d’état | Tests de cycle de vie et de calcul |
| JDBC | Utiliser une connexion par transaction et des repositories pour le SQL | CRUD, annulation, concurrence et statistiques sur PostgreSQL isolé |
| MVC | Partager les contrôleurs entre les menus et les routes HTTP | Parcours complet des quatre rôles et vérification des droits |
| Livraison | Vérifier les commandes de lancement et les diagrammes | [Bilan et inventaire](PROGRESS.md) |

Les [instructions de lancement](README.md) et le [guide de soutenance](JAVA_CONCEPTS.md) accompagnent la version actuelle. L’intégration mobile pourra s’appuyer sur le [contrat HTTP existant](docs/API.md).
