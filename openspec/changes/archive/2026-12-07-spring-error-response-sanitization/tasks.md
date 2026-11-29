# Tasks

## 1. Application exceptions

- [x] 1.1 Add a cause-bearing construction path in `AppException.j2` and update `AppExceptionUtil.j2` to preserve causes without copying diagnostic messages and to pass through existing application exceptions. Verify the cause survives wrapping, a null cause message does not break wrapping, and mapped 4xx responses contain no cause text.
- [x] 1.2 Update `GlobalExceptionHandler.j2` so catch-all and application 5xx paths log the throwable and return the same defined, detail-free 500. Add targeted MockMvc coverage for unhandled failures, wrapped failures, and unchanged entity-not-found responses; assert the synthetic diagnostic marker and exception type are absent from the entire body.
- [x] 1.3 Replace exception-derived public details in the Hibernate Pet media overlay. Cover generic 500s for storage failures, 404s for missing stored media, and controlled 400s for invalid input.

## 2. MVC request errors

- [x] 2.1 Return controlled details for unreadable bodies and binding failures while preserving public bean constraint feedback. Verify malformed JSON and invalid format responses omit diagnostics and rejected values, and a required-field failure still names the field.
- [x] 2.2 Preserve MVC-selected status and headers with a sanitized body, including resource lookup errors. Verify unsupported methods return 405 with `Allow`, and missing routes return 404 without exception text.

## 3. Servlet fallback

- [x] 3.1 Pin Boot 4.2 diagnostic inclusion properties in the shared application template. Verify a real HTTP error dispatched from outside controller advice under generated defaults omits `exception`, `message`, `trace`, and `errors`, including when the request asks for them.

## 4. Generated project verification

- [x] 4.1 Regenerate the tracked Pet Store `hibernate/` and `web/` modules and review the diff for sanitized advice and fallback defaults in both, preservation of hand-maintained overlays, and no unrelated output changes.
