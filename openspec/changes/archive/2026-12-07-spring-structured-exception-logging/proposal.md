# Proposal

## Why

Generated Spring services log HTTP-boundary exceptions with structured fields, but generic messages and flat fields make it harder to distinguish the client response from internal diagnostics.

## What Changes

- Consolidate all HTTP-boundary exception logging in `GlobalExceptionHandler` onto SLF4J 2's fluent API (`addKeyValue` / `setCause`) with nested `http` and `diagnostics` objects in JSON output.
- Apply a unified log-level and stacktrace policy across `AppException`, Spring MVC exceptions, and unhandled exceptions:
  - `400` and `404` -> `DEBUG`, no stacktrace.
  - Other `4xx` -> `WARN`, no stacktrace.
  - `5xx` (handled `AppException`, MVC `5xx`, and unhandled `Exception`) -> `ERROR`, always with full stacktrace (`ex`).
- Log the selected client response separately from the original application code, message, and details on handled application 5xx errors. Include the full application call site for application and unhandled exceptions without exposing it to clients.
- Keep the boundary contract defined by sanitization: application 5xx and unhandled exceptions return the generic 500 with empty details; MVC errors retain Spring’s status and headers with a sanitized body.
- Improve `AppExceptionUtil` to work cleanly with boundary logging and sanitization:
  - Stop copying caught `e.getMessage()` into public `AppException.details` in `AppExceptionUtil.request(...)` (passing no public detail to the cause-bearing constructor), keeping the caught exception as `cause` for server-side logging without leaking internal messages to 4xx clients.
  - Add optional `detail` overloads (`request(..., ErrorCode, String)` and `isTrue(boolean, ErrorCode, String)`) for callers that want to attach explicit context.
  - Keep logging centralized in `GlobalExceptionHandler` (no double-logging inside `AppExceptionUtil`).
- Regenerate Spring examples and update/add automated tests covering the structured logging levels, fields, stacktrace policy, `AppExceptionUtil` behavior, and client response sanitization.

## Capabilities

### New Capabilities
- `spring-exception-logging`: Structured HTTP-boundary exception logging levels, key-value fields, call-site origin resolution, and stacktrace policy for generated Spring services.

### Modified Capabilities
<!-- None; existing durable specs under openspec/specs/ do not define Spring exception logging requirements. -->

## Impact

- **Generator templates & imports**: `src/qsdl/generators/spring/template/src/main/java/exception/GlobalExceptionHandler.j2`, `src/qsdl/generators/spring/template/src/main/java/exception/AppExceptionUtil.j2`, and `src/qsdl/generators/spring/imports/shared.py`.
- **Generated examples**: `examples/00-pet-store/hibernate/` and `examples/00-pet-store/web/` (`GlobalExceptionHandler.java`, `AppExceptionUtil.java`).
- **Tests**: `examples/00-pet-store/web/src/test/java/app/ErrorResponseTest.java` and `tests/functional/generators/spring/test_specifics.py`.
- **Client API / `AppError` schema**: Logging does not change response selection, headers, or the `AppError` JSON shape.
