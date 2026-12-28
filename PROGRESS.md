# RestoCampus progress

Repository inspection completed. The original archetype has no executable application.
JDK 21 and PostgreSQL 17 are installed. Maven is bundled with IntelliJ. The network rejected
a connection to Maven Central. Check locally available artifacts before falling back to static checks.

Pending phases follow IMPLEMENTATION_PLAN.md. The log below records phase boundaries and decisions.

## Phase 1

Maven reactor initialized. The bundled Maven ran test successfully with no sources yet. All offline checks use the cached Jupiter 6.0.3 override with JUnit 5 API-compatible tests. The committed POM defaults to Jupiter 5.12.2. Pin cached compatible Hibernate runtime dependencies.

## Phase 2

SINGLE_TABLE keeps login and role lookups polymorphic. Aggregate children have cascade and orphan removal. Product prices and names are copied onto orders. Diagram work is in progress. No test classes yet.

Maven test encountered a blocker. 

## Phase 3

Manual Hibernate bootstrap validates the schema on startup. One SessionFactory per process. Credentials come from environment variables. SQL validation runs separately against PostgreSQL 17.

Maven test encountered a blocker. 

## Phase 4

Session-scoped DAO implementations and explicit transaction rollback. Batch fetching for order pages, fetch joins for daily menus. JDBC reporting is being integrated. Rechecked phase 2 and 3 compilation after a Windows JDK zip close error.

Maven test succeeded. 

## Phase 5

Actor guards and service-level validation. Cancellations are limited to unpaid orders and restore ledger quantities, independent of later recipe edits. SQL seed was executed twice successfully in an isolated PostgreSQL transaction. JDBC code included.

Maven test succeeded. 

## Phase 6

Student 5 percent and CAMPUS10 10 percent discounts are mutually exclusive. Recent analytics use Java streams and full daily aggregations use SQL. Added functional and lifecycle tests.

Maven test encountered a blocker. 

## Phase 6b

Added persistence lifecycle, rollback and reporting checks against a fresh temporary schema inside the isolated database.

Maven test encountered a blocker. 

## Phase 8

Managed reporting and expiration tasks. Training kitchen uses a bounded shift and explicit interruption handling. Student simulation enters the transactional OrderService concurrently. Rerunning the file tests with javac diagnostics separated from exit codes.

Maven test encountered a blocker. 

## Phase 9

Three simulated channels have distinct limits. Order locks serialize payment and pickup. Single-use tickets encode a random 192-bit payload in a version 2-L QR image. Added real payment and pickup race tests and five-student stock test.

Maven test encountered a blocker. 

## Phase 11

Revocable opaque sessions, role and ownership checks, PBKDF2 and rate limits wired to the server. Previous tests confirmed the PostgreSQL races, Hibernate and authentication, but sandbox path canonicalization caused JUnit cleanup errors. Use explicit cleanup and no-follow file attributes.

Maven test succeeded. Tests run: 21, Failures: 0, Errors: 0, Skipped: 0

## Phase 12

Added an independent menu, supplier, recipe and stock maintenance test plus a value object for purchased product snapshots. Integrated suite includes live HttpServer requests, temporary PostgreSQL schemas and competing order/payment/pickup transactions.

Maven test succeeded. Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
