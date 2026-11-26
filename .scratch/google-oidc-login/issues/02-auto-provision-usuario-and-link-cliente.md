# 02: Auto-provision passwordless Usuario and auto-link walk-in Cliente on first Google login

**What to build:** Extend Google OIDC login so a brand-new user with a verified Google email is automatically provisioned as an active, passwordless `Usuario` with role `Cliente` and a unique derived `username`, issuing a JWT and recording a `LOGIN` `Auditoria` entry. If an unlinked walk-in `Cliente` already exists in the system with that exact verified email, automatically link that `Cliente` to the newly created `Usuario` so the user can enter `/portal` right away. Passwordless `Usuario` accounts must be safely rejected on local `/token` username/password login without errors.

**Blocked by:** 01: Stateless Google OIDC login end-to-end for existing Usuario accounts

**Status:** ready-for-agent

- [ ] First-time Google OIDC login with `email_verified = true` and no existing `Usuario` creates an active `Usuario` with role `Cliente`, `hashedPassword = null`, the verified `email`, and a unique `username` derived from the email prefix (appending a suffix on collision).
- [ ] If an unlinked `Cliente` (`usuario == null`) already exists with that exact verified email (case-insensitive), the newly created `Usuario` is automatically linked to that `Cliente`.
- [ ] If a `Cliente` with that email is already linked to another `Usuario`, no duplicate link is overwritten and normal lookup/provisioning rules are preserved.
- [ ] The newly provisioned `Usuario` receives a valid JWT via `/oauth2/callback#token=<jwt>` and records a `LOGIN` event in `Auditoria`.
- [ ] Attempting local password login (`POST /token`) against a passwordless (`hashedPassword == null`) `Usuario` cleanly returns `401 Unauthorized` without throwing a null-pointer or encoder exception.
- [ ] Backend integration tests cover brand-new Google `Usuario` provisioning, username collision suffixing, walk-in `Cliente` auto-linking, and passwordless `/token` rejection.
