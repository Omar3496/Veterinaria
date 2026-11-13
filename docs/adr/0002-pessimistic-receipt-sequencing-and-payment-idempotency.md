# 0002. Pessimistic Receipt Sequencing & Payment Idempotency

## Status
Accepted

## Context
Under Peruvian tax regulation (SUNAT), electronic receipts (`Boleta` `BA64` and `Factura` `FA64`) must be strictly correlative, gapless, and free of duplicates. In the system, both sales (`VentaService`) and appointment services (`PagoService`) emit receipts from the shared `ComprobanteSeq` sequence table. 

Previously, both services queried the sequence table with plain `findBySerie` without concurrency locking. Under concurrent POS purchases or customer portal payments, two transactions could read the same `ultimoNumero`, resulting in duplicate invoice numbers. Furthermore, `PagoService.procesarPago` lacked a terminal-state guard, allowing network retries or repeated requests on a `COMPLETADO` payment to repeatedly increment the sequence counter and overwrite issued receipts. Additionally, `Cliente` roles could submit arbitrary `precio_unitario` and `monto` payloads.

## Decision
1. **Centralized Sequence Generation**:
   Isolate invoice counter increments into a standalone `ComprobanteService` that queries `ComprobanteSeq` using `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`). Both `VentaService` and `PagoService` delegate sequence generation exclusively to this service.
2. **Payment Processing Idempotency**:
   `PagoService.procesarPago` verifies the current payment status before processing. If `dbPago.getEstado()` is already `COMPLETADO`, it immediately rejects the request with `400 Bad Request: "El pago ya se encuentra completado"` without incrementing the fiscal sequence counter.
3. **Server-Side Pricing Authority**:
   When processing requests from a `Cliente` role, the backend authoritatively overrides client-submitted `precio_unitario` with `Producto.precio` in `VentaService` and overrides `monto` with `ConfiguracionService.obtenerConfigPago()` in `PagoService`. Custom price adjustments are restricted to staff roles in POS and must be strictly positive (`> 0`).
4. **Capped Refund Amounts**:
   In `VentaService.devolverVenta`, return amounts (`req.getMonto()`) are validated and strictly capped at the net monetary total paid (`venta.getTotal()`).

## Consequences
- **Positive**: Eliminates duplicate invoice numbers and skipped sequences during concurrent checkouts. Prevents price tampering by untrusted clients. Ensures idempotent payment processing.
- **Trade-off**: Concurrent checkouts for the same document series (`BA64` or `FA64`) momentarily serialize during counter incrementation. Given the sub-millisecond database lock time, throughput easily accommodates the clinic's expected load without introducing distributed sequence infrastructure.
