# 02: Profile-gated idempotent DataSeeder (`app.seed.enabled`)

**What to build:** Ensure automatic demo data seeding on startup is safe for a persistent database by gating `DataSeeder` behind `app.seed.enabled` (`APP_SEED_ENABLED`) — enabled by default for local development so fresh databases boot ready to use, and disabled automatically in the `prod` profile so weak demo `Usuario` credentials are never inserted into an empty production database — while preserving idempotence across restarts and keeping the `DataSeeder` integration test suite aligned with the live demo catalog.

**Blocked by:** 01: Persistent file-backed H2 datasource, portable env-var config & isolated test DB

**Status:** resolved

- [x] `DataSeeder` startup execution (`CommandLineRunner`) is gated by `app.seed.enabled` (mapped to `APP_SEED_ENABLED`), defaulting to `true` in base configuration and explicitly set to `false` in the `prod` profile.
- [x] `DataSeeder` remains a registered Spring bean whose `seed()` method stays idempotent (`usuarioRepository.count() > 0` guard) and directly callable when explicitly invoked in tests.
- [x] The committed environment template (`.env.example`) documents the optional `APP_SEED_ENABLED` setting alongside the datasource variables.
- [x] Automated integration tests verify that booting with `app.seed.enabled=false` (and checking the `prod` profile property resolution) leaves `Usuario` empty on startup, while booting with `app.seed.enabled=true` seeds the demo dataset idempotently without duplicating rows across restarts.
- [x] Existing `DataSeeder` integration test assertions are aligned with the live demo catalog counts (`Usuario`, `Cliente`, `Mascota`, `Cita`, `ExamenAuxiliar`, `Proveedor`, `Producto`, `StockAlmacen`) so the full test suite passes cleanly.

## Comments
- Resolved on `feat/persistent-database-and-sql-script` via commits `425509d` and `6a951ae`.
