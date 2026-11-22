# Spec Delta

## Purpose

Run the checked-in PetStore Java service on PostgreSQL with jOOQ while preserving its existing API and persistence behavior.

## ADDED Requirements

### Requirement: PetStore persistence without JPA
The PetStore Java service SHALL use jOOQ for persistence without Hibernate, JPA, or QueryDSL persistence dependencies. Its build SHALL NOT require QSDL regeneration.

#### Scenario: Build the checked-in service
- **WHEN** a developer follows the documented workflow from a clean checkout
- **THEN** PetStore builds and runs against PostgreSQL without generating Java application code through QSDL

### Requirement: Typed schema generation
PetStore SHALL provide a reproducible way to generate typed database bindings from its Flyway migrations against a disposable PostgreSQL database without relying on an existing application database.

#### Scenario: Generate bindings from the full migration chain
- **WHEN** the documented build workflow starts from a fresh PostgreSQL database
- **THEN** it applies the migrations and generates bindings for the resulting schema, including relationship tables

### Requirement: Filtered cursor pages
PetStore list operations SHALL apply only declared filters and preserve the existing cursor and optional total-count semantics.

#### Scenario: Filter and paginate pets
- **WHEN** a PetStore client lists pets by exact name and a non-empty list of statuses and requests a count
- **THEN** results match the name and one of the statuses, appear in descending ID order, and the count includes all matches regardless of cursor
- **AND** following the next cursor returns the first omitted row without repeating a returned row

### Requirement: Parent-scoped composition
PetStore composition operations SHALL constrain child reads and writes to the specified parent. When a parent is deleted, its composed children SHALL be removed atomically with it.

#### Scenario: Access a child through another order
- **WHEN** a client requests or mutates an order item under an existing order other than its actual parent
- **THEN** the operation reports not found and leaves the item unchanged

### Requirement: Aggregation links
PetStore aggregation operations SHALL manage relation membership independently of the linked records' lifecycles.

#### Scenario: Attach and detach a tag
- **WHEN** a tag is attached to a pet, attached again, then detached
- **THEN** it appears once in the pet's tag list, the duplicate attach reports the existing already-added error, and detach leaves both records intact

### Requirement: Transactional writes
PetStore writes SHALL participate in Spring transactions and preserve persisted defaults, timestamps, and optimistic version checks for supported models.

#### Scenario: Reject a stale write
- **WHEN** two writes attempt to update the same record from the same version
- **THEN** the stale update does not overwrite the committed update

#### Scenario: Roll back a multi-statement operation
- **WHEN** an application service calls jOOQ-backed repositories in a Spring transaction and the transaction rolls back after a write
- **THEN** none of the transaction's database changes persist

### Requirement: PetStore HTTP compatibility
PetStore SHALL retain its documented routes, request and response shapes, numeric entity identifiers, and custom overlay behavior.

#### Scenario: Exercise application overlays
- **WHEN** a client places an order, changes its status, or uploads, lists, and downloads pet media using existing routes
- **THEN** those operations remain functional with the existing HTTP contract

#### Scenario: Call the unimplemented search
- **WHEN** a client calls the custom pet search route
- **THEN** it still returns HTTP 501
