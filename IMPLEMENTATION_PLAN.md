# RestoCampus implementation plan

## Starting point

The workspace is an IntelliJ Maven archetype without a Git worktree. The root POM has no dependencies. Four resources under src/main/resources describe a generated project with unresolved dollar placeholders, Hello World and a JUnit 3 tautology. There are no compiled source roots, domain classes, configuration, API contracts, data, or working restaurant features to migrate. Preserve IDE metadata and replace only the template. Target installed JDK 21 despite the IDE's JDK 26 setting.

## Delivery and verification

Each phase builds on the last. Compile and run available tests at each boundary, record results or dependency blockers in PROGRESS.md, then revisit any blocked checks.

1. Set up the Maven reactor, backend and data layout. Check offline tooling.
2. Model actors, catalogue, recipes, stock and ordering aggregates. Draft editable UML.
3. Map the aggregates in Hibernate. Define PostgreSQL DDL, seed a small restaurant, isolate tests.
4. Scope DAOs to a transaction. Implement reporting with JDBC and typed projections.
5. Implement service rules for administration, student orders and reservation release.
6. Add discounts, kitchen sorting, analytics and DTO mapping with generics and functions.
7. Validate bounded UTF-8 imports. Export data and receipts. Isolate local serialization.
8. Exercise parallel kitchen work, expiry and reporting with managed executors.
9. Add simulated payment strategies, one-use pickup tickets and status notifications.
10. Wire a manual HTTP router, controllers, error boundary and graceful shutdown.
11. Add credential checks, revocable bearer sessions, ownership and role rules.
12. Exercise units and the real HTTP to PostgreSQL path including contention and rollback.
13. Implement role-aware Expo screens with the tested HTTP contract. Check TypeScript and bundling.
14. Reconcile diagrams, concept traceability, Postman, runbook and test results.

Use constructor injection. Keep database sessions inside operations and expose only DTOs.
Use a shared campus inventory and assign each menu and order to one restaurant. Reserve on
creation and retain a ledger for exact release even after recipe changes. Payment and pickup
must serialize on the order row. Client-generated totals, roles and status jumps are never trusted.
Use only isolated PostgreSQL for destructive tests. No real financial transactions.
