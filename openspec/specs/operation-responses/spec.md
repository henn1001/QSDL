# operation-responses Specification

## Purpose

Define which HTTP response code QSDL exposes for custom and generated operations and how OpenAPI and Spring use that code.

## Requirements

### Requirement: Custom operation response code

A custom operation SHALL accept the core directive `@status(<integer>)` with an unquoted integer from 100 through 599 inclusive. Standalone validation and generation SHALL reject malformed or out-of-range values at the directive. QSDL SHALL NOT require a registered code or check compatibility with the method or response type.

#### Scenario: Explicit unregistered code
- **WHEN** a custom operation declares `@status(499)`
- **THEN** QSDL accepts it and exposes integer `499` as its declared response code

#### Scenario: Invalid status payload
- **WHEN** a custom operation declares `@status("202")`, `@status(202.5)`, `@status(99)`, or `@status(600)`
- **THEN** QSDL reports a semantic error at the directive

### Requirement: Response code defaults

A custom operation without `@status` SHALL default to `200`. Generated create operations SHALL use `201`; generated delete and relationship add/remove operations SHALL use `204`; generated get, list, and update operations SHALL use `200`. These defaults SHALL apply to root and nested operations wherever the operation kind is generated.

#### Scenario: Custom operations retain their default
- **WHEN** a custom operation returning `Void` omits `@status`
- **THEN** its declared response code is `200`

#### Scenario: Generated POST operations differ by operation kind
- **WHEN** QSDL generates a nested create and a relationship add operation
- **THEN** create uses `201` with the existing resource response and add uses `204` with no body

#### Scenario: Generated update returns the updated resource
- **WHEN** a generated PATCH successfully updates a resource
- **THEN** its response remains `200` with the updated resource

### Requirement: OpenAPI response mapping

OpenAPI SHALL document the resolved code as a quoted response key, attach the operation's existing response schema and headers to that entry, and retain the separate `default` error response. It SHALL NOT emit an additional `200` entry for an operation with another resolved code.

#### Scenario: Explicit status does not rewrite the response schema
- **WHEN** a custom operation with a typed response and declared response headers uses `@status(204)` or `@status(205)`
- **THEN** OpenAPI keeps the schema and headers under that code without rejecting the declaration or adding a `200` entry

#### Scenario: Generated delete has no content
- **WHEN** OpenAPI documents a generated delete
- **THEN** its `204` response has no content schema and the default error response remains present

### Requirement: Spring handler response codes

Successful generated Spring handlers SHALL return the resolved code with their existing response body behavior. Unimplemented Spring API and controller methods SHALL continue to return `501` regardless of the declared code.

#### Scenario: Successful generated create
- **WHEN** a generated Spring create handler succeeds
- **THEN** it returns `201` with the created resource

#### Scenario: Successful generated bodyless mutation
- **WHEN** a generated Spring delete, relationship add, or relationship remove handler succeeds
- **THEN** it returns `204` with no response body

#### Scenario: Custom stub remains unimplemented
- **WHEN** a custom operation declares `@status(202)` and its generated Spring stub is invoked without an implementation
- **THEN** the stub returns `501`
