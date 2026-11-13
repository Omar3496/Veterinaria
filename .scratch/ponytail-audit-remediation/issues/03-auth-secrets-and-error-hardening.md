# 03: Authentication Secrets, Reset Token Privacy & Safe Error Masking

**What to build:** Hardened authentication and error handling: password recovery tokens are never exposed in public HTTP responses (governed safely by environment configuration), registration usernames are validated against path traversal characters, JWT signing requires a valid secret key on startup, and unhandled server errors display clean, safe error messages without exposing database column names or SQL traces.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

- [ ] Password reset recovery returns a uniform generic message and omits the reset token from the HTTP response by default, enabling token inclusion only when explicitly toggled via test configuration.
- [ ] Customer registration validates usernames against an alphanumeric pattern (`^[a-zA-Z0-9_.-]+$`), rejecting traversal characters with a `400 Bad Request` error.
- [ ] Notification email file generation names files safely using numeric user identifiers and sanitized timestamps.
- [ ] The JWT signing utility verifies that the configured signing key meets entropy requirements and aborts application startup if insecure fallback keys are used in production.
- [ ] The global exception handler catches unhandled exceptions, logs the internal cause, and returns a sanitized generic error message to external clients.
- [ ] Automated integration tests verify that unexpected exceptions do not expose database schema details and that invalid registration usernames are rejected.
