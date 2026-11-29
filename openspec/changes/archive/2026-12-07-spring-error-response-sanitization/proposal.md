# Proposal

## Why

QSDL-generated Spring applications copy exception messages and class names into API error bodies. A client can receive internal diagnostics from both unexpected failures and routine request errors, even when Spring Boot's fallback error settings suppress those diagnostics.

## What Changes

- Return the defined `INTERNAL_SERVER_ERROR` response without details for unexpected controller failures and application exceptions with a 5xx status. Keep diagnostic causes in server logs.
- Keep defined business errors and safe field-level validation feedback. Do not copy exception messages, rejected values, or parser diagnostics into response details.
- **BREAKING:** Framework-handled MVC errors use Spring's HTTP status and headers instead of being flattened to 400 (for example, 405 with `Allow`). Clients must not depend on diagnostic strings in `details`.
- Explicitly suppress diagnostic attributes on Boot's separate `/error` fallback by default.

## Capabilities

### New Capabilities

- `spring-error-responses`: Public error responses and diagnostic boundaries for generated Spring applications.

### Modified Capabilities

## Impact

Both Hibernate and database-free Spring projects use the shared exception templates and generated application defaults. Regenerate the affected Pet Store examples. The `AppError` JSON shape and persistence behavior stay unchanged. The companion `simplify-spring-error-handling` change replaces `getAppError()` with exception metadata accessors and adds dedicated relationship error codes.
