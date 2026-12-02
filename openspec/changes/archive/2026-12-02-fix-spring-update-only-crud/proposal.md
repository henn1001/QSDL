# Proposal

## Why

`@generate("UPDATE")` emits a Spring PATCH controller that calls a read service method that is absent unless `GET` is also selected. Selecting `GET` as a workaround exposes an HTTP endpoint the schema author did not request.

## What Changes

- Emit the read method required by generated merge PATCH in the Spring service when the matching GET is not selected. Reuse the existing method when GET is selected.
- Keep the service-only method out of the controller's endpoint methods, the Java API interface, and OpenAPI. Leave custom PATCH operations and DSL selection rules unchanged.
- Cover compilation for both Spring persistence modes and verify merge PATCH behavior with Hibernate.

## Capabilities

### New Capabilities

- `spring-crud-generation`: Generate working Spring CRUD scaffolds for selected HTTP operations without exposing service dependencies as additional endpoints.

### Modified Capabilities

## Impact

The Spring operation projection, service and controller templates, and generated tests are affected. Valid HTTP contracts do not change; no dependencies or configuration options are added.
