# Design

## Context

Both persistence backends generate the same exception advice and base application configuration. The advice currently serializes `AppError` directly for `AppException`, constructs other error bodies from exception text, and ignores the status and headers passed to its shared MVC override. Five Hibernate MockMvc audit cases confirmed the current behavior; they did not exercise the servlet fallback.

## Goals / Non-Goals

**Goals:** Enforce the public error policy at the HTTP boundary without changing the existing payload shape or normal application error handling.

**Non-Goals:** The companion changes own Java error API changes and structured log formatting. This change does not replace Boot's fallback response with `AppError`.

## Decisions

1. **Use one generic application 500 response.** Have both the catch-all handler and the 5xx branch of the application exception handler log the throwable and build the response from `ErrorCode.INTERNAL_SERVER_ERROR` without details. Checking only the catch-all would miss failures already wrapped as `AppException`. Read the exception’s code and public details directly, as defined in `simplify-spring-error-handling`.
2. **Preserve causes separately from public details.** Add a cause-bearing construction path for `AppException` that does not derive details from the cause. The generated request helpers pass through existing application exceptions and use the cause-bearing path for new wrappers, including when a caller chooses a 4xx code. Replace exception-message-derived details in the hand-maintained Pet media overlay with controlled public messages and preserve the cause. Invalid input returns 400, a missing stored file returns 404, and other storage I/O failures return the generic 500. Keep explicit business details; the handler cannot infer their provenance from an arbitrary string.
3. **Keep safe validation feedback and Spring's status handling.** Retain public field names and deliberate constraint messages for normal bean validation, but distinguish binding failures and avoid messages that interpolate rejected values. For unreadable bodies, use controlled feedback: a field path and fixed validation text when Jackson supplies a mapping path, optionally with allowed enum names; otherwise use a generic unreadable-body message. Do not echo the rejected value or parser message. For MVC exceptions, use the numeric HTTP status as the response code and the standard reason phrase (or `HTTP Error` for an unknown status). Pass the original headers and sanitized body through Spring's response handling, without invoking default body generation from the exception. Do not copy exception-derived resource descriptions into 404 responses.
4. **Pin Boot fallback defaults separately.** Set `spring.web.error.include-message`, `include-stacktrace`, and `include-binding-errors` to `never` and `include-exception` to `false` under the same prefix in the shared application template. These are Boot 4.2 properties; changing them alone would not affect MVC advice. Keep Boot's existing fallback payload.

## Risks / Trade-offs

- Clients that classified framework errors using HTTP 400 or parsed diagnostic details → use targeted assertions on status, headers, and safe body fields.
- Custom validation messages and explicitly supplied business details are trusted public text → do not pass secrets or exception messages at those call sites; the generator cannot sanitize arbitrary custom application text.
- MockMvc does not verify servlet error dispatch → add an embedded-server smoke test that triggers an error outside controller advice under the generated defaults.
- Deployment overrides can loosen the fallback settings → the guarantee is for generated defaults, not arbitrary application overrides or custom error handlers.

## Migration Plan

Regenerate and review both Pet Store modules (`hibernate/` and `web/`, as named by the Maven reactor) without overwriting hand-maintained overlays. No database or payload schema migration is required. Clients consuming framework errors should use the actual HTTP status and standard headers rather than the previous flattened status or raw details.
