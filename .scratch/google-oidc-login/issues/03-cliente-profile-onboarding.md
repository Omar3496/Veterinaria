# 03: Post-Google Cliente profile onboarding (/completar-perfil + POST /api/clientes/me)

**What to build:** Complete the end-to-end journey for `Cliente`-role `Usuario` accounts (such as newly auto-provisioned Google users) that do not yet have a linked `Cliente` record. Whenever such a user finishes `/oauth2/callback` or visits `/portal`, redirect them to a `/completar-perfil` onboarding screen where they enter their `nombre`, unique `dni`, and unique `telefono`. Submitting calls `POST /api/clientes/me`, which creates and links their `Cliente` record using their `Usuario` email and unlocks `/portal`.

**Blocked by:** 02: Auto-provision passwordless Usuario and auto-link walk-in Cliente on first Google login

**Status:** resolved

- [x] `POST /api/clientes/me` (restricted to role `Cliente`) accepts `nombre`, `dni`, and `telefono`, creates a `Cliente` linked to the authenticated `Usuario` with the `Usuario`'s email, and returns the created `Cliente` payload.
- [x] `POST /api/clientes/me` validates required fields and rejects duplicate `dni` or `telefono` with `400 Bad Request` (`DNI o Teléfono ya registrado`) — never hijacking another person's existing `Cliente` record.
- [x] `POST /api/clientes/me` rejects a `Usuario` that already has a linked `Cliente` with `409 Conflict`.
- [x] On the frontend, both `/oauth2/callback` (for role `Cliente`) and `/portal` verify profile completion via `GET /api/clientes/me`; on `404`, they redirect to `/completar-perfil`.
- [x] Visiting `/completar-perfil` when a `Cliente` profile already exists (`GET /api/clientes/me` returns `200`) redirects straight to `/portal`, and non-`Cliente` roles are redirected to `/dashboard`.
- [x] Submitting `/completar-perfil` calls `POST /api/clientes/me`, displays backend validation errors cleanly on failure, and navigates to `/portal` on success.
- [x] Backend integration tests cover `POST /api/clientes/me` success, duplicate `dni`/`telefono` (`400`), already-linked conflict (`409`), and RBAC rejection (`403` for non-`Cliente`); frontend lint and production build pass.
