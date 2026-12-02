# Design

## Context

`ApiClass.operations` projects the completed DSL operations and is merged by `sort_api_controller`. The Java API, controller, service, and generated tests currently consume that list. Bundled OpenAPI is generated from the DSL model. The PATCH controller and its generated test independently derive the read method name from the update method name.

## Goals / Non-Goals

**Goals:** Resolve the PATCH read dependency once and reuse the existing Hibernate read logic and database-free stub rendering. Preserve generated service signatures for schemas that already select GET.

**Non-Goals:** Move merge patch or validation into the service, change transaction boundaries, or change the shared DSL operation list.

## Decisions

1. **Resolve read dependencies in the Spring projection after controller grouping.** For each generated merge PATCH, find a generated single-item GET in the same service for the same object and parent scope. If it is absent, project a service-only read with the same response DTO and ordered path parameters as the PATCH. Derive its name by replacing only the leading `update` prefix with `get`, preserving any scope suffix. Keep service methods separate from endpoint operations; adding a synthetic GET to the DSL model would affect OpenAPI and route validation.
2. **Use the resolved read method in both PATCH call sites.** The controller and generated controller test use the same resolved method rather than independently reconstructing a name. Render the method through the existing GET service branch so Hibernate retains the read-only transaction, parent-scoped lookup, mapping, and not-found handling; `database=NO` emits the ordinary stub. Keep the existing read, merge, validate, and update sequence rather than redesigning PATCH around a new service entry point.

## Risks / Trade-offs

- A list GET or a GET under a different parent could be mistaken for the PATCH dependency. Match on the generated item scope and preserve the PATCH path parameters, including their order and Java ID types.
- A service-only read could leak through a template that renders endpoint operations. Keep the endpoint list unchanged and assert the absence of GET in the Java controller, Java API, and bundled OpenAPI.

## Migration Plan

No schema or database migration. Regenerate affected Spring projects. If GET was selected solely to work around this bug, removing it from `@generate` intentionally removes that HTTP endpoint on regeneration.
