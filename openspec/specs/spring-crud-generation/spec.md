# spring-crud-generation Specification

## Purpose

Define how Spring generates working CRUD scaffolds for selected HTTP operations without exposing service dependencies as endpoints.

## Requirements

### Requirement: Generated merge PATCH does not require an HTTP GET

When `@generate` selects `UPDATE` without `GET`, the Spring generator SHALL produce a compilable merge PATCH scaffold without adding the generated item GET to the controller, Java API interface, or bundled OpenAPI.

#### Scenario: Hibernate UPDATE only
- **WHEN** a Hibernate scaffold is generated for an object with `@generate("UPDATE")` and PATCH is sent to an existing item
- **THEN** the scaffold compiles and applies the merge patch to the item's current state, preserving omitted writable fields
- **AND** no generated item GET is exposed or documented

#### Scenario: Parent-scoped UPDATE only
- **WHEN** a generated merge PATCH targets a composed child under a parent to which it does not belong
- **THEN** the read rejects the target as not found rather than using the child ID alone

#### Scenario: Database-free UPDATE only
- **WHEN** a scaffold is generated with `database=NO` for an object with `@generate("UPDATE")`
- **THEN** it compiles with service stubs and no generated item GET endpoint

#### Scenario: GET and UPDATE selected together
- **WHEN** an object selects both `GET` and `UPDATE`
- **THEN** the scaffold compiles with both endpoints and their existing signatures
