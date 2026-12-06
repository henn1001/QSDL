# Design

## Context

`parse_apis()` merges `ApiClass` instances before resolving service operations. The merged controller retains one API's model and package; artifact planning and templates then use them for all generated operations. The DSL already records the owning object as `operation.domain_object` and the optional relation scope as `operation.domain_parent`.

## Goals / Non-Goals

**Goals:** Represent controller routing and CRUD ownership independently, so a controller can dispatch to multiple model-specific services without duplicating them.

**Non-Goals:** Changing controller package precedence, generating services for custom endpoints, or moving services into model packages when their source APIs specify a different package.

## Decisions

### Plan services before merging controllers

Group generated operations by `domain_object` using the original APIs, and retain each source API's resolved service package. Create one service artifact per group, with that model's mapper and, for Hibernate, its repository and any parent repositories required by existing relation handling. Keep controller and API interface grouping separate. A service per controller would need to mix models and persistence dependencies just because their endpoints share a web class.

```text
Dog API -- @spring-controller("Pet") --> PetController
                                           |-- createPet --> PetService
                                           +-- createDog --> DogService
```

### Resolve service calls and PATCH reads per operation

Bind each generated controller operation to its owning service. Derive controller imports, injected fields, and test mocks from those bindings. Use the owning model's mapper for PATCH. Resolve the PATCH read within that service and the same parent scope; reuse an existing item read or synthesize an internal one. Do not put synthesized reads in the controller's operation list. Render Hibernate service tests from service groups and MVC tests from controller groups.

## Risks / Trade-offs

- **Package regressions:** Looking up service packages after merging can pick the target controller's package. Cover an API-level package override and exercise both declaration orders.
- **PATCH regressions:** Routing only the update call correctly is insufficient; the read, mapper, and mock must target the same model. Exercise shared-controller UPDATE without GET and retain the existing parent-scoped PATCH coverage.

## Migration Plan

Regenerate affected scaffolds and review any handwritten overrides. Code calling a Dog method previously emitted on `PetService` should use `DogService`. HTTP clients and database schemas require no migration.
