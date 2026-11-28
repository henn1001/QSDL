# Proposal

## Why

The Spring generator mixes its Hibernate implementation with shared web scaffolding, so adding another backend would spread selection logic across model building, imports, and templates. Selecting `NO` already omits entities and repositories but still generates parts of the Hibernate and database setup.

## What Changes

- Isolate persistence generation behind one Spring generator selection point. Keep `HIBERNATE` as the default and preserve its generated contract and behavior.
- **BREAKING (generated `NO` output only):** Generate a Spring application that builds and starts without a database. Stop bundling the persistence stack, database profiles, PostgreSQL Compose service, and Flyway migrations in this mode. Keep the web scaffold and service stubs.
- Keep `use_auditing` as a public option. Hibernate uses it for Envers revision history; `NO` accepts it without emitting auditing support.
- Do not add jOOQ, change the DSL, or modify the hand-maintained PetStore prototype.

## Capabilities

### New Capabilities

- `spring-persistence-backends`: Spring generator persistence selection, Hibernate and auditing behavior, and database-free generation.

### Modified Capabilities

None.

## Impact

Affects Spring generator models, import resolution, templates, tests, and documentation. Projects using `NO` that relied on incidental database dependencies or bundled SQL must supply their own persistence setup or obtain SQL through the standalone PostgreSQL generator. Standalone PostgreSQL generation is unchanged.
