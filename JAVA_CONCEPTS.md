# Présenter RestoCampus en Java

## Suivre une commande

Les liens pointent vers le code qui s’exécute dans le module backend. Le [diagramme de séquence](docs/uml/svg/sequence-order.svg) montre les acteurs et la transaction.

1. [CommandeConsole.place](backend/src/main/java/com/restocampus/console/CommandeConsole.java) affiche les menus et construit une liste de lignes. Chaque ligne contient un identifiant et une quantité. Le client ne fournit aucun prix.
2. [OrderController.place](backend/src/main/java/com/restocampus/controllers/OrderController.java) reçoit l’utilisateur identifié et le panier. La route HTTP `POST /api/commandes` appelle la même méthode.
3. [OrderService.place](backend/src/main/java/com/restocampus/services/OrderService.java) vérifie le rôle, la date du menu, la disponibilité et les quantités. Une `HashMap<Long, Integer>` sert à détecter deux lignes du même produit et à retrouver la quantité demandée.
4. [Commande](backend/src/main/java/com/restocampus/models/Commande.java) calcule le montant. [LigneCommande](backend/src/main/java/com/restocampus/models/LigneCommande.java) garde le nom et le prix d’achat pour que le reçu reste fidèle à la vente.
5. [CommandeRepository](backend/src/main/java/com/restocampus/repositories/CommandeRepository.java) enregistre la commande et ses lignes. [InventoryService.reserve](backend/src/main/java/com/restocampus/services/InventoryService.java) additionne les besoins de toutes les recettes et réserve les stocks dans l’ordre des identifiants.
6. [Transactions.run](backend/src/main/java/com/restocampus/database/Transactions.java) valide l’ensemble avec `commit()`. Si le dernier ingrédient manque, `rollback()` annule aussi les prélèvements précédents et la commande.
7. [PaymentService](backend/src/main/java/com/restocampus/services/PaymentService.java) verrouille la commande avant de vérifier son état. Un paiement accepté enregistre le paiement, le ticket et le changement d’état dans la même transaction.

### Exemple à calculer au tableau

Deux plats à 18 MAD donnent 36 MAD avant remise. Avec `CAMPUS10`, la remise vaut 3,60 MAD et le total payé vaut **32,40 MAD**. Si chaque plat demande 125 g de semoule, la réservation enlève 250 g. Une annulation avant paiement restitue exactement ces 250 g grâce à l’historique des mouvements, même si la recette a changé entre-temps.

## Concepts à montrer dans le code

| Concept | Exemple et intérêt |
|---|---|
| Encapsulation | `Commande.commencer()` vérifie que le repas est payé et affecté. La classe contrôle le passage à l’état suivant. |
| Héritage et polymorphisme | `Client`, `Manager`, `Chef` et `Cuisinier` héritent de `Personne`. La méthode `getRole()` dépend de l’objet réel. |
| Énumérations | `StatutCommande`, `Role` et `ModePaiement` bornent les valeurs acceptées. |
| Généricité | `SqlWork<T>` et `Transactions.run` permettent de retourner une commande, un utilisateur ou une liste avec le type attendu par le compilateur. |
| Lambda | `Discounts.forCode` renvoie une règle de remise qui calcule un pourcentage du total. |
| Stream | `SearchService.products` enchaîne `filter`, `sorted` et `map` pour produire une liste de produits à afficher. |
| Collections | `ArrayList` garde les lignes dans l’ordre. `TreeMap` trie les ingrédients avant le verrouillage. `HashMap` indexe les quantités. |
| Décimaux | `BigDecimal` conserve les montants et permet d’arrondir explicitement au centime. |
| DTO | `Inputs` et `Views` définissent les champs autorisés. `Views.User` ne contient aucun hachage de mot de passe. |
| Exceptions | `StockInsuffisantException` entraîne une annulation de transaction. La console la présente en français et l’API répond avec le statut 409. |
| Ressources JDBC | Un `try` avec ressources ferme la connexion, les requêtes préparées et les résultats même si une exception survient. |

## Questions de soutenance

**Que se passe-t-il si deux cuisiniers scannent le même ticket ?**

Chaque validation verrouille la même commande avec `SELECT ... FOR UPDATE`, puis relit le ticket. La seconde voit le statut `UTILISE` après la validation de la première.

**Pourquoi vérifier les droits dans les services ?**

Une requête HTTP peut être envoyée directement. Les contrôles de rôle, de propriétaire et d’affectation s’appliquent aussi quand l’utilisateur ne passe pas par les menus. Le jeton représente un compte actif et la permission de distribution est relue à chaque demande.

**Comment démontrer le résultat ?**

- [MainConsoleTest](backend/src/test/java/com/restocampus/console/MainConsoleTest.java) parcourt les quatre rôles avec des saisies simulées.
- [WorkflowTest](backend/src/test/java/com/restocampus/services/WorkflowTest.java) lance des commandes concurrentes, teste les doubles opérations et vérifie la restitution des stocks.
- [HttpTest](backend/src/test/java/com/restocampus/controllers/HttpTest.java) démarre un vrai serveur local et envoie des requêtes HTTP.
- [PersistenceTest](backend/src/test/java/com/restocampus/repositories/PersistenceTest.java) vérifie la suppression annulée et l’archivage répété d’un rapport.
