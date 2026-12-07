# spring-persistence-backends Specification

## Purpose

Define which persistence stack the Spring generator emits and what remains available when the application is generated without persistence.

## Requirements

### Requirement: Explicit Spring persistence selection

The Spring generator SHALL accept `HIBERNATE` and `NO` as `database` values and default to `HIBERNATE`. It SHALL NOT accept an unimplemented backend.

#### Scenario: Omit the backend setting
- **WHEN** a caller generates a Spring project with no `database` override
- **THEN** the project is equivalent to one generated with `database=HIBERNATE`

#### Scenario: Request an unavailable backend
- **WHEN** a caller configures `database=JOOQ`
- **THEN** Spring configuration validation rejects the value

### Requirement: Hibernate scaffold compatibility

The Hibernate backend SHALL preserve the generated Java paths and public signatures outside the shared error API. It SHALL preserve the HTTP contract outside the changes defined by the Spring error response requirements and the relationship errors specified below. It SHALL preserve persistence behavior and H2 and PostgreSQL runtime profiles and SHALL continue bundling OpenAPI and PostgreSQL Flyway migrations.

#### Scenario: Generate a persistent domain
- **WHEN** a schema with CRUD, query filters, and composition and aggregation relations is generated with `database=HIBERNATE`
- **THEN** the generated project retains its entities, repositories, service implementations, and persistence tests
- **AND** filtering and paging, parent-scoped child operations, and aggregation membership continue to behave as before

#### Scenario: Regenerate a project with a service that reports an entity lookup error
- **WHEN** an existing Hibernate project is regenerated and its hand-written error call sites are migrated to the shared error API
- **THEN** the entity-not-found error retains its HTTP 404 status, public code, message, and details, and the bundled OpenAPI error schema is unchanged

#### Scenario: A service reports a relationship error
- **WHEN** a generated service reports that an entity was already added or is not attached
- **THEN** the response has HTTP 400 and retains the deliberate public detail
- **AND** the code and message are `1001` and `Entity already added`, or `1002` and `Entity not attached`, respectively

### Requirement: Database-free Spring scaffold

With `database=NO`, the generated project SHALL build and start without a database. It SHALL retain controllers, DTOs, service stubs, DTO-only mappings, and OpenAPI, and omit persistence code and tests, persistence dependencies and annotation processors, datasource and persistence profiles, database services in development tooling, and bundled Flyway migrations.

#### Scenario: Generate and run without persistence
- **WHEN** a schema with generated CRUD is generated into a clean project using `database=NO`
- **THEN** the generated project compiles and starts without a database or database container
- **AND** the web scaffold and bundled OpenAPI remain available without entities, repositories, or database migrations

### Requirement: Hibernate Envers revision history

The Spring generator SHALL default `use_auditing` to false. With Hibernate, enabling the flag SHALL emit Envers revision-history support, independently of entity creation and modification timestamps. With `NO`, the generator SHALL accept the flag without emitting auditing support.

#### Scenario: Enable auditing for Hibernate
- **WHEN** `database=HIBERNATE` and `use_auditing=true`
- **THEN** the project includes the Envers dependency, audited entity annotations, and applicable Envers settings

#### Scenario: Enable auditing without persistence
- **WHEN** `database=NO` and `use_auditing=true`
- **THEN** the project remains database-free and contains no Envers annotations, dependency, or settings
