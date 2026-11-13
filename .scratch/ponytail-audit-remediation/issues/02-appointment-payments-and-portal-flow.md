# 02: Appointment Pricing Authority, Payment Idempotency & Customer Portal Payment Flow

**What to build:** Full end-to-end appointment payment and booking flow: client appointment fees are calculated authoritatively from clinic tariffs, the customer portal renders the interactive payment modal (Yape, Plin, Card, Cash) so clients can pay immediately upon booking or from their appointments list, and payment confirmation rejects duplicate calls to prevent double-processing.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

- [ ] When a `Cliente` user initiates an appointment payment, any client-submitted `monto` is discarded and the fee is authoritatively derived from the active payment tariff configuration or auxiliary exam price.
- [ ] Processing a payment verifies the current payment record; if the payment is already in `COMPLETADO` status, subsequent requests are rejected with a `400 Bad Request` error.
- [ ] The customer portal renders an interactive payment modal dialog when `showPaymentModal` is active, displaying the appointment summary, amount, payment method selector, QR/transfer details, and confirm action.
- [ ] Customers can trigger the payment modal directly from the portal's appointment list for any appointment in `Pendiente` status.
- [ ] Automated integration tests verify that clients cannot submit arbitrary fees and that confirming a completed payment a second time fails safely with `400 Bad Request`.
- [ ] Frontend build and lint checks pass with zero errors.
