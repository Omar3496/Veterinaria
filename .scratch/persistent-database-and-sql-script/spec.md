# Persistent File-Backed Database, Portable Datasource Config & Deliverable SQL Script

**Status:** ready-for-agent

## Problem Statement

The Sirbull Pet Clinic Spring Boot backend currently runs exclusively against an in-memory H2 database with a hardcoded H2 JDBC driver and Hibernate dialect. Every time the application stops or restarts, all operational data — including newly registered `Cliente` and `Mascota` records, scheduled `Cita` entries, `Consulta` records, `Vacuna` histories, `Ingreso` receipts, `StockAlmacen` levels, `MovimientoStock` entries, `Venta` transactions, `Pago` receipts, `Devolucion` and `NotaCredito` records, and `Auditoria` logs — is permanently lost.

In addition, three practical problems block reliable local operation, academic evaluation, and production readiness:
1. Switching the backend to another JPA-compatible relational engine (such as PostgreSQL or MySQL) currently requires editing hardcoded driver and dialect properties rather than simply supplying datasource environment variables and a JDBC driver dependency.
2. `DataSeeder` runs unconditionally on every startup whenever `Usuario` is empty, which would silently seed demo `Usuario` credentials with weak passwords into an empty production database.
3. The automated test suite shares the main application's datasource configuration, so switching the default datasource to a persistent file would cause tests to lock, mutate, or wipe persistent local data — and the repository currently lacks a standalone, executable SQL script representing the 28-entity schema and initial demo dataset for delivery or manual import.

## Solution

Transition the backend from an ephemeral in-memory database to a persistent, file-backed H2 database by default while making datasource switching effortless, isolating automated tests, gating demo data seeding by environment, and delivering a verified standalone SQL script:

1. **Persistent File-Backed Local Storage**: Configure the default runtime datasource to store H2 data on disk with automatic server mode enabled (`AUTO_SERVER=TRUE`), preserving all domain records across full application restarts while allowing external SQL clients to inspect the live database without file-lock conflicts.
2. **Environment-Driven Engine Portability**: Parameterize datasource URL, username, and password with environment/dot-env fallbacks and remove hardcoded JDBC driver and Hibernate dialect overrides so Spring Boot and Hibernate auto-detect the target database engine from the connection URL.
3. **Profile-Gated Idempotent Seeding**: Guard automatic startup seeding in `DataSeeder` behind a boolean configuration flag enabled by default for local development and disabled in the production profile, while preserving idempotence and manual invocation in tests.
4. **Isolated In-Memory Test Execution**: Explicitly configure the test suite to run against an isolated in-memory H2 instance so local and CI test runs never touch, lock, or pollute persistent local database files.
5. **Verified Standalone SQL Deliverable**: Provide a standalone, executable H2 / standard ANSI SQL script containing the full 28-table DDL (primary keys, foreign keys, unique constraints, and indexes) plus demo seed inserts with valid BCrypt password hashes, verified end-to-end against Hibernate schema validation and authentication.

## User Stories

1. As an `Administrador`, I want `Usuario` accounts and `Configuracion` settings I create or edit to survive backend restarts, so that clinic administration changes are never lost when the server reboots.
2. As a `Recepcionista`, I want newly registered `Cliente` profiles and `Mascota` records to persist across server restarts, so that walk-in registrations do not have to be re-entered every day.
3. As a `Recepcionista`, I want scheduled `Cita` bookings and `Pago` receipts (`Boleta` `BA64` and `Factura` `FA64`) to remain persisted after restarts, so that daily schedules and fiscal correlative numbering (`ComprobanteSeq`) stay continuous and accurate.
4. As a `Veterinario`, I want `Consulta` notes, `RecetaMedica` items, `OrdenExamen` requests, `ReferenciaMedica` referrals, and `Vacuna` records to persist across restarts, so that every `Mascota` maintains a reliable longitudinal clinical history.
5. As a `Recepcionista`, I want `Ingreso` purchase receipts from a `Proveedor` and resulting `StockAlmacen` and `MovimientoStock` updates to survive restarts, so that multi-warehouse inventory counts remain accurate.
6. As a `Recepcionista`, I want POS `Venta` transactions, `DetalleVenta` lines, `Devolucion` records, and `NotaCredito` balances to remain persisted after restarts, so that store credit redemption and financial reporting stay consistent.
7. As a `Cliente`, I want my portal `Usuario`, linked `Cliente` profile, `Mascota` records, booked `Cita` slots, and online `Venta` pickup codes to survive server restarts, so that my self-service history is always available.
8. As an `Administrador`, I want `Auditoria` entries recorded for `LOGIN` and mutating API requests to persist across restarts, so that security traceability is preserved across server lifecycles.
9. As an `Administrador`, I want `DataSeeder` to populate initial demo `Usuario`, `Cliente`, `Mascota`, `Cita`, `Proveedor`, `Categoria`, `Familia`, `Marca`, `ExamenAuxiliar`, `Producto`, and `StockAlmacen` records on the very first startup against an empty local database, so that the clinic app is immediately usable out of the box.
10. As an `Administrador`, I want subsequent restarts against an already-populated persistent database to skip re-seeding without duplicating records or overwriting changes, so that my persisted data remains untouched.
11. As an operator deploying to production, I want `DataSeeder` to be disabled automatically under the `prod` profile via a configuration property, so that weak demo `Usuario` credentials are never created in a production database.
12. As a developer or operator, I want to toggle automatic startup seeding explicitly through an environment variable (`APP_SEED_ENABLED`), so that I can control seeding behavior per environment without rebuilding the application.
13. As a developer running the backend locally, I want the application to start with zero external database containers or installations required, so that anyone cloning the repository can verify persistence with a single run command.
14. As a developer inspecting the live database, I want file-backed H2 to run with automatic server mode enabled (`AUTO_SERVER=TRUE`), so that external SQL tools can connect while the backend is running without triggering file-lock errors.
15. As a developer debugging locally, I want `/h2-console` to remain enabled in the `dev` profile (and restricted to `Administrador`) while staying disabled by default and in `prod`, so that interactive database inspection works in development without weakening default or production security.
16. As an operator or developer migrating to PostgreSQL or MySQL, I want datasource URL, username, and password to be configurable via standard environment variables (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`) in either the OS environment or a local `.env` file, so that switching databases requires no property-file rewrites.
17. As a developer switching relational engines later, I want hardcoded H2 driver class and Hibernate dialect overrides removed, so that Spring Boot and Hibernate automatically detect the JDBC driver and SQL dialect from the configured datasource URL.
18. As a developer collaborating via Git, I want local persistent database files (`data/`, `*.mv.db`, `*.trace.db`, `*.lock.db`) to be ignored by version control, so that binary local state never pollutes commits or causes merge conflicts.
19. As a developer running automated tests locally or in CI, I want the test suite to run against an isolated in-memory H2 database, so that executing tests is fast, deterministic, and never locks, mutates, or wipes persistent local data.
20. As a developer configuring a fresh environment, I want the committed environment template (`.env.example`) to document commented datasource and seeding variables alongside existing auth variables, so that overriding database connections is self-explanatory.
21. As an evaluator or database administrator, I want a standalone, executable SQL script (`sirbull_veterinaria.sql` in a top-level `database` directory) containing the full 28-table schema (`CREATE TABLE`, primary keys, foreign keys, unique constraints, and indexes), so that I can inspect or recreate the entire relational model directly in SQL.
22. As an evaluator or database administrator, I want the standalone SQL script to include sample `INSERT` statements matching the clinic's initial demo dataset (including valid BCrypt password hashes for the 5 demo `Usuario` accounts and proper `RolEnum` / `EstadoCita` / `EstadoAlmacen` values), so that importing the script yields an immediately login-ready database.
23. As a developer maintaining the project, I want the standalone SQL script to stay outside Spring Boot's automatic startup SQL initialization path, so that it does not conflict with Hibernate schema evolution (`ddl-auto=update`) or `DataSeeder` during normal startup.
24. As a developer maintaining schema accuracy, I want automated verification that executes the standalone SQL script against an empty H2 database and validates it with Hibernate (`ddl-auto=validate`), so that any drift between the SQL script and the 28 JPA entities is caught immediately.
25. As an evaluator reviewing project documentation, I want the non-functional requirements (`RNF-04`, `RNF-06`, `RNF-17`) and repository developer guide to accurately describe file-backed local H2 persistence, isolated in-memory test H2, environment-driven portability to PostgreSQL/MySQL, gated seeding, and the standalone SQL deliverable, so that documentation and code stay aligned.

## Implementation Decisions

- **Default Persistent Datasource & Auto-Detection**:
  - Replace the hardcoded in-memory H2 datasource URL in the default backend configuration with an environment-overridable file-backed H2 URL defaulting to a local data folder (`jdbc:h2:file:./data/idat_proyecto_db;AUTO_SERVER=TRUE`), preserving `root` / `root` as local fallback credentials via `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` placeholders (ensuring overrides work seamlessly both from OS environment variables and from local `.env` files loaded via `spring.config.import`).
  - Remove the hardcoded JDBC driver class name and Hibernate database-platform dialect properties so Spring Boot and Hibernate auto-detect both from JDBC metadata, enabling future transitions to PostgreSQL or MySQL with only a JDBC driver dependency and environment configuration.
  - Retain Hibernate automatic schema evolution (`ddl-auto=update`) for runtime startup.
- **Profile-Gated `DataSeeder`**:
  - Introduce a boolean configuration property `app.seed.enabled` (mapped to `APP_SEED_ENABLED`, defaulting to `true` in base configuration and explicitly set to `false` in the `prod` profile).
  - Keep `DataSeeder` registered as a Spring bean so tests and tooling can invoke `seed()` explicitly when desired, while gating its `CommandLineRunner` startup execution on `app.seed.enabled` and preserving its existing idempotence guard (`usuarioRepository.count() > 0`).
- **H2 Console Security Policy**:
  - Preserve the existing H2 console profile and RBAC posture without weakening it: disabled in default and `prod` profiles, enabled only under the `dev` profile at `/h2-console`, and restricted to the `Administrador` role in Spring Security.
- **Test Datasource Isolation**:
  - Configure the backend test resource properties to override the datasource explicitly to an isolated in-memory H2 database (`jdbc:h2:mem:idat_proyecto_db_test;DB_CLOSE_DELAY=-1`) with test fallback credentials, guaranteeing that automated tests and CI pipelines never create, lock, or alter local persistent database files.
- **Repository Ignore Rules & Configuration Examples**:
  - Add ignore patterns for local H2 persistent storage (`data/`, `*.mv.db`, `*.trace.db`, `*.lock.db`) to repository version-control ignore rules so binary database state is never committed.
  - Add commented example entries for `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and `APP_SEED_ENABLED` to the repository environment template (`.env.example`), showing both persistent H2 and external relational DB override examples without real secrets.
- **Standalone Deliverable SQL Script**:
  - Author a standalone, executable H2 / standard ANSI SQL script named `sirbull_veterinaria.sql` inside a top-level `database` directory (intentionally outside Spring Boot's classpath SQL auto-initialization locations).
  - Include `CREATE TABLE` definitions for all 28 domain entities (`Usuario`, `Cliente`, `Mascota`, `Cita`, `Consulta`, `ExamenAuxiliar`, `RecetaMedica`, `OrdenExamen`, `ReferenciaMedica`, `Vacuna`, `Proveedor`, `Categoria`, `Familia`, `Marca`, `Producto`, `StockAlmacen`, `MovimientoStock`, `Ingreso`, `IngresoDetalle`, `Venta`, `DetalleVenta`, `NotaCredito`, `Devolucion`, `ComprobanteSeq`, `Auditoria`, `Configuracion`, `Pago`, `PasswordResetToken`), matching exact table names, column names, SQL types (including `TEXT` columns and `Configuracion`'s natural `clave` primary key), `GENERATED BY DEFAULT AS IDENTITY` primary keys, foreign key relationships, unique constraints (including `Usuario.email`, `Pago` composite `(serie, numero)`, and `Venta` composite `(serie, numero)` per ADRs 0002 and 0003), and secondary indexes required by `RNF-08`.
  - Include idempotent/ordered demo seed `INSERT` statements matching the `DataSeeder` dataset (5 `Usuario` records with genuine BCrypt password hashes and exact `RolEnum` Spanish string values, 2 `Cliente` records, `Mascota` records, 1 `Proveedor`, 2 `Cita` records, 8 `ExamenAuxiliar` catalog items, classified `Categoria`/`Familia`/`Marca` lookups, `Producto` catalog items, and corresponding `Disponible` `StockAlmacen` rows). No reporting `SELECT` queries are appended.
- **Documentation Synchronization**:
  - `REQUERIMIENTOS_NO_FUNCIONALES.md` (`RNF-04`, `RNF-06`, `RNF-17`) has already been updated inline during design to reflect file-backed H2 local persistence, isolated in-memory test H2, `app.seed.enabled` gating, auto-detected engine portability via `SPRING_DATASOURCE_*`, and the standalone SQL script.
  - Update the repository developer/agent guide (`AGENTS.md`) alongside implementation so the backend database summary accurately reflects file-backed H2 for local runtime, in-memory H2 for tests, and PostgreSQL/MySQL portability.
  - No `GLOSSARY.md` edits (purely infrastructure/persistence, no domain vocabulary changes) and no new ADR (easily reversible configuration change that preserves the existing PostgreSQL 15 production target).

## Testing Decisions

- **What makes a good test**: Assert observable external behavior at the highest boundary — database durability across real Spring context stop/start cycles, resolved Spring environment properties per profile, actual HTTP login responses (`POST /token`) and RBAC enforcement (`/h2-console/**`), Hibernate schema validation against the SQL deliverable, and clean database isolation during test runs — without mocking repositories or asserting private internal helper calls.
- **Single Testing Seam (Existing Spring Boot Context + `MockMvc` + Real H2)**:
  - **Test isolation & profile configuration (existing `@SpringBootTest` seam)**: Run the entire existing integration test suite against the isolated in-memory H2 test datasource and verify that no persistent files are created in the workspace. Verify profile behavior (`prod` sets `app.seed.enabled=false` and disables `/h2-console`; `dev` enables `/h2-console`; `/h2-console/**` remains restricted to `Administrador`).
  - **Gated `DataSeeder` behavior**: Boot an application context with `app.seed.enabled=false` against an empty database and verify zero `Usuario` rows are seeded on startup, while `app.seed.enabled=true` seeds demo data idempotently without duplicating on repeat runs.
  - **Real restart persistence & driver/dialect auto-detection**: Boot a real Spring Boot context configured via `SPRING_DATASOURCE_URL` pointing to a JUnit temporary-directory file-backed H2 URL (`jdbc:h2:file:<tempDir>/idat_proyecto_db;AUTO_SERVER=TRUE`) with no explicit driver or dialect overrides; persist new domain records (`Cliente` + `Mascota`), shut the context down completely, boot a fresh context against the same file, and verify the persisted records survive the restart and demo data is not duplicated.
  - **Standalone SQL script end-to-end verification**: Execute `sirbull_veterinaria.sql` via H2 script execution against a fresh empty H2 database, then boot a Spring Boot context against that database with `spring.jpa.hibernate.ddl-auto=validate` and `app.seed.enabled=false`. Verify startup succeeds (proving all 28 table/column/constraint definitions match the JPA entities), expected demo record counts exist, and `POST /token` with seeded credentials (`admin` / `admin123`) returns `200 OK` with a valid JWT.
- **Prior Art**: Follows the established `@SpringBootTest` + `MockMvc` + `@ActiveProfiles` / `@TestPropertySource` integration testing patterns already used across the authentication/security and reporting/`DataSeeder` integration test suites.

## Out of Scope

- Adding MySQL or PostgreSQL JDBC driver dependencies or Docker Compose database services right now (remains a trivial future follow-up enabled by this spec's env-var portability).
- Migrating schema evolution to Flyway or Liquibase versioned migrations.
- Automated scheduled database backups (`@Scheduled` `SCRIPT TO` / `pg_dump` retention jobs) beyond documenting the existing `RNF-04` policy.
- Converting the standalone SQL script into MySQL-specific or PostgreSQL-specific dialects or embedding reporting `SELECT` queries inside it.
- Changing frontend API configuration or adding frontend database tooling.

## Further Notes

- Existing `ReportesAndDataSeederIntegrationTests` currently asserts 3 `Mascota` and 47 `Producto` records whereas `DataSeeder` was later expanded to seed 5 `Mascota` and 49 `Producto` records (`Luna`, `Toby`, `P048`, `P049`); during implementation, verify the test suite baseline carefully and ensure both `DataSeeder` and `sirbull_veterinaria.sql` stay consistent with the live catalog without silently breaking existing tests.
- Using `GENERATED BY DEFAULT AS IDENTITY` (instead of `GENERATED ALWAYS AS IDENTITY`) in `sirbull_veterinaria.sql` allows explicit primary-key IDs in seed `INSERT` statements while ensuring subsequent auto-generated inserts advance cleanly (using `ALTER TABLE ... ALTER COLUMN id RESTART WITH ...` after seeded inserts so new inserts never collide with seeded IDs).
- Keeping `spring.h2.console.enabled=false` by default preserves the existing security posture; developers who want the web H2 Console locally start the backend with the `dev` profile active (`-Dspring-boot.run.profiles=dev`) and authenticate as an `Administrador`.
