# RestoCampus — bilan de la refactorisation

[Compilation et tests](#verification) · [Arborescence complète](#arborescence) · [Fichiers modifiés](#changements)

## Verification

La compilation initiale échouait avant JUnit. Plusieurs classes encore importées étaient déjà supprimées dans l’index Git. La migration a réutilisé leurs implémentations utiles dans les nouveaux packages.

Le contrôle final utilise Java 21, Maven, PostgreSQL 17 en local et des schémas de test isolés. Aucune connexion à Supabase n’a été effectuée. Les instructions SQL du schéma de référence sont inchangées. Seuls deux commentaires de ce fichier ont été actualisés.

- Compilation et packaging réussis avec `mvn -f backend/pom.xml clean verify` après initialisation des variables de test.
- 103 fichiers Java de production, 13 fichiers Java côté tests dont deux classes de support.
- Archive `backend/target/backend-1.0.0.jar` créée. Le lancement par Maven fournit le pilote PostgreSQL et Gson.
- Connexion, déconnexion et sortie de la console vérifiées avec un compte temporaire.
- Démarrage de `Main --api` vérifié sur un port local avec `GET /api/health` et la réponse `UP`.
- Les 11 diagrammes PlantUML ont été vérifiés et rendus en SVG.

| Suite JUnit | Tests | Échecs | Erreurs | Ignorés |
|---|---:|---:|---:|---:|
| AnalyticsTest | 3 | 0 | 0 | 0 |
| AuthServiceTest | 1 | 0 | 0 | 0 |
| CatalogTest | 2 | 0 | 0 | 0 |
| ConsoleUtilsTest | 2 | 0 | 0 | 0 |
| FileServiceTest | 6 | 0 | 0 | 0 |
| HttpTest | 2 | 0 | 0 | 0 |
| KitchenSimulationTest | 4 | 0 | 0 | 0 |
| MainConsoleTest | 2 | 0 | 0 | 0 |
| PersistenceTest | 1 | 0 | 0 | 0 |
| SecurityTest | 3 | 0 | 0 | 0 |
| WorkflowTest | 3 | 0 | 0 | 0 |
| **Total** | **29** | **0** | **0** | **0** |

## Lancement

Les [paramètres de connexion et les scripts de test](README.md) sont documentés dans le guide principal.

```powershell
mvn -f backend/pom.xml -q compile exec:java
mvn -f backend/pom.xml -q compile exec:java "-Dexec.args=--api"
```

La première commande ouvre la console. La seconde lance le serveur HTTP.

## Arborescence

Arborescence des 163 fichiers du projet, y compris les nouveaux fichiers non ignorés. Les répertoires techniques Git, les fichiers locaux ignorés, les journaux, les résultats de compilation et la base de test temporaire sont exclus.

```text
GestionRestauration/
├── .idea/
│   ├── .gitignore
│   ├── dataSources.xml
│   ├── encodings.xml
│   ├── misc.xml
│   ├── sqldialects.xml
│   └── vcs.xml
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   │   └── com/
│   │   │   │       └── restocampus/
│   │   │   │           ├── config/
│   │   │   │           │   ├── Application.java
│   │   │   │           │   └── Settings.java
│   │   │   │           ├── console/
│   │   │   │           │   ├── AuthConsole.java
│   │   │   │           │   ├── ChefConsole.java
│   │   │   │           │   ├── ClientConsole.java
│   │   │   │           │   ├── CommandeConsole.java
│   │   │   │           │   ├── ConsoleUtils.java
│   │   │   │           │   ├── CuisinierConsole.java
│   │   │   │           │   ├── MainConsole.java
│   │   │   │           │   ├── ManagerConsole.java
│   │   │   │           │   ├── MenuConsole.java
│   │   │   │           │   ├── PaiementConsole.java
│   │   │   │           │   ├── ProduitConsole.java
│   │   │   │           │   ├── RapportConsole.java
│   │   │   │           │   ├── StockConsole.java
│   │   │   │           │   └── TicketConsole.java
│   │   │   │           ├── controllers/
│   │   │   │           │   ├── AuthController.java
│   │   │   │           │   ├── CampusServer.java
│   │   │   │           │   ├── CatalogController.java
│   │   │   │           │   ├── HttpProblem.java
│   │   │   │           │   ├── OrderController.java
│   │   │   │           │   ├── ReportController.java
│   │   │   │           │   ├── Request.java
│   │   │   │           │   └── Router.java
│   │   │   │           ├── database/
│   │   │   │           │   └── Transactions.java
│   │   │   │           ├── dto/
│   │   │   │           │   ├── Actor.java
│   │   │   │           │   ├── ApiResponse.java
│   │   │   │           │   ├── Inputs.java
│   │   │   │           │   ├── PageResponse.java
│   │   │   │           │   └── Views.java
│   │   │   │           ├── enums/
│   │   │   │           │   ├── ModePaiement.java
│   │   │   │           │   ├── Role.java
│   │   │   │           │   ├── StatutCommande.java
│   │   │   │           │   ├── StatutPaiement.java
│   │   │   │           │   ├── StatutTicket.java
│   │   │   │           │   └── TypeMouvementStock.java
│   │   │   │           ├── exceptions/
│   │   │   │           │   ├── AccesRefuseException.java
│   │   │   │           │   ├── AuthentificationException.java
│   │   │   │           │   ├── CommandeIntrouvableException.java
│   │   │   │           │   ├── DatabaseException.java
│   │   │   │           │   ├── FileImportException.java
│   │   │   │           │   ├── PaiementException.java
│   │   │   │           │   ├── ProduitIntrouvableException.java
│   │   │   │           │   ├── RateLimitException.java
│   │   │   │           │   ├── StockInsuffisantException.java
│   │   │   │           │   ├── TicketInvalideException.java
│   │   │   │           │   └── ValidationException.java
│   │   │   │           ├── interfaces/
│   │   │   │           │   ├── FileExporter.java
│   │   │   │           │   ├── FileImporter.java
│   │   │   │           │   ├── RegleRemise.java
│   │   │   │           │   └── SqlWork.java
│   │   │   │           ├── models/
│   │   │   │           │   ├── Categorie.java
│   │   │   │           │   ├── Chef.java
│   │   │   │           │   ├── Client.java
│   │   │   │           │   ├── Commande.java
│   │   │   │           │   ├── Cuisinier.java
│   │   │   │           │   ├── Entite.java
│   │   │   │           │   ├── Fournisseur.java
│   │   │   │           │   ├── Ingredient.java
│   │   │   │           │   ├── LigneCommande.java
│   │   │   │           │   ├── LigneRecette.java
│   │   │   │           │   ├── Manager.java
│   │   │   │           │   ├── Menu.java
│   │   │   │           │   ├── MouvementStock.java
│   │   │   │           │   ├── Notification.java
│   │   │   │           │   ├── Paiement.java
│   │   │   │           │   ├── Personne.java
│   │   │   │           │   ├── Produit.java
│   │   │   │           │   ├── Recette.java
│   │   │   │           │   ├── Reference.java
│   │   │   │           │   ├── Restaurant.java
│   │   │   │           │   ├── Stock.java
│   │   │   │           │   └── Ticket.java
│   │   │   │           ├── repositories/
│   │   │   │           │   ├── CommandeRepository.java
│   │   │   │           │   ├── PaiementRepository.java
│   │   │   │           │   ├── PersonneRepository.java
│   │   │   │           │   ├── ProduitRepository.java
│   │   │   │           │   ├── ReferenceRepository.java
│   │   │   │           │   ├── ReportingRepository.java
│   │   │   │           │   └── StockRepository.java
│   │   │   │           ├── services/
│   │   │   │           │   ├── Analytics.java
│   │   │   │           │   ├── AuthService.java
│   │   │   │           │   ├── BackgroundTasks.java
│   │   │   │           │   ├── CatalogService.java
│   │   │   │           │   ├── Discounts.java
│   │   │   │           │   ├── FileService.java
│   │   │   │           │   ├── InventoryService.java
│   │   │   │           │   ├── KitchenSimulation.java
│   │   │   │           │   ├── LocalSummary.java
│   │   │   │           │   ├── OrderService.java
│   │   │   │           │   ├── PaymentService.java
│   │   │   │           │   ├── People.java
│   │   │   │           │   ├── SearchService.java
│   │   │   │           │   └── StudentSimulation.java
│   │   │   │           ├── utils/
│   │   │   │           │   ├── Check.java
│   │   │   │           │   ├── Csv.java
│   │   │   │           │   ├── DataFiles.java
│   │   │   │           │   ├── LoginLimits.java
│   │   │   │           │   ├── Passwords.java
│   │   │   │           │   ├── TicketQr.java
│   │   │   │           │   ├── TokenStore.java
│   │   │   │           │   └── ViewsMapper.java
│   │   │   │           └── Main.java
│   │   │   └── resources/
│   │   │       └── application.properties
│   │   └── test/
│   │       └── java/
│   │           └── com/
│   │               └── restocampus/
│   │                   ├── console/
│   │                   │   ├── ConsoleUtilsTest.java
│   │                   │   └── MainConsoleTest.java
│   │                   ├── controllers/
│   │                   │   └── HttpTest.java
│   │                   ├── repositories/
│   │                   │   └── PersistenceTest.java
│   │                   ├── services/
│   │                   │   ├── AnalyticsTest.java
│   │                   │   ├── AuthServiceTest.java
│   │                   │   ├── CatalogTest.java
│   │                   │   ├── FileServiceTest.java
│   │                   │   ├── KitchenSimulationTest.java
│   │                   │   └── WorkflowTest.java
│   │                   ├── support/
│   │                   │   ├── TestDatabase.java
│   │                   │   └── TestFiles.java
│   │                   └── utils/
│   │                       └── SecurityTest.java
│   └── pom.xml
├── data/
│   ├── exports/
│   │   └── .gitkeep
│   ├── imports/
│   │   ├── ingredients.csv
│   │   └── produits.csv
│   └── reports/
│       └── .gitkeep
├── database/
│   ├── schema.sql
│   └── seed.sql
├── docs/
│   ├── uml/
│   │   ├── svg/
│   │   │   ├── architecture.svg
│   │   │   ├── classes.svg
│   │   │   ├── components.svg
│   │   │   ├── database-er.svg
│   │   │   ├── order-activity.svg
│   │   │   ├── order-state.svg
│   │   │   ├── sequence-authentication.svg
│   │   │   ├── sequence-order.svg
│   │   │   ├── sequence-payment.svg
│   │   │   ├── sequence-stock.svg
│   │   │   └── use-cases.svg
│   │   ├── architecture.puml
│   │   ├── classes.puml
│   │   ├── components.puml
│   │   ├── database-er.puml
│   │   ├── order-activity.puml
│   │   ├── order-state.puml
│   │   ├── sequence-authentication.puml
│   │   ├── sequence-order.puml
│   │   ├── sequence-payment.puml
│   │   ├── sequence-stock.puml
│   │   └── use-cases.puml
│   ├── API.md
│   └── RestoCampus.postman_collection.json
├── scripts/
│   ├── Start-TestDatabase.ps1
│   ├── Stop-TestDatabase.ps1
│   └── TestDatabaseEnv.ps1
├── .gitignore
├── IMPLEMENTATION_PLAN.md
├── JAVA_CONCEPTS.md
├── pom.xml
├── PROGRESS.md
└── README.md
```

## Changements

### Fichiers modifiés sur place

Le fichier de propriétés ne contient plus de coordonnées de connexion locales. Son contenu final correspond à la version du dépôt.

- `IMPLEMENTATION_PLAN.md`
- `JAVA_CONCEPTS.md`
- `PROGRESS.md`
- `README.md`
- `backend/pom.xml`
- `backend/src/main/java/com/restocampus/Main.java`
- `backend/src/main/java/com/restocampus/config/Settings.java`
- `backend/src/main/java/com/restocampus/dto/Inputs.java`
- `backend/src/main/java/com/restocampus/dto/Views.java`
- `backend/src/main/resources/application.properties`
- `backend/src/test/java/com/restocampus/support/TestDatabase.java`
- `database/schema.sql`
- `docs/API.md`
- `docs/uml/architecture.puml`
- `docs/uml/classes.puml`
- `docs/uml/components.puml`
- `docs/uml/database-er.puml`
- `docs/uml/order-activity.puml`
- `docs/uml/order-state.puml`
- `docs/uml/sequence-authentication.puml`
- `docs/uml/sequence-order.puml`
- `docs/uml/sequence-payment.puml`
- `docs/uml/sequence-stock.puml`
- `docs/uml/use-cases.puml`

### Déplacements et adaptations

Les chemins complets distinguent les sources et les tests. Les anciens DAO ont été adaptés en repositories JDBC.

| Ancien chemin | Nouveau chemin |
|---|---|
| `backend/src/main/java/com/restocampus/controller/AuthController.java` | `backend/src/main/java/com/restocampus/controllers/AuthController.java` |
| `backend/src/main/java/com/restocampus/controller/CatalogController.java` | `backend/src/main/java/com/restocampus/controllers/CatalogController.java` |
| `backend/src/main/java/com/restocampus/controller/OrderController.java` | `backend/src/main/java/com/restocampus/controllers/OrderController.java` |
| `backend/src/main/java/com/restocampus/controller/ReportController.java` | `backend/src/main/java/com/restocampus/controllers/ReportController.java` |
| `backend/src/main/java/com/restocampus/dao/ClientDAO.java` | `backend/src/main/java/com/restocampus/repositories/PersonneRepository.java` |
| `backend/src/main/java/com/restocampus/dao/CommandeDAO.java` | `backend/src/main/java/com/restocampus/repositories/CommandeRepository.java` |
| `backend/src/main/java/com/restocampus/dao/PaiementDAO.java` | `backend/src/main/java/com/restocampus/repositories/PaiementRepository.java` |
| `backend/src/main/java/com/restocampus/dao/ProduitDAO.java` | `backend/src/main/java/com/restocampus/repositories/ProduitRepository.java` |
| `backend/src/main/java/com/restocampus/dao/ReferenceDAO.java` | `backend/src/main/java/com/restocampus/repositories/ReferenceRepository.java` |
| `backend/src/main/java/com/restocampus/dao/ReportingDAO.java` | `backend/src/main/java/com/restocampus/repositories/ReportingRepository.java` |
| `backend/src/main/java/com/restocampus/dao/StockDAO.java` | `backend/src/main/java/com/restocampus/repositories/StockRepository.java` |
| `backend/src/main/java/com/restocampus/dao/Transactions.java` | `backend/src/main/java/com/restocampus/database/Transactions.java` |
| `backend/src/main/java/com/restocampus/exception/AccesRefuseException.java` | `backend/src/main/java/com/restocampus/exceptions/AccesRefuseException.java` |
| `backend/src/main/java/com/restocampus/exception/AuthentificationException.java` | `backend/src/main/java/com/restocampus/exceptions/AuthentificationException.java` |
| `backend/src/main/java/com/restocampus/exception/CommandeIntrouvableException.java` | `backend/src/main/java/com/restocampus/exceptions/CommandeIntrouvableException.java` |
| `backend/src/main/java/com/restocampus/exception/DatabaseException.java` | `backend/src/main/java/com/restocampus/exceptions/DatabaseException.java` |
| `backend/src/main/java/com/restocampus/exception/FileImportException.java` | `backend/src/main/java/com/restocampus/exceptions/FileImportException.java` |
| `backend/src/main/java/com/restocampus/exception/PaiementException.java` | `backend/src/main/java/com/restocampus/exceptions/PaiementException.java` |
| `backend/src/main/java/com/restocampus/exception/ProduitIntrouvableException.java` | `backend/src/main/java/com/restocampus/exceptions/ProduitIntrouvableException.java` |
| `backend/src/main/java/com/restocampus/exception/RateLimitException.java` | `backend/src/main/java/com/restocampus/exceptions/RateLimitException.java` |
| `backend/src/main/java/com/restocampus/exception/StockInsuffisantException.java` | `backend/src/main/java/com/restocampus/exceptions/StockInsuffisantException.java` |
| `backend/src/main/java/com/restocampus/exception/TicketInvalideException.java` | `backend/src/main/java/com/restocampus/exceptions/TicketInvalideException.java` |
| `backend/src/main/java/com/restocampus/exception/ValidationException.java` | `backend/src/main/java/com/restocampus/exceptions/ValidationException.java` |
| `backend/src/main/java/com/restocampus/model/Categorie.java` | `backend/src/main/java/com/restocampus/models/Categorie.java` |
| `backend/src/main/java/com/restocampus/model/Chef.java` | `backend/src/main/java/com/restocampus/models/Chef.java` |
| `backend/src/main/java/com/restocampus/model/Client.java` | `backend/src/main/java/com/restocampus/models/Client.java` |
| `backend/src/main/java/com/restocampus/model/Commande.java` | `backend/src/main/java/com/restocampus/models/Commande.java` |
| `backend/src/main/java/com/restocampus/model/Cuisinier.java` | `backend/src/main/java/com/restocampus/models/Cuisinier.java` |
| `backend/src/main/java/com/restocampus/model/Entite.java` | `backend/src/main/java/com/restocampus/models/Entite.java` |
| `backend/src/main/java/com/restocampus/model/Fournisseur.java` | `backend/src/main/java/com/restocampus/models/Fournisseur.java` |
| `backend/src/main/java/com/restocampus/model/Ingredient.java` | `backend/src/main/java/com/restocampus/models/Ingredient.java` |
| `backend/src/main/java/com/restocampus/model/LigneCommande.java` | `backend/src/main/java/com/restocampus/models/LigneCommande.java` |
| `backend/src/main/java/com/restocampus/model/LigneRecette.java` | `backend/src/main/java/com/restocampus/models/LigneRecette.java` |
| `backend/src/main/java/com/restocampus/model/Manager.java` | `backend/src/main/java/com/restocampus/models/Manager.java` |
| `backend/src/main/java/com/restocampus/model/Menu.java` | `backend/src/main/java/com/restocampus/models/Menu.java` |
| `backend/src/main/java/com/restocampus/model/MouvementStock.java` | `backend/src/main/java/com/restocampus/models/MouvementStock.java` |
| `backend/src/main/java/com/restocampus/model/Notification.java` | `backend/src/main/java/com/restocampus/models/Notification.java` |
| `backend/src/main/java/com/restocampus/model/Paiement.java` | `backend/src/main/java/com/restocampus/models/Paiement.java` |
| `backend/src/main/java/com/restocampus/model/Personne.java` | `backend/src/main/java/com/restocampus/models/Personne.java` |
| `backend/src/main/java/com/restocampus/model/Produit.java` | `backend/src/main/java/com/restocampus/models/Produit.java` |
| `backend/src/main/java/com/restocampus/model/Recette.java` | `backend/src/main/java/com/restocampus/models/Recette.java` |
| `backend/src/main/java/com/restocampus/model/Reference.java` | `backend/src/main/java/com/restocampus/models/Reference.java` |
| `backend/src/main/java/com/restocampus/model/Restaurant.java` | `backend/src/main/java/com/restocampus/models/Restaurant.java` |
| `backend/src/main/java/com/restocampus/model/Stock.java` | `backend/src/main/java/com/restocampus/models/Stock.java` |
| `backend/src/main/java/com/restocampus/model/Ticket.java` | `backend/src/main/java/com/restocampus/models/Ticket.java` |
| `backend/src/main/java/com/restocampus/server/CampusServer.java` | `backend/src/main/java/com/restocampus/controllers/CampusServer.java` |
| `backend/src/main/java/com/restocampus/server/HttpProblem.java` | `backend/src/main/java/com/restocampus/controllers/HttpProblem.java` |
| `backend/src/main/java/com/restocampus/server/Request.java` | `backend/src/main/java/com/restocampus/controllers/Request.java` |
| `backend/src/main/java/com/restocampus/server/Router.java` | `backend/src/main/java/com/restocampus/controllers/Router.java` |
| `backend/src/main/java/com/restocampus/service/AuthService.java` | `backend/src/main/java/com/restocampus/services/AuthService.java` |
| `backend/src/main/java/com/restocampus/service/CatalogService.java` | `backend/src/main/java/com/restocampus/services/CatalogService.java` |
| `backend/src/main/java/com/restocampus/service/InventoryService.java` | `backend/src/main/java/com/restocampus/services/InventoryService.java` |
| `backend/src/main/java/com/restocampus/service/OrderService.java` | `backend/src/main/java/com/restocampus/services/OrderService.java` |
| `backend/src/main/java/com/restocampus/service/PaymentService.java` | `backend/src/main/java/com/restocampus/services/PaymentService.java` |
| `backend/src/main/java/com/restocampus/service/SearchService.java` | `backend/src/main/java/com/restocampus/services/SearchService.java` |
| `backend/src/main/java/com/restocampus/util/Check.java` | `backend/src/main/java/com/restocampus/utils/Check.java` |
| `backend/src/main/java/com/restocampus/util/TicketQr.java` | `backend/src/main/java/com/restocampus/utils/TicketQr.java` |
| `backend/src/test/java/com/restocampus/concurrency/KitchenSimulationTest.java` | `backend/src/test/java/com/restocampus/services/KitchenSimulationTest.java` |
| `backend/src/test/java/com/restocampus/dao/PersistenceTest.java` | `backend/src/test/java/com/restocampus/repositories/PersistenceTest.java` |
| `backend/src/test/java/com/restocampus/file/FileServiceTest.java` | `backend/src/test/java/com/restocampus/services/FileServiceTest.java` |
| `backend/src/test/java/com/restocampus/functional/AnalyticsTest.java` | `backend/src/test/java/com/restocampus/services/AnalyticsTest.java` |
| `backend/src/test/java/com/restocampus/security/AuthServiceTest.java` | `backend/src/test/java/com/restocampus/services/AuthServiceTest.java` |
| `backend/src/test/java/com/restocampus/security/SecurityTest.java` | `backend/src/test/java/com/restocampus/utils/SecurityTest.java` |
| `backend/src/test/java/com/restocampus/server/HttpTest.java` | `backend/src/test/java/com/restocampus/controllers/HttpTest.java` |
| `backend/src/test/java/com/restocampus/service/CatalogTest.java` | `backend/src/test/java/com/restocampus/services/CatalogTest.java` |
| `backend/src/test/java/com/restocampus/service/WorkflowTest.java` | `backend/src/test/java/com/restocampus/services/WorkflowTest.java` |

### Fonctionnalités réintégrées depuis la révision Git

Les anciens chemins de ce tableau avaient déjà été supprimés dans l’index au début du travail. Le code réutilisé se trouve aux nouveaux chemins.

| Ancien chemin | Nouveau chemin |
|---|---|
| `backend/src/main/java/com/restocampus/concurrency/BackgroundTasks.java` | `backend/src/main/java/com/restocampus/services/BackgroundTasks.java` |
| `backend/src/main/java/com/restocampus/concurrency/KitchenSimulation.java` | `backend/src/main/java/com/restocampus/services/KitchenSimulation.java` |
| `backend/src/main/java/com/restocampus/concurrency/StudentSimulation.java` | `backend/src/main/java/com/restocampus/services/StudentSimulation.java` |
| `backend/src/main/java/com/restocampus/file/Csv.java` | `backend/src/main/java/com/restocampus/utils/Csv.java` |
| `backend/src/main/java/com/restocampus/file/DataFiles.java` | `backend/src/main/java/com/restocampus/utils/DataFiles.java` |
| `backend/src/main/java/com/restocampus/file/FileExporter.java` | `backend/src/main/java/com/restocampus/interfaces/FileExporter.java` |
| `backend/src/main/java/com/restocampus/file/FileImporter.java` | `backend/src/main/java/com/restocampus/interfaces/FileImporter.java` |
| `backend/src/main/java/com/restocampus/file/FileService.java` | `backend/src/main/java/com/restocampus/services/FileService.java` |
| `backend/src/main/java/com/restocampus/file/LocalSummary.java` | `backend/src/main/java/com/restocampus/services/LocalSummary.java` |
| `backend/src/main/java/com/restocampus/functional/Analytics.java` | `backend/src/main/java/com/restocampus/services/Analytics.java` |
| `backend/src/main/java/com/restocampus/functional/Discounts.java` | `backend/src/main/java/com/restocampus/services/Discounts.java` |
| `backend/src/main/java/com/restocampus/functional/People.java` | `backend/src/main/java/com/restocampus/services/People.java` |
| `backend/src/main/java/com/restocampus/functional/RegleRemise.java` | `backend/src/main/java/com/restocampus/interfaces/RegleRemise.java` |
| `backend/src/main/java/com/restocampus/mapper/ViewsMapper.java` | `backend/src/main/java/com/restocampus/utils/ViewsMapper.java` |
| `backend/src/main/java/com/restocampus/security/Actor.java` | `backend/src/main/java/com/restocampus/dto/Actor.java` |
| `backend/src/main/java/com/restocampus/security/LoginLimits.java` | `backend/src/main/java/com/restocampus/utils/LoginLimits.java` |
| `backend/src/main/java/com/restocampus/security/Passwords.java` | `backend/src/main/java/com/restocampus/utils/Passwords.java` |
| `backend/src/main/java/com/restocampus/security/TokenStore.java` | `backend/src/main/java/com/restocampus/utils/TokenStore.java` |

### Nouveaux fichiers et fichiers de console complétés

Les 14 fichiers de console existaient localement sous forme de squelettes non suivis.

- `backend/src/main/java/com/restocampus/config/Application.java`
- `backend/src/main/java/com/restocampus/console/AuthConsole.java`
- `backend/src/main/java/com/restocampus/console/ChefConsole.java`
- `backend/src/main/java/com/restocampus/console/ClientConsole.java`
- `backend/src/main/java/com/restocampus/console/CommandeConsole.java`
- `backend/src/main/java/com/restocampus/console/ConsoleUtils.java`
- `backend/src/main/java/com/restocampus/console/CuisinierConsole.java`
- `backend/src/main/java/com/restocampus/console/MainConsole.java`
- `backend/src/main/java/com/restocampus/console/ManagerConsole.java`
- `backend/src/main/java/com/restocampus/console/MenuConsole.java`
- `backend/src/main/java/com/restocampus/console/PaiementConsole.java`
- `backend/src/main/java/com/restocampus/console/ProduitConsole.java`
- `backend/src/main/java/com/restocampus/console/RapportConsole.java`
- `backend/src/main/java/com/restocampus/console/StockConsole.java`
- `backend/src/main/java/com/restocampus/console/TicketConsole.java`
- `backend/src/main/java/com/restocampus/interfaces/SqlWork.java`
- `backend/src/test/java/com/restocampus/console/ConsoleUtilsTest.java`
- `backend/src/test/java/com/restocampus/console/MainConsoleTest.java`
- `docs/uml/svg/architecture.svg`
- `docs/uml/svg/classes.svg`
- `docs/uml/svg/components.svg`
- `docs/uml/svg/database-er.svg`
- `docs/uml/svg/order-activity.svg`
- `docs/uml/svg/order-state.svg`
- `docs/uml/svg/sequence-authentication.svg`
- `docs/uml/svg/sequence-order.svg`
- `docs/uml/svg/sequence-payment.svg`
- `docs/uml/svg/sequence-stock.svg`
- `docs/uml/svg/use-cases.svg`

### Fichiers retirés lors de la migration

Les appels aux anciennes stratégies et à la fabrique de paiement sont remplacés par les règles de `PaymentService`. Le prix et le nom achetés restent dans `LigneCommande`.

- `backend/src/main/java/com/restocampus/config/HibernateUtil.java`
- `backend/src/main/java/com/restocampus/dao/GenericDAO.java`
- `backend/src/main/java/com/restocampus/dao/GenericDAOImpl.java`
- `backend/src/main/java/com/restocampus/model/PurchasedProduct.java`
- `backend/src/main/java/com/restocampus/strategy/PaiementApplication.java`
- `backend/src/main/java/com/restocampus/strategy/PaiementCash.java`
- `backend/src/main/java/com/restocampus/strategy/PaiementTPE.java`
- `backend/src/main/java/com/restocampus/strategy/PaymentResult.java`
- `backend/src/main/java/com/restocampus/strategy/PaymentStrategy.java`
- `backend/src/main/resources/hibernate.cfg.xml`

### Suppressions antérieures conservées

Ces fichiers étaient déjà absents au début de la migration. Les remises, le filtrage, les notifications et les plafonds de paiement sont traités directement dans les services.

- `backend/src/main/java/com/restocampus/factory/PaymentFactory.java`
- `backend/src/main/java/com/restocampus/functional/GenericFilter.java`
- `backend/src/main/java/com/restocampus/functional/Validator.java`
- `backend/src/main/java/com/restocampus/observer/OrderEvents.java`
- `backend/src/main/java/com/restocampus/observer/OrderListener.java`

### Modifications locales laissées intactes

- `.idea/sqldialects.xml`
- `database/seed.sql`
