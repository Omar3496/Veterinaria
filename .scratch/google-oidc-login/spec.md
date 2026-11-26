# Google OIDC Login & Post-Google Cliente Onboarding

**Status:** resolved

## Problem Statement

Users of Sirbull Pet Clinic currently have to register and sign in manually with a username and password, even though a partial Google OAuth2/OIDC configuration exists in the backend. As built, Google login cannot complete: the OAuth2 credentials use invalid placeholder syntax with literal values committed to configuration, the backend's stateless session policy drops the OAuth2 authorization request across the Google redirect, the callback handler writes raw JSON to the browser instead of handing a JWT to the React SPA, and the frontend has no Google login button, callback route, or onboarding flow for new `Cliente` users who do not yet have a `dni` and `telefono` on file.

## Solution

Complete the stateless Google OIDC login flow end-to-end across the Spring Boot backend and React SPA, paired with two-step `Cliente` profile onboarding:

1. Users click "Continuar con Google" on the Login screen and authenticate through Google OIDC via the backend while keeping the backend fully stateless using a short-lived `HttpOnly`, `SameSite=Lax` cookie for the OAuth2 authorization request.
2. On a verified Google login, existing active `Usuario` accounts (staff or `Cliente`) receive their standard JWT via a frontend callback URL fragment (`#token=<jwt>`) and record a `LOGIN` `Auditoria` entry.
3. Brand-new verified Google users are automatically provisioned as active, passwordless `Usuario` accounts with role `Cliente` (and auto-linked to an existing unlinked walk-in `Cliente` matching their verified email when present).
4. Any `Cliente`-role `Usuario` without a linked `Cliente` record is automatically guided to a `/completar-perfil` onboarding screen to submit their `nombre`, unique `dni`, and unique `telefono` before entering `/portal`.

## User Stories

1. As an existing `Administrador`, I want to sign in with my pre-registered Google email from the Login screen, so that I can reach `/dashboard` without typing my password.
2. As an existing `Veterinario`, I want to sign in with my pre-registered Google email from the Login screen, so that I can access clinical workflows quickly and securely.
3. As an existing `Recepcionista`, I want to sign in with my pre-registered Google email from the Login screen, so that I can manage appointments and POS sales without entering local credentials.
4. As an existing portal `Cliente`, I want to sign in with my Google account matching my `Usuario` email, so that I can enter `/portal` directly and view my `Mascota` records, `Cita` schedule, and orders.
5. As a walk-in `Cliente` previously registered at reception with my email (and no portal `Usuario`), I want my first Google sign-in to automatically create my `Usuario` and link it to my existing `Cliente` profile, so that I immediately see my pets and history in `/portal` without re-entering my DNI or phone.
6. As a brand-new visitor signing in with Google for the first time, I want the system to automatically create my `Usuario` account with role `Cliente`, so that I do not have to pick a username and password upfront.
7. As a brand-new Google `Cliente` without a linked `Cliente` profile yet, I want to be redirected automatically from the OAuth2 callback to `/completar-perfil`, so that I can provide my `nombre`, `dni`, and `telefono` once and unlock `/portal`.
8. As a Google `Cliente` who closed the browser before finishing `/completar-perfil`, I want subsequent visits to `/portal` to redirect me back to `/completar-perfil`, so that I never encounter broken 404 screens in the portal.
9. As a `Cliente` who has already completed my `Cliente` profile, I want visiting `/completar-perfil` to redirect me straight to `/portal`, so that I cannot accidentally submit duplicate profile records.
10. As a staff `Usuario` (`Administrador`, `Veterinario`, `Recepcionista`), I want visiting `/completar-perfil` to redirect me to `/dashboard`, so that staff accounts are never prompted for a `Cliente` profile.
11. As a user whose Google email is not verified (`email_verified != true`), I want the login to be rejected and redirected back to `/login` with a clear Spanish error message, so that unverified addresses cannot hijack or create accounts.
12. As a deactivated `Usuario` (`isActive = false`), I want my Google sign-in attempt to be rejected and redirected to `/login` with an "Usuario inactivo" error message, so that suspended accounts cannot bypass deactivation via Google.
13. As a user who cancels the Google consent screen or encounters an OAuth2 provider error, I want to be returned cleanly to `/login` with a descriptive Spanish error message, so that I am never stranded on a raw backend error or 404 page.
14. As a user signing in with Google, I want my JWT to be delivered via URL fragment (`#token=<jwt>`) and cleared from browser history immediately after login, so that the token is never sent in HTTP request headers/logs or left visible in the address bar.
15. As a passwordless Google-provisioned `Usuario`, I want local `/token` password login attempts against my account to fail cleanly with `401 Unauthorized` (never a server error), so that my account cannot be logged into with an empty or arbitrary password.
16. As a `Cliente` completing `/completar-perfil`, I want the system to reject a `dni` or `telefono` that already belongs to another `Cliente` with `400 Bad Request` (`DNI o Teléfono ya registrado`), so that nobody can hijack another customer's clinical or billing records by guessing a DNI.
17. As an `Administrador`, I want every successful Google OIDC login to record a `LOGIN` entry in `Auditoria`, so that audit traceability matches local `/token` logins.
18. As an `Administrador`, I want `Usuario.email` to be unique across non-null emails, so that Google email lookups are unambiguous and never fail due to duplicate records.
19. As a developer running the backend locally, I want Google OAuth2 credentials to load automatically from a gitignored `.env` file (with a committed `.env.example` template) and from OS/Docker environment variables in production, so that secrets are never committed to version control.
20. As a developer deploying the backend, I want the backend to remain 100% stateless (`SessionCreationPolicy.STATELESS`) during Google OIDC login, so that no server-side HTTP session state or sticky sessions are required.

## Implementation Decisions

- **Stateless OAuth2 Authorization Request Persistence**: Keep Spring Security's `SessionCreationPolicy.STATELESS` and replace the default HTTP-session authorization request repository with a cookie-based `AuthorizationRequestRepository` storing the HMAC-SHA256-signed JSON-serialized `OAuth2AuthorizationRequest` in a short-lived `HttpOnly`, `SameSite=Lax` cookie (`Secure` aligned to the request scheme) that is cleared upon callback completion or failure.
- **Native `.env` Credential Configuration**: Configure Google OAuth2 client ID and secret via `${GOOGLE_CLIENT_ID:placeholder-client-id}` and `${GOOGLE_CLIENT_SECRET:placeholder-client-secret}` placeholders (non-empty fallback required by `OAuth2ClientProperties` in dev/test) and frontend redirect origin via `${APP_FRONTEND_URL:http://localhost:5173}` using Spring Boot's native `spring.config.import=optional:file:.env[.properties]`. Gitignore `.env` and commit a `.env.example` template with no real secrets.
- **Database Schema & Identity Integrity**: Enforce uniqueness on `Usuario.email` (nullable, unique when present) so case-insensitive email lookup always resolves to at most one `Usuario`. Allow `Usuario.hashedPassword` to be `null` for Google-provisioned accounts, and guard local `/token` authentication so a `null` `hashedPassword` immediately returns `401 Unauthorized`.
- **Google OIDC Success & Failure Handlers**:
  - Require `email` non-null and `email_verified = true`; otherwise redirect to `${frontendUrl}/login?oauth_error=<encoded message>`.
  - Look up `Usuario` by `email` (case-insensitive). If absent, create an active `Usuario` with role `Cliente`, `hashedPassword = null`, verified `email`, and a unique `username` derived from the sanitized email local-part (appending a numeric suffix on collision).
  - When auto-provisioning a new `Usuario`, check for an existing `Cliente` matching the verified email (case-insensitive) whose `usuario` is `null`; if found, link that `Cliente` to the new `Usuario` immediately (never overwriting an already-linked `Cliente`).
  - Reject inactive `Usuario` accounts (`isActive != true`) by redirecting to `${frontendUrl}/login?oauth_error=<encoded message>`.
  - Generate the standard `HmacSHA256` JWT (`sub = username`, `rol = rol.getValue()`), record a `LOGIN` `Auditoria` entry, and redirect to `${frontendUrl}/oauth2/callback#token=<jwt>`.
  - Configure an `AuthenticationFailureHandler` on `oauth2Login()` that clears the OAuth2 state cookie and redirects to `${frontendUrl}/login?oauth_error=<encoded message>`.
- **Cliente Profile Completion API Contract**:
  - Add `POST /api/clientes/me` restricted to role `Cliente`, accepting `nombre`, `dni`, and `telefono` (JSON `snake_case`, matching existing `Cliente` DTO conventions).
  - Validate required fields and DNI/phone format rules consistent with `Cliente` registration; reject duplicate `dni` or `telefono` with `400 Bad Request` (`{"detail": "DNI o Teléfono ya registrado"}`), and reject if the authenticated `Usuario` already has a linked `Cliente` with `409 Conflict`.
  - Create the `Cliente` linked to the authenticated `Usuario`, copying `email` from the `Usuario`, and return the created `Cliente` DTO.
- **Frontend Auth & Onboarding Flow**:
  - Add a "Continuar con Google" button on the Login screen that navigates directly to `${BACKEND_ORIGIN}/oauth2/authorization/google` (matching the registered Google redirect host/port so the `SameSite=Lax` cookie stays first-party to the backend), and render any `oauth_error` query parameter in the Login error alert.
  - Add `/oauth2/callback` to parse `#token=<jwt>` from `window.location.hash`, clear the hash via history replacement, persist the session in the Zustand auth store, and route non-`Cliente` roles to `/dashboard` or `Cliente` roles to `/portal` (or `/completar-perfil` if `GET /api/clientes/me` returns `404`).
  - Guard `/portal` so any `Cliente` whose `GET /api/clientes/me` returns `404` is redirected to `/completar-perfil`.
  - Add `/completar-perfil` requiring `nombre`, `dni`, and `telefono`, submitting to `POST /api/clientes/me`, displaying backend `{ "detail": ... }` errors cleanly, redirecting already-onboarded `Cliente` users to `/portal`, and redirecting non-`Cliente` roles to `/dashboard`.
- **Domain Documentation & ADR Alignment**: Decisions are recorded in ADR 0002 (`Stateless Google OIDC Login with Two-Step Cliente Onboarding`), `GLOSSARY.md`, `REQUERIMIENTOS_FUNCIONALES.md` (`RF-01`, `RF-02`), and `REQUERIMIENTOS_NO_FUNCIONALES.md` (`RNF-01`, `RNF-08`).

## Testing Decisions

- **Good test philosophy**: Test external HTTP and persistence behavior through the highest boundary (status codes, redirect `Location` headers, cookies, JWT validity, database state, and `Auditoria` records) rather than internal helper calls or private implementation details.
- **Primary backend seam (existing)**: `@SpringBootTest` + `MockMvc` with `springSecurity()` against in-memory H2, following the prior art established by the existing authentication/security and client/pet integration test suites.
  - Verify `GET /oauth2/authorization/google` issues a redirect to Google with an `HttpOnly`, `SameSite=Lax` OAuth2 request cookie and creates no `JSESSIONID`.
  - Verify `POST /api/clientes/me` and `GET /api/clientes/me` across `404` pre-onboarding, `200` post-onboarding, `400` duplicate `dni`/`telefono`, `409` already-linked profile, and `403` RBAC for non-`Cliente` roles.
  - Verify `POST /token` cleanly returns `401 Unauthorized` for passwordless Google `Usuario` accounts.
- **External Google boundary seam (single stub)**: At the same `MockMvc` HTTP boundary on `/login/oauth2/code/google` (replaying the cookie issued by `/oauth2/authorization/google`), stub only the outbound Google token/OIDC user lookup so the full Spring Security filter chain, cookie repository, `Usuario` auto-provisioning, username collision suffixing, walk-in `Cliente` auto-linking, `Auditoria` `LOGIN` logging, and `#token=<jwt>` / `?oauth_error=...` redirects execute unmocked.
- **Frontend verification seam**: No frontend unit test runner is configured; verify frontend changes with `npm run lint` (`oxlint`) and `npm run build`, plus interactive smoke verification of `/login` → `/oauth2/callback` → `/completar-perfil` → `/portal`.

## Out of Scope

- Other social or enterprise OIDC providers (Microsoft, Apple, GitHub, Facebook).
- Linking or unlinking multiple OAuth providers to a single `Usuario` in a profile settings page.
- Google One Tap / frontend-only Google Identity Services (`@react-oauth/google`) ID token exchange.
- Sending welcome emails or SMTP integration upon Google auto-provisioning.
- Automatic credential rotation in Google Cloud Console (handled manually by the operator if secrets were previously exposed).

## Further Notes

- The work is broken down into three sequential vertical-slice tickets under `.scratch/google-oidc-login/issues/` (`01` through `03`), starting with stateless Google OIDC login for existing `Usuario` accounts, then auto-provisioning + walk-in `Cliente` linking, and finally `/completar-perfil` onboarding.
- Because the backend runs on `:8081` and the Vite dev server on `:5173`, navigating directly to `:8081/oauth2/authorization/google` ensures the OAuth2 state cookie is scoped to the exact host/port that receives Google's callback (`http://localhost:8081/login/oauth2/code/google`).
