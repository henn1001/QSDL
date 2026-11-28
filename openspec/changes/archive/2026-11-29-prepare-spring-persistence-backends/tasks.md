# Tasks

## 1. Isolate Hibernate generation

- [x] 1.1 Capture baseline Hibernate artifact output for a representative CRUD/filter schema and `examples/03-relations/11-composition-aggregation/schema.qsdl`; cover the default and explicit `HIBERNATE` selections, auditing, and a configured ID or package mapping. Verify default and explicit selection produce equivalent output.
- [x] 1.2 Add the internal backend selection point. Move Hibernate model enrichment, imports, and persistence artifact selection out of the shared generation path. Verify that focused Spring generator tests pass and Hibernate artifact paths and contents match the baseline apart from reviewed non-functional differences.
- [x] 1.3 Extract backend contributions for service and mapper templates, project configuration, and bundled SQL. Keep Hibernate transaction and Envers wiring local to Hibernate. Verify that generated profiles, dependencies, and migrations match the baseline and that toggling auditing controls Envers without changing timestamp handling. Correct the auditing description in the Spring generator docs.

## 2. Make NO database-free

- [x] 2.1 Limit the no-persistence backend to service stubs and shared web artifacts. Omit persistence source, tests, build dependencies and processors, database profiles, Compose database service, and bundled SQL. Verify these omissions and retained API, DTO, mapper, and OpenAPI output with focused generation tests for both auditing values. Verify that config validation still rejects `JOOQ`.
- [x] 2.2 Align generated README and development tooling with the selected backend. Update the Spring generator docs to describe `NO`, its auditing behavior, clean regeneration, and standalone SQL generation. Verify generated `NO` instructions and scripts do not select a database profile or require a database service.

## 3. Verify generated projects

- [x] 3.1 Generate `NO` into a clean directory, inspect its effective Maven dependencies and processors, run its tests, and smoke-start it without a database. Confirm the application starts and its bundled OpenAPI is available.
- [x] 3.2 Run focused Python checks and scoped Spring integration tests for affected CRUD, filters, and composition/aggregation. Regenerate and review the representative Hibernate output in isolation, including its migration and OpenAPI artifacts. Confirm the hand-maintained PetStore example is unchanged.
