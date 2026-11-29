# Proposal

## Why

OpenAPI documents every operation at `200`, and generated Spring CRUD handlers return `200` whether they create a resource, return an updated representation, or complete without content. Custom operations need a way to declare a different response code without changing their response schema.

## What Changes

- Add the core operation directive `@status(<integer>)` for one declared response code in `100–599`. Do not restrict the code by registry, HTTP method, or response type.
- Use the declared code for the OpenAPI response, preserving its schema and headers and the separate default error response. Custom operations without the directive keep `200`; unimplemented Spring stubs keep `501`.
- **BREAKING**: Generated create operations use `201`; generated delete and relationship add/remove operations use `204`. Reads, lists, and updates retain `200`. OpenAPI and generated Spring handlers use the same defaults and retain existing response body shapes.

## Capabilities

### New Capabilities

- `operation-responses`: Declared operation response codes, generated defaults, and their use in OpenAPI and Spring.

### Modified Capabilities

## Impact

The QSDL directive and operation-completion code, OpenAPI and Spring generators, tests with exact status assertions, and language and generator documentation are affected. Consumers checking for `200` on affected generated endpoints must update their expectations.
