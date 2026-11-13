# 06: Native SQL Pagination & Analytical Dashboard Aggregations

**What to build:** Scalable database querying without memory overhead: appointments, products, clients, and pets paginate natively in the database with SQL `LIMIT` and `OFFSET` (`Pageable`), the dashboard upcoming appointments widget returns only real future appointments, and sales/appointment reports execute `GROUP BY` and date-bounded aggregations in SQL rather than loading whole tables into memory.

**Blocked by:** Ticket 05 (Scheduling Concurrency, Kardex Movement Traceability & Safe State Transitions).

**Status:** ready-for-agent

- [ ] Collection endpoints for appointments, products, clients, and pets accept pagination parameters and delegate directly to Spring Data JPA `Pageable` queries with SQL `LIMIT` and `OFFSET`.
- [ ] In-memory stream slicing (`findAll().stream().skip().limit()`) is eliminated across all listing service methods.
- [ ] The upcoming appointments dashboard widget queries only active appointments whose scheduled timestamp is greater than or equal to the current system time.
- [ ] Sales, product, and appointment reporting endpoints execute SQL aggregation queries (`SUM`, `COUNT`, `GROUP BY`) bounded by date ranges.
- [ ] Automated integration tests verify that paginated results and analytical aggregations return accurate counts and records without loading unneeded entities into memory.
