# Design

## Context

Both Spring backends emit the same error types and advice. Hibernate services and the Pet media overlay use `AppExceptionUtil`; the bundled OpenAPI describes `AppError` independently of the Java record.

## Goals / Non-Goals

**Goals:** Separate exception metadata from the wire response and construct each MVC response only once.

**Non-Goals:** Remove the shared utility or DTO construction APIs, introduce a new exception hierarchy, or change the DSL, persistence, or Boot servlet fallback.

## Decisions

1. **Keep the catalog, exception, and wire record separate.** `ErrorCode` stores code, message, and a non-null status, without DTO conversions. `AppException` exposes `code()` and `details()`; its overloads delegate to the constructor accepting a code, details list, and cause. Null details become an empty list and supplied lists are copied. The cause remains separate from public details.
2. **Keep the shared exception helpers.** Generated Hibernate services and overlays retain their lookup, relationship, and guard helpers. The relationship helpers use `ENTITY_ALREADY_ADDED` and `ENTITY_NOT_ATTACHED` instead of `BAD_REQUEST` while keeping HTTP 400 and their deliberate details. See the structured logging design for wrapper behavior.
3. **Construct the MVC response at the boundary.** The advice uses the existing `AppError` builder to set the code, message, status, request path, response-time timestamp, and public details. A single selected response supplies both the HTTP body and the structured log projection. The record retains its convenience constructors and normalizes and copies its details list. The sanitization spec controls which fields are public.

## Migration Plan

Regenerate both Pet Store modules and preserve hand-maintained overlays. Migrate Java callers of `getAppError()` to the exception metadata accessors and remove calls to `ErrorCode.toAppError(...)`. Clients that rely on relationship error bodies should recognize codes `1001` and `1002`; the HTTP status remains 400. No database migration is needed.
