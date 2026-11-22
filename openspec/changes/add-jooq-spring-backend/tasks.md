# Tasks

## 1. PetStore build and schema bindings

- [ ] 1.1 Configure Spring jOOQ and PostgreSQL in the example. Add and document a repeatable Maven goal or helper that applies the full Flyway chain to disposable PostgreSQL and generates typed bindings. Verify a clean run includes tables and relation bindings without using runtime data.
- [ ] 1.2 Evaluate generated DAOs on simple CRUD and record where they remove code without compromising transaction or version semantics. Verify the chosen approach with a PostgreSQL insert/read/update/delete test.

## 2. In-place repository migration

- [ ] 2.1 Replace PetStore's entity-backed CRUD and filter queries. Verify exact name, status-list matching, cursor continuity, count scope, defaults, null-inclusive writes, and timestamp/JSONB round trips.
- [ ] 2.2 Replace Order/OrderItem persistence. Verify parent isolation, atomic child cleanup at the repository boundary, stale-write rejection, and rollback of a multi-statement service operation.
- [ ] 2.3 Replace Pet/Tag membership persistence. Verify scoped listing, duplicate attach errors, detach, and endpoint deletion without deleting the other endpoint.
- [ ] 2.4 Adapt order placement, status updates, and media operations to jOOQ. Verify the existing order and media HTTP flows and unrelated FK behavior against PostgreSQL.

## 3. Clean build and parity

- [ ] 3.1 Remove obsolete JPA and QueryDSL code, annotation processing, dependencies, and test configuration. Verify a clean compile and dependency tree contain no JPA persistence stack or QueryDSL.
- [ ] 3.2 Document how to maintain PetStore in place and refresh only the jOOQ bindings, including the risk of overwriting Java sources with QSDL regeneration. Verify the documented workflow from a clean checkout.
- [ ] 3.3 Run PetStore's PostgreSQL tests and compare the bundled OpenAPI and HTTP responses with the existing contract, including the pet search 501. Confirm the implementation diff is confined to `examples/00-pet-store/`.
