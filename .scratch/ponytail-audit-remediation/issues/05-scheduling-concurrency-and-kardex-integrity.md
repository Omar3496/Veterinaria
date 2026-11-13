# 05: Scheduling Concurrency, Kardex Movement Traceability & Safe State Transitions

**What to build:** Calendar and inventory consistency: appointment scheduling prevents concurrent double-booking of doctors and rejects past dates, administering a vaccine from inventory automatically records an immutable `VACUNA` Kardex stock movement, manual stock adjustments reject negative numbers, and deleting active clients checks for existing medical or purchase history and safely rejects with HTTP 400 instead of crashing.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

- [ ] Appointment scheduling and rescheduling validate that the requested timestamp is not in the past relative to the current system time, rejecting past dates with a `400 Bad Request` error.
- [ ] Doctor appointment booking verifies overlapping schedule intervals and serializes reservation to prevent concurrent double-booking.
- [ ] Administering a vaccine with an associated inventory product decrements stock and records an immutable `VACUNA` movement in the Kardex with the responsible veterinarian and patient reference.
- [ ] Manual stock adjustments validate that the quantity is strictly greater than zero (`> 0`), rejecting negative numbers.
- [ ] Client deletion inspects historical associations (pets, appointments, sales, consultations); if history exists, deletion is rejected with a `400 Bad Request` error to protect data integrity.
- [ ] Automated integration tests verify that past dates are rejected, double-booking is prevented, vaccine Kardex movements are created, negative adjustments fail, and clients with history cannot be deleted.
