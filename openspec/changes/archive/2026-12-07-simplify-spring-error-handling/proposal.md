# Proposal

## Why

Generated Spring exceptions used to build a response record before the request path was known. The advice then rebuilt the record to add the path.

## What Changes

- Build the MVC response once in `GlobalExceptionHandler`, with the request path and a response-time timestamp. Keep the existing JSON fields and bundled OpenAPI schema.
- Keep only the error code, immutable public details, and optional cause on `AppException`. Keep `AppExceptionUtil`, the exception constructor overloads, and the `AppError` record builder and convenience constructors.
- **BREAKING (generated Java):** Replace `AppException.getAppError()` with `code()` and `details()`. Remove `ErrorCode.toAppError(...)`.
- **BREAKING (response code and message):** Entity-already-added and entity-not-attached errors now have dedicated codes and messages. They still return HTTP 400.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `spring-persistence-backends`: Allow changes to the shared Java error API and relationship error codes without changing persistence behavior or the bundled OpenAPI schema.

## Impact

Both generated Spring backends use the shared error types and advice. Java callers that used the removed accessors or conversions must migrate. HTTP clients that match duplicate-addition or missing-attachment errors by body code or message must accept the dedicated values. The sanitization and logging companion changes define the other boundary behavior.
