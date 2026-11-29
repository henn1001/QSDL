# Spec Delta

## MODIFIED Requirements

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
