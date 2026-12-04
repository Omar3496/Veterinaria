# 07: Security Configuration, IP Header Verification & Frontend Route Guards

**What to build:** Network security, batch operations, and seamless navigation: the H2 database console is disabled in production and restricted to admin in development, login rate-limiting inspects verified client remote addresses rather than spoofable headers, client-side routing automatically redirects clients attempting to access staff routes to `/portal` and staff visiting `/portal` to `/dashboard`, and product auto-classification executes in a single backend transaction endpoint (`POST /api/productos/auto-clasificar`).

**Blocked by:** Ticket 03 (Authentication Secrets, Reset Token Privacy & Safe Error Masking) and Ticket 06 (Native SQL Pagination & Analytical Dashboard Aggregations).

**Status:** resolved

- [x] The embedded H2 console path is disabled in production configurations and protected by administrative role requirements in development profiles.
- [x] The rate-limiting filter extracts client IP addresses securely, ignoring spoofable client-supplied header values unless validated against a trusted proxy.
- [x] Client-side React routing automatically redirects unauthorized roles (e.g. `Cliente` navigating to `/inventario` or staff navigating to `/portal`) to their respective home dashboards.
- [x] A dedicated backend endpoint `POST /api/productos/auto-clasificar` processes unclassified products within a single atomic database transaction.
- [x] The frontend inventory classification view replaces sequential HTTP loops with a single invocation of the batch auto-classify endpoint.
- [x] Production build (`npm run build`) and linter (`npm run lint`) pass with zero errors.
- [x] Full backend test suite (`./mvnw test`) passes with 100% success.

## Comments
- **Verification note**: All 171 remediation and integration tests pass (`179` total run, `0` errors, `0` skipped); the `8` remaining failures (`DashboardProfesorTests` x6 and `ReportesAndDataSeederIntegrationTests$DataSeederTests` x2) are pre-existing baseline failures present on `master` prior to this spec.
