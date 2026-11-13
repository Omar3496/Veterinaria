# Status: ready-for-agent

# Ponytail Audit Remediation Specification

## Problem Statement

A thorough audit of the Sirbull Pet Clinic system revealed critical security vulnerabilities, financial integrity risks, race conditions, memory-exhaustion scalability bottlenecks, and customer portal usability blockers.

From the user and business perspective:
1. **Financial Manipulation**: Customers can manipulate unit prices in store checkout payloads to purchase expensive clinic items for pennies or negative sums. Similarly, clients can specify their own arbitrary appointment fees when booking consultations or surgeries.
2. **Broken Customer Payment Flow**: In the customer self-service portal, the appointment payment modal was omitted from the user interface. When booking an appointment that requires payment, the modal closes and nothing appears, stranding the booking in `Pendiente` status without any way for the customer to pay.
3. **Receipt Duplication and Race Conditions**: Electronic invoices (`Boleta` `BA64` and `Factura` `FA64`) lack row-level locking during sequence generation. Simultaneous purchases emit duplicate tax receipt numbers in violation of SUNAT tax regulations. Furthermore, repeated payment confirmation requests duplicate sequence numbers and overwrite previous receipts.
4. **Security and Secret Exposure**: Password recovery tokens are returned in public API responses in non-production environments. Unsanitized usernames in customer registration enable path traversal file creation. The JWT signing mechanism relies on a public hardcoded dev fallback. The H2 database console is publicly accessible, login rate-limiting can be bypassed with spoofed IP headers, and unhandled server errors leak database table schemas and SQL errors to clients.
5. **Inventory and Scheduling Inconsistencies**: Manual stock adjustments accept negative quantities that invert intended operations. Administering vaccines deducts inventory without creating a Kardex movement audit trail. Deleting active clients crashes with unhandled database foreign key errors. Appointments can be scheduled in the past or double-booked for the same doctor under concurrent requests.
6. **Severe Memory Bottlenecks**: Collection endpoints (citas, productos, clientes, mascotas) and analytical reporting endpoints load whole database tables into application RAM via Java stream slicing (`findAll()`), threatening heap exhaustion under real clinic data volume.

## Solution

Implement a comprehensive, phased remediation across the backend and frontend that guarantees financial accuracy, secures authentication, centralizes invoice sequencing under database row locking, establishes payment idempotency, restores the customer portal payment modal, eliminates inventory audit blind spots, protects routes by role, and offloads pagination and analytics to native SQL queries.

The remediation is organized into three sequential waves:
- **Wave 1 (Financial Integrity & Security Criticals)**: Server-side pricing authority, customer portal payment modal restoration, payment processing idempotency, refund caps, secure JWT secret enforcement, password reset token privacy, path traversal sanitization, and generic error message masking.
- **Wave 2 (Concurrency, Kardex & State Integrity)**: Centralized `ComprobanteService` with pessimistic sequence locking, doctor scheduling overlap prevention, past appointment rejection, vaccine stock Kardex movement recording, client deletion history guard, and positive-only manual stock adjustments.
- **Wave 3 (Scale, Performance & Frontend Routing)**: Database-level `Pageable` pagination, native SQL/JPQL report aggregations, upcoming-only appointment filtering, H2 console restriction, rate-limiting IP resolution hardening, client/staff route redirection, and single-transaction product auto-classification.

## User Stories

1. As a clinic administrator, I want online store prices to be authoritatively determined by the backend catalog, so that customers cannot alter unit prices in checkout payloads or submit negative order totals.
2. As a pet owner booking a service, I want my appointment fees to be computed automatically from clinic tariffs, so that I am always billed the legitimate price without manual data entry.
3. As a customer booking an appointment in the portal, I want an interactive payment dialog to appear immediately when payment is required, so that I can choose my payment method and complete my booking without friction.
4. As a customer with a previously booked pending appointment, I want to be able to pay for it directly from my appointments tab, so that my appointment transitions to `Programada`.
5. As a clinic accountant, I want payment processing to be strictly idempotent, so that retrying a payment request or double-clicking the pay button does not emit duplicate receipt numbers or alter existing invoices.
6. As a business owner, I want electronic receipts (Boleta and Factura) to be generated with database-level pessimistic locking, so that concurrent transactions never emit duplicate tax numbers.
7. As a security administrator, I want the backend to reject weak default JWT secrets on startup, so that attackers cannot forge administrative tokens.
8. As a pet owner requesting a password reset, I want my reset token delivered privately via email rather than returned in HTTP JSON responses, so that third parties cannot intercept my account reset link.
9. As a system administrator, I want customer registration usernames to be validated against an alphanumeric pattern, so that path traversal file creation attacks are completely blocked.
10. As a compliance officer, I want unhandled server errors to return a sanitized generic error message, so that internal database column names and SQL query structures are never leaked to external clients.
11. As a security administrator, I want login rate limiting to track client IP addresses reliably, so that brute-force credential attacks cannot bypass limits using rotated headers.
12. As a store cashier, I want post-delivery return refunds to be capped at the net monetary total paid on the sale, so that cash or credit note refunds cannot exceed original purchase totals.
13. As an inventory manager, I want manual stock adjustments to strictly require positive integers, so that inventory balances cannot be corrupted by sign inversion.
14. As a receptionist scheduling an appointment, I want the system to reject dates in the past, so that the clinic calendar only contains valid upcoming time slots.
15. As a veterinarian, I want the system to prevent overlapping bookings for my schedule, so that two clients cannot be booked with me at the exact same minute.
16. As a veterinarian applying a vaccine, I want the stock reduction to automatically create a `VACUNA` movement in the Kardex, so that pharmacy stock is fully auditable.
17. As a clinic administrator, I want client deletion to be blocked if the client has historical purchases, consultations, or appointments, so that clinical and fiscal histories are preserved.
18. As a pet owner logged into the portal, I want to be automatically redirected to `/portal` if I type a staff URL, so that I am never shown a broken or unauthorized internal screen.
19. As a clinic staff member, I want to be automatically redirected to `/dashboard` if I navigate to `/portal`, so that I work within my authorized workspace.
20. As an inventory specialist, I want product auto-classification to run as a single atomic backend operation, so that classifying dozens of products does not freeze the web browser.
21. As a database administrator, I want appointment, product, client, and pet listings to paginate via SQL `LIMIT` and `OFFSET`, so that JVM heap memory remains constant as the clinic database grows.
22. As an executive reviewing clinic metrics, I want the analytics dashboard to aggregate sales and appointments in SQL queries, so that reports load in sub-second times without loading whole-table histories into memory.
23. As a receptionist reviewing the dashboard, I want the "Próximas Citas" widget to display only real upcoming appointments, rather than loading past appointments from table inception.
24. As a system administrator, I want the embedded H2 console to be disabled in production environments and restricted to administrators in development, so that unauthorized network users cannot execute SQL commands.

## Implementation Decisions

### 1. Authoritative Pricing & Payment Bounds (Wave 1)
- In the sales creation workflow, if the authenticated user possesses the `Cliente` role, any `precio_unitario` provided in line item details is discarded; the line item unit price is assigned directly from the catalog entity's active price, and `total` is recalculated authoritatively.
- In appointment payment creation, if the authenticated caller is a `Cliente`, any client-supplied `monto` is discarded. The amount is derived strictly from the active service configuration or associated auxiliary exam catalog price.
- In manual POS sales by staff (`Administrador`, `Recepcionista`), custom unit prices are permitted only if strictly greater than zero (`> 0`).
- In sales returns, the refund amount is validated to be strictly greater than zero and less than or equal to the total monetary amount paid on the original sale entity.

### 2. Customer Portal Payment Interface (Wave 1)
- The customer portal interface incorporates a dedicated payment dialog modal component triggered by payment initiation state.
- The dialog renders the selected payment method (Yape, Plin, Card, Cash), destination account instructions/QR placeholder, summary of the fee, and an action button to submit the payment confirmation request.
- The portal's appointments table includes a "Pagar cita" action button for any appointment in `Pendiente` status whose payment remains uncompleted.

### 3. Electronic Sequence Generation & Payment Idempotency (Waves 1 & 2)
- Electronic receipt number allocation (`BA64` for Boleta, `FA64` for Factura) is encapsulated within a dedicated `ComprobanteService` configured with an isolated transaction boundary (`Propagation.REQUIRES_NEW`).
- The sequence lookup queries the sequence repository using a pessimistic write lock (`LockModeType.PESSIMISTIC_WRITE`), ensuring concurrent transactions serialize during sequence counter increments.
- Payment confirmation verifies the target payment record before mutating state. If the payment is already in `COMPLETADO` status, the request is rejected with a `400 Bad Request` error without incrementing the fiscal sequence.
- Unique constraints are enforced on the combination of `(serie, numero)` across database entities.

### 4. Authentication, Error Masking & Security Baselines (Wave 1)
- Password recovery returns a uniform generic confirmation message regardless of whether the email was found. Leaking the reset token and URL in HTTP responses is disabled by default and restricted to explicitly configured test/dev environments via a dedicated application property.
- Customer registration enforces an alphanumeric username pattern (`^[a-zA-Z0-9_.-]+$`) to prevent path traversal in notification file generation.
- The JWT utility verifies that the configured secret key provides sufficient entropy and throws an application startup error if an insecure or default key is detected outside the test profile.
- The global exception handler logs unhandled exceptions internally and returns a sanitized generic message (`"Error interno del servidor"`) to external callers.

### 5. Scheduling Concurrency & Kardex Traceability (Wave 2)
- Appointment scheduling and rescheduling validate that the requested start timestamp is not in the past relative to the current system clock.
- Veterinarian availability validation checks overlapping intervals and serializes reservation to prevent concurrent double-booking.
- Applying a vaccine decrements medicine stock from the available warehouse and records a corresponding Kardex stock movement with the canonical type `VACUNA`.
- Client deletion verifies whether the client entity is associated with existing pets, consultations, appointments, or sales. If historical records exist, hard deletion is rejected with a `400 Bad Request` error to preserve fiscal and clinical history.

### 6. Scalable Pagination, Reporting & Frontend Routing (Wave 3)
- Paginated repository methods replace Java stream slicing with Spring Data `Pageable` parameters, executing SQL `LIMIT` and `OFFSET` queries.
- Dashboard analytics queries execute SQL-level aggregations (`SUM`, `COUNT`, `GROUP BY`) bounded by date ranges.
- The upcoming appointments dashboard widget queries only active appointments whose scheduled time is greater than or equal to the current timestamp.
- Product auto-classification is exposed as an atomic backend endpoint that classifies products and creates required taxonomies within a single database transaction.
- Client-side routing inspects user roles and automatically redirects `Cliente` users attempting to access staff routes to `/portal`, and staff users accessing `/portal` to `/dashboard`.
- The H2 database console is restricted to the development profile, and rate-limiting IP extraction uses verified remote addresses.

## Testing Decisions

### What Makes a Good Test
- Tests must execute against the highest possible architectural seam (the HTTP controller and security filter chain) rather than testing isolated internal class methods.
- Tests must verify observable behavioral outcomes: HTTP status codes, JSON payload contracts, database state persistence, transaction rollbacks, and idempotency guarantees.
- Tests must never mock core domain services or JPA repositories; real Spring Boot test contexts with embedded database persistence guarantee realistic verification.

### Modules Tested
1. **Financial & Sales Module**: Price override rejection for clients, positive unit price validation for staff, refund ceiling enforcement, and negative stock adjustment rejection.
2. **Payment & Receipt Sequencing**: Idempotent payment confirmation, sequence uniqueness under parallel execution, and Boleta/Factura sequence continuity.
3. **Authentication & Security**: Unauthenticated error masking, secure password recovery responses, username path traversal rejection, and JWT signature verification.
4. **Scheduling & Clinical Operations**: Past date rejection, double-booking prevention, vaccine Kardex movement recording, and client deletion protection.
5. **Pagination & Reporting**: Database-bounded pagination and aggregation query correctness.
6. **Frontend Verification**: Production build compilation (`npm run build`) and Oxlint static analysis (`npm run lint`).

### Prior Art
- Existing integration test classes in `Veterinaria/src/test/java/com/tecsolutions/Veterinaria/`:
  - `VentasAndDevolucionesIntegrationTests.java` (POS transactions, returns, and credit note redemption).
  - `ConfiguracionCitasAndPagosIntegrationTests.java` (Appointment scheduling and payment workflows).
  - `AuthAndSecurityIntegrationTests.java` (Authentication filter and permission enforcement).
  - `InventarioAndIngresosIntegrationTests.java` (Stock movements and warehouse transitions).

## Out of Scope

- Integrating physical thermal receipt printers or external fiscal hardware.
- Real third-party payment gateway integrations (Yape/Plin integrations remain simulated).
- Multi-tenancy across separate veterinary clinics (single-clinic architecture).
- Replacing the H2 dev/test database with an external database for local developer machines.

## Further Notes

- All changes maintain strict wire compatibility with the existing React frontend: `snake_case` JSON properties, Spanish enum values, and standard `{ "detail": "<message>" }` error contracts.
- Changes align with ADR-0001 (FastAPI wire compatibility) and ADR-0002 (Pessimistic receipt sequencing and payment idempotency).
