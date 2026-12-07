# spring-error-responses Specification

## Purpose

Define which error information generated Spring APIs expose to clients and which diagnostics stay on the server, regardless of persistence backend.

## Requirements

### Requirement: Unexpected application failures return a generic response

Generated Spring MVC exception handling SHALL return HTTP 500 with the defined `INTERNAL_SERVER_ERROR` code and message and empty `details` for unexpected application exceptions and application errors with a 5xx status. The handler SHALL log the exception and any retained cause server-side instead of exposing them in the response.

#### Scenario: An unexpected exception reaches the MVC handler
- **WHEN** a controller or its service throws an unexpected runtime exception with an internal diagnostic message
- **THEN** the API returns the generic 500 response without the diagnostic message, exception type, cause, or stack trace

#### Scenario: An application exception carries server error details
- **WHEN** an application exception with a 5xx status carries details or an internal cause
- **THEN** the API returns the same generic 500 response without those details or cause

### Requirement: Defined business errors retain their public contract

Generated Spring APIs SHALL return the defined code, status, message, and deliberately public details for expected application errors. Generated exception helpers SHALL NOT turn a caught exception's diagnostic text into public details.

#### Scenario: A resource is not found
- **WHEN** application code raises a defined entity-not-found error with a public detail
- **THEN** the response retains that error's code, 404 status, defined message, and public detail

#### Scenario: A helper maps an unexpected cause to a defined client error
- **WHEN** a generated exception helper maps a caught exception to a defined 4xx error
- **THEN** the response uses the defined status, code, and message without the caught exception's diagnostic text

### Requirement: Request validation returns safe client feedback

Generated Spring APIs SHALL keep public field-level constraint feedback for normal input validation. They SHALL return controlled feedback for malformed or unbindable request bodies without exposing parser diagnostics, raw binding errors, or rejected values. Controlled format feedback may identify the affected field and list allowed enum values.

#### Scenario: A required field fails a bean constraint
- **WHEN** a well-formed request body fails a required-field constraint
- **THEN** the API returns HTTP 400 with a public field name and constraint message

#### Scenario: A request body contains a value of the wrong format
- **WHEN** deserialization rejects a submitted value
- **THEN** the API returns HTTP 400 with controlled feedback that does not repeat the rejected value or expose parser diagnostics

### Requirement: Framework errors retain HTTP semantics

Generated Spring MVC exception handling SHALL preserve framework-selected HTTP statuses and headers while omitting internal diagnostics from the response body.

#### Scenario: A route does not support the request method
- **WHEN** a client sends a method the route does not support
- **THEN** the response is HTTP 405 with Spring's Allow header and no raw exception diagnostics

#### Scenario: Spring selects a server error status
- **WHEN** Spring MVC handles a framework exception with a 5xx status
- **THEN** the response preserves Spring’s status and headers and uses a sanitized body instead of the framework’s exception details

### Requirement: The servlet error fallback suppresses diagnostics by default

Generated Spring applications SHALL configure the default Boot error fallback to omit exception types, exception messages, stack traces, and binding errors.

#### Scenario: A servlet error reaches the fallback outside controller advice
- **WHEN** a failure reaches Boot's error fallback with generated defaults and no deployment overrides
- **THEN** the fallback response does not expose exception types, exception messages, stack traces, or binding errors, even if the request asks for them
