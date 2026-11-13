# 04: Centralized Receipt Sequencing with Pessimistic Row Locking

**What to build:** Guaranteed non-duplicate legal receipt numbers (`BA64` Boletas and `FA64` Facturas) under concurrent load: both sales checkouts and appointment payments delegate sequence allocation to an isolated `ComprobanteService` that applies `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`) on the sequence row, ensuring simultaneous transactions serialize during counter incrementation.

**Blocked by:** Ticket 01 (Store & POS Authoritative Pricing and Refund Caps) and Ticket 02 (Appointment Pricing Authority, Payment Idempotency & Customer Portal Payment Flow).

**Status:** ready-for-agent

- [ ] A dedicated `ComprobanteService` encapsulates all electronic receipt sequence allocations under an isolated transaction boundary (`Propagation.REQUIRES_NEW`).
- [ ] The sequence repository uses pessimistic write locking (`LockModeType.PESSIMISTIC_WRITE`) during counter retrieval to serialize concurrent sequence increments.
- [ ] Sales creation and appointment payment processing delegate sequence numbering exclusively to `ComprobanteService`.
- [ ] Unique constraints are defined on `(serie, numero)` across sales and payments entities.
- [ ] Concurrent execution integration tests verify that simultaneous checkouts on the same document series receive sequential, non-duplicated numbers without error.
