# Proposal

## Why

Migrate PetStore to jOOQ to assess how much repository code jOOQ can generate and how much relation and query logic the application still needs to own. This prototype informs a possible future generator change without committing to one.

## What Changes

- Replace JPA and QueryDSL in the checked-in Java service under `examples/00-pet-store/`, preserving its HTTP and persistence behavior.
- Provide a repeatable local build workflow for generating typed jOOQ bindings from Flyway-migrated PostgreSQL. Evaluate generated DAOs for simple CRUD.
- Leave QSDL generation logic, the DSL, and other examples unchanged. Maintain the migrated Java service in place rather than regenerating it with QSDL.

## Capabilities

### New Capabilities

- `spring-jooq-persistence`: PetStore persistence on PostgreSQL using jOOQ, with repeatable schema binding generation.

### Modified Capabilities

None.

## Impact

PetStore's persistence code, build, configuration, tests, and documentation change. PostgreSQL replaces H2 for the example's runtime and persistence tests. Existing database upgrades are out of scope.
