# 01: Stateless Google OIDC login end-to-end for existing Usuario accounts

**What to build:** Enable any existing, active `Usuario` (staff or portal `Cliente`) to sign in with Google from the Login screen through the stateless Spring Boot OAuth2/OIDC flow, receive a standard JWT via the frontend OAuth2 callback route, record a `LOGIN` `Auditoria` entry, and land on `/dashboard` (staff) or `/portal` (`Cliente`) — or return to `/login` with a clear Spanish error banner when Google authentication fails, the email is unverified, no matching `Usuario` exists, or the account is inactive. OAuth2 credentials are loaded cleanly via native Spring Boot `.env` / environment-variable configuration with no hardcoded secrets in version control.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Google OAuth2 client ID and secret are configured via `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` placeholders with native optional `.env` import, `.env` is gitignored, and a `.env.example` template is provided (no literal secrets in tracked config).
- [ ] The backend remains `STATELESS` while persisting OAuth2 authorization requests across the Google redirect using a short-lived `HttpOnly`, `SameSite=Lax` cookie-based `AuthorizationRequestRepository` (with `Secure` matching the request scheme).
- [ ] `Usuario.email` enforces uniqueness for non-null values so case-insensitive email lookup never collides.
- [ ] Successful Google OIDC login for an existing, active `Usuario` with `email_verified = true` records a `LOGIN` event in `Auditoria` and redirects the browser to `${app.frontend-url}/oauth2/callback#token=<jwt>` with a valid JWT (`sub`, `rol`).
- [ ] OAuth2 failures, unverified emails, inactive accounts, and (until Ticket 02) unknown emails redirect to `${app.frontend-url}/login?oauth_error=<message>` instead of rendering raw JSON or a backend 404.
- [ ] The Login page offers a "Continuar con Google" button navigating directly to the backend `/oauth2/authorization/google` endpoint and displays any `oauth_error` query message cleanly.
- [ ] The frontend `/oauth2/callback` route reads `#token=<jwt>` from the URL fragment, clears the fragment from browser history, stores the session via the auth store, and navigates to `/portal` (`Cliente`) or `/dashboard` (other roles).
- [ ] Backend integration tests cover stateless cookie round-trip, success redirect with JWT + `Auditoria` `LOGIN`, and failure/inactive/unverified redirects; frontend lint and production build pass.
