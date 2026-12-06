# Proposal

## Why

When Pet and Dog share a Spring controller, QSDL puts Dog's generated CRUD methods in `PetService`. The Hibernate scaffold then tries to map a `DogRequest` with `PetMapper` and cannot compile.

## What Changes

- Let `@spring-controller` group generated endpoints without merging their services. A shared `PetController` delegates Pet operations to `PetService` and Dog operations to `DogService`.
- Keep each service in the package resolved from its original API declaration, including API-level package overrides. Preserve HTTP routes, signatures, and bundled OpenAPI.
- Keep PATCH reads and generated tests aligned with the service that owns each operation in both Hibernate and database-free scaffolds.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `spring-crud-generation`: Generated CRUD operations retain their domain object's service when they share a controller with other objects.

## Impact

Spring generator operation grouping, artifact planning, imports, templates, and regression coverage. In previously broken shared-controller scaffolds, Dog methods move from `PetService` to `DogService`. No DSL syntax or dependency changes.
