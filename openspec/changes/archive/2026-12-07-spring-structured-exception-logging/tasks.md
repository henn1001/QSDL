# Tasks

## 1. Exception Helper (`AppExceptionUtil`)

- [x] 1.1 Update `src/qsdl/generators/spring/template/src/main/java/exception/AppExceptionUtil.j2` to preserve existing `AppException` instances and wrap other exceptions with `new AppException(code, detail, e)` using only explicit public detail and add `request(ThrowingSupplier<T>, ErrorCode, String)`, `request(ThrowingConsumer<Void>, ErrorCode, String)`, and `isTrue(boolean, ErrorCode, String)` overloads; verify rendered output in `tests/functional/generators/spring/test_specifics.py` contains the new overloads and does not pass `e.getMessage()` into `AppException`.

## 2. Structured Boundary Logging

- [x] 2.1 Update `GlobalExceptionHandler.j2` and its imports to emit the event defined in the spec, reusing the selected response body and simplifying origin formatting. Cover the generated handler and wrapper with assertions in `tests/functional/generators/spring/test_specifics.py`.
- [x] 2.2 Verify the generated structured logging configuration emits nested objects and arrays, not stringified values. Regenerate the web and Hibernate examples and review the generated diff.
- [x] 2.3 Update the web `ErrorResponseTest` to verify emitted JSON, summaries, levels, full-frame origin, type-only 4xx causes, and stack traces only on 5xx. Verify the logged response matches the selected body, committed responses omit it when no body can be returned, and application 5xx diagnostics remain separate from the sanitized response. The committed-response assertion exercises the MVC path.
