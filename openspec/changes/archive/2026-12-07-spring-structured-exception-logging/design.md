# Design

## Context

See `proposal.md` for motivation and scope. Generated Spring applications already target Spring Boot 4.2 with SLF4J 2 and configure `%kvp` in `application.yaml` console/file patterns alongside commented ECS structured logging (`logging.structured.format.console: ecs`). The generated handler already uses fluent SLF4J events with flat fields.

## Goals / Non-Goals

**Goals:**
- Route all HTTP-boundary exception logging through SLF4J 2's fluent `LoggingEventBuilder` so every event produces consistent `%kvp` console output and nested JSON objects.
- Unify level selection (`400`/`404` -> `DEBUG`, other `4xx` -> `WARN`, `5xx`/unhandled -> `ERROR`) and stacktrace attachment (`5xx` always, `4xx` never) in `GlobalExceptionHandler`.
- Resolve the full application call-site frame for `AppException` and unhandled exceptions without leaking it into `AppError`.
- Keep changes self-contained in `GlobalExceptionHandler.j2`, `AppExceptionUtil.j2`, `src/qsdl/generators/spring/imports/shared.py`, regenerated examples, and tests.

**Non-Goals:**
- Changing `AppError` JSON structure, `ErrorCode`, or `AppException` signatures.
- Logging inside `AppExceptionUtil` (logging stays centralized at the HTTP boundary to prevent duplicate logs).
- Adding request/trace ID propagation or MDC filters (correlation IDs are out of scope).
- Changing lifecycle logging in `WorkLoopOrchestrator.j2`.

## Decisions

### 1. SLF4J 2 Fluent API (`LoggingEventBuilder`) with a shared level selector

Use a private helper `logFor(HttpStatusCode status)` in `GlobalExceptionHandler` returning a `LoggingEventBuilder`:
- `status.is5xxServerError()` -> `log.atError()`
- `status.value() == 400 || status.value() == 404` -> `log.atDebug()`
- otherwise -> `log.atWarn()`

### 2. Event content and encoding

Use SLF4J key-values for nested `http` and `diagnostics` objects rather than literal dotted keys or pre-serialized JSON. Verify the configured JSON encoder preserves nested objects and arrays; accepting an object in SLF4J does not guarantee that it renders as JSON. Reserve ECS `error` for the formatter’s throwable fields. Plain-text output need not mirror the JSON layout.

Reuse the selected `AppError` instance for the HTTP body and `diagnostics.response`, including the timestamp. Omit that field when a committed response prevents returning the body. On handled application 5xx, project the original code, message, and details into `diagnostics.application` rather than constructing a second response object. On application 4xx, the response already carries those diagnostics.

### 3. Origin at the HTTP boundary

Keep frame selection private to `GlobalExceptionHandler`; neither the exception nor its helpers need to know how it is logged. For application and unhandled exceptions, prefer the first frame in the generated application package after excluding `AppExceptionUtil` and `Validator`. Fall back to the first non-excluded frame, or omit the field if none exists. Use `StackTraceElement.toString()` for the full frame instead of custom formatting. Using only the top frame would point at helpers or library internals.

### 4. Summary and throwable

Use `Handled exception: <application message or HTTP reason>` or `Unhandled exception: <exception type>` instead of generic status-category messages. Record only the cause type for wrapped application 4xx. Attach the original throwable for 5xx and unhandled errors only. Application 5xx and unhandled exceptions select the generic 500 body; MVC 5xx retain the framework status and headers.

### 5. `AppExceptionUtil` cause-only wrapping and explicit detail overloads

Update `AppExceptionUtil.j2`:
- Change `request(ThrowingSupplier<T>, ErrorCode)` to delegate without a public detail. The shared wrapper rethrows existing `AppException` instances unchanged; otherwise it calls `new AppException(code, detail, e)` with the caller-supplied detail (or `null`), never the cause message.
- Add explicit-detail overloads:
  - `request(ThrowingSupplier<T> operation, ErrorCode code, String detail)`
  - `request(ThrowingConsumer<Void> operation, ErrorCode code, String detail)`
  - `isTrue(boolean expression, ErrorCode error, String detail)`
- Keep `AppExceptionUtil` free of `log.*` calls so every failure is logged exactly once at `GlobalExceptionHandler` with full HTTP context and resolved `diagnostics.origin`.

*Alternative considered:* Logging caught exceptions inside `AppExceptionUtil.request(...)`. Rejected because it produces duplicate log lines (once in the helper without HTTP method/path/status, and again in `GlobalExceptionHandler`).

## Risks / Trade-offs

- **400/404 logs hidden at default `INFO` level** -> Intentional for production noise reduction; developers or operators who want 400/404 visibility can enable `DEBUG` for `GlobalExceptionHandler` (at runtime via Actuator `/actuator/loggers` or in `application.yaml`). Tests verifying 400/404 logs must enable `DEBUG` for `GlobalExceptionHandler` (e.g., via `@SpringBootTest` properties or logger config).
- **Sensitive 5xx logs** → The attached throwable can include raw messages despite the safe summary; treat these logs as sensitive.
