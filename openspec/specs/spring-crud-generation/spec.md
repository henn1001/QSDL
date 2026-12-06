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

### Requirement: Shared controllers retain object-owned CRUD services

The Spring generator SHALL route generated CRUD operations grouped by `@spring-controller` through the service of the operation's domain object. The service SHALL retain the package resolved from the object's original API declaration. Controller grouping SHALL NOT change the operation's HTTP contract or bundled OpenAPI.

#### Scenario: Two Hibernate CRUD objects share a controller
- **WHEN** Pet and Dog both generate CREATE and Dog targets `@spring-controller("Pet")`
- **THEN** one Pet API and controller expose both operations, regardless of declaration order
- **AND** the Hibernate scaffold compiles, with `createPet` using `PetService`, `PetMapper`, and `PetRepository`, and `createDog` using `DogService`, `DogMapper`, and `DogRepository`

#### Scenario: Shared controller with an API-level package override
- **WHEN** Dog's API declares its own `@spring-package` or explicit namespace and targets Pet's controller
- **THEN** `DogService` stays in the service package resolved from Dog's API rather than taking the merged controller's package

#### Scenario: Database-free shared controller with UPDATE only
- **WHEN** Dog selects UPDATE without GET, targets Pet's controller, and uses `database=NO`
- **THEN** the scaffold compiles with a `DogService` stub owning both the update and its internal read
- **AND** no Dog item GET is added to the controller, Java API interface, or bundled OpenAPI
