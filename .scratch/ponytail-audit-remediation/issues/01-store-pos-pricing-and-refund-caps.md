# 01: Store & POS Authoritative Pricing and Refund Caps

**What to build:** Complete pricing and refund integrity across sales: online store buyers (`Cliente`) are authoritatively charged the catalog price regardless of payload tampering, staff in POS can only enter strictly positive custom prices, and post-delivery returns cannot exceed the actual monetary amount paid.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

- [ ] When a `Cliente` user creates a sale, any `precio_unitario` supplied in the payload is ignored and the authoritative price is pulled from the active catalog product entity.
- [ ] Line item subtotals and overall sales totals are recalculated authoritatively on the server, rejecting sales with non-positive quantities.
- [ ] When staff members (`Administrador`, `Recepcionista`) enter custom unit prices in the POS, prices less than or equal to zero are rejected with a `400 Bad Request` error.
- [ ] When processing post-delivery returns, return amounts (`monto`) greater than the original sale's total paid amount or less than or equal to zero are rejected with a `400 Bad Request` error.
- [ ] Automated integration tests verify that client-submitted unit prices cannot override the catalog price, staff cannot enter negative unit prices, and returns cannot exceed paid totals.
