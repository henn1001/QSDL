# Spec Delta

## ADDED Requirements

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
