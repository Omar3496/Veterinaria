# 01: Persistent file-backed H2 datasource, portable env-var config & isolated test DB

**What to build:** Configure the Sirbull Pet Clinic backend to persist all domain data (`Usuario`, `Cliente`, `Mascota`, `Cita`, `Consulta`, `Vacuna`, `Ingreso`, `Producto`, `StockAlmacen`, `MovimientoStock`, `Venta`, `Pago`, `Devolucion`, `NotaCredito`, `ComprobanteSeq`, `Configuracion`, `Auditoria`, etc.) to a local file-backed H2 database by default so no data is lost across full server restarts, while enabling effortless future switching to PostgreSQL or MySQL via environment variables and keeping automated test runs completely isolated on an in-memory H2 database.

**Blocked by:** None (can start immediately)

**Status:** resolved

- [x] Default runtime datasource uses file-backed H2 (`jdbc:h2:file:./data/idat_proyecto_db;AUTO_SERVER=TRUE`) with `root` / `root` local fallback credentials, parameterized via `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` placeholders compatible with both OS environment variables and `.env` loading.
- [x] Hardcoded JDBC driver class and Hibernate database-platform dialect properties are removed so Spring Boot and Hibernate automatically detect driver and SQL dialect from the datasource URL.
- [x] Backend test configuration explicitly overrides the datasource to an isolated in-memory H2 database (`jdbc:h2:mem:idat_proyecto_db_test;DB_CLOSE_DELAY=-1`) so running the full test suite never creates, locks, or modifies persistent local database files.
- [x] `/h2-console` keeps its existing security posture: disabled by default and in the `prod` profile, enabled only in the `dev` profile, and restricted to the `Administrador` role.
- [x] Repository ignore rules exclude local H2 database files (`data/`, `*.mv.db`, `*.trace.db`, `*.lock.db`) so binary database state is never committed.
- [x] The committed environment template (`.env.example`) documents commented `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` override examples (without real secrets), and the project developer guide (`AGENTS.md`) is updated to reflect file-backed H2 for local runtime, in-memory H2 for tests, and PostgreSQL/MySQL portability.
- [x] An automated integration test boots a real Spring Boot context against a temporary file-backed H2 URL via `SPRING_DATASOURCE_URL` (exercising auto-detection), persists domain records (`Cliente` + `Mascota`), shuts the context down completely, boots a fresh context against the same file, and confirms the persisted records survive the restart without duplicating demo rows; the existing integration suite passes cleanly.

## Comments
- Resolved on `feat/persistent-database-and-sql-script` via commit `1496fcc`.
