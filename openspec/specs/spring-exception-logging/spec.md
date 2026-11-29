# spring-exception-logging Specification

## Purpose

Define how generated Spring services classify, structure, and log exceptions handled at the HTTP boundary while keeping server diagnostics separate from client error responses.

## Requirements

### Requirement: HTTP-boundary exception logs use structured objects

JSON exception events SHALL contain a nested `http` object with `method`, `path`, and `status`, and a nested `diagnostics` object. The event SHALL record the selected client body as `diagnostics.response` when the handler can return one.

#### Scenario: Application 5xx separates public and internal diagnostics
- **WHEN** a handled application exception maps to a 5xx
- **THEN** `diagnostics.response` matches the generic client body, including its timestamp and empty details, and `diagnostics.application` contains the original application code, message, and details array

#### Scenario: Routine rejection records the selected body
- **WHEN** an application or MVC 4xx produces an error body
- **THEN** `diagnostics.response` contains that body as an object with a details array and `diagnostics.application` is omitted

#### Scenario: Response already committed
- **WHEN** a committed response prevents the handler from returning an error body
- **THEN** the event omits `diagnostics.response`

### Requirement: Exception summaries identify the reason

Handled exception messages SHALL use `Handled exception: <reason>`, with the application error message or HTTP reason. Unhandled messages SHALL use `Unhandled exception: <exception type>`. A wrapped application 4xx SHALL record only the cause type in `diagnostics.cause`.

#### Scenario: Wrapped 4xx avoids raw cause text
- **WHEN** an application 4xx wraps an exception containing a raw message
- **THEN** the event records its cause type but does not include its raw message as cause text or attach its stack trace

### Requirement: Log severity follows HTTP status classification

Generated Spring exception handling SHALL log HTTP 400 and HTTP 404 exceptions at `DEBUG`, all other HTTP 4xx exceptions at `WARN`, and all HTTP 5xx and unhandled exceptions at `ERROR`, consistently across application exceptions, MVC framework exceptions, and unhandled exceptions.

#### Scenario: Routine 400 and 404 errors log at DEBUG
- **WHEN** an application error or MVC validation/routing error produces HTTP 400 or HTTP 404
- **THEN** the exception handler logs the event at `DEBUG` level

#### Scenario: Other 4xx client errors log at WARN
- **WHEN** an application error or MVC error produces a 4xx status other than 400 or 404 (such as 401, 403, or 405)
- **THEN** the exception handler logs the event at `WARN` level

#### Scenario: 5xx and unhandled errors log at ERROR
- **WHEN** an application error has a 5xx status, an MVC error has a 5xx status, or an unhandled exception escapes a controller
- **THEN** the exception handler logs the event at `ERROR` level

### Requirement: Stack traces are logged for 5xx errors and omitted for 4xx errors

Generated Spring exception handling SHALL attach the thrown exception and its stack trace to every `5xx` and unhandled exception log event (even when the exception has no nested cause) and SHALL omit stack traces from all `4xx` exception log events.

#### Scenario: Handled 5xx application error without a cause logs a stack trace
- **WHEN** application code throws a 5xx application error with details and no nested cause
- **THEN** the handler logs at `ERROR` with `diagnostics.application.details`, `diagnostics.origin`, and the full stack trace of the application error, while returning a generic 500 response with empty details to the client

#### Scenario: Unhandled exception logs a stack trace and exception type
- **WHEN** an unexpected non-application exception escapes a controller
- **THEN** the handler logs at `ERROR` with the exception type in the message, `diagnostics.origin`, and the full stack trace, while returning a generic 500 response with empty details to the client

#### Scenario: Handled 4xx application error with a nested cause omits the stack trace
- **WHEN** application code throws a 4xx application error wrapping an underlying cause
- **THEN** the handler logs at the status-appropriate level (`DEBUG` for 400/404, `WARN` for other 4xx) with `diagnostics.cause` and `diagnostics.origin` and without a stack trace, while returning the defined 4xx response without the underlying cause to the client

### Requirement: Server logs include full call-site origin without exposing it to clients

Generated Spring exception handling SHALL record the full selected stack frame in `diagnostics.origin` (for example, `app.pet.PetService.find(PetService.java:42)`) for application exceptions and unhandled exceptions—skipping generated exception and validation helper frames—and SHALL NEVER include `diagnostics.origin` in any HTTP error response body.

#### Scenario: Helper-constructed application error reports the caller as origin
- **WHEN** a service throws an application error created via an exception or validation helper
- **THEN** the log event's `diagnostics.origin` identifies the calling service class, method, and line number rather than the helper class, and the client response body contains no origin information

#### Scenario: Unhandled exception thrown in a library prefers the first application frame
- **WHEN** an unhandled exception originates inside a third-party library invoked by application code
- **THEN** `diagnostics.origin` identifies the first stack frame within the generated application's base package (falling back to the first non-helper frame if none exists), and the client response body contains no origin information

#### Scenario: MVC framework 4xx errors omit origin
- **WHEN** Spring MVC rejects a request before invoking a service (such as invalid JSON, bean validation failure, or unsupported HTTP method)
- **THEN** the handler logs the event with the `http` object and `diagnostics.response` containing any response details without an `diagnostics.origin` field

### Requirement: Exception helper preserves cause for boundary logging without leaking raw messages

Generated exception-wrapping helpers SHALL retain caught non-application exceptions as the `AppException` cause without copying the caught exception's message into public `details`, SHALL support attaching an explicit caller-supplied detail string, and SHALL delegate logging to the HTTP exception handler to avoid duplicate log entries.

#### Scenario: Wrapped unexpected exception keeps cause out of public details
- **WHEN** application code wraps a failing operation with the exception helper using a 4xx or 5xx error code and no explicit detail
- **THEN** the thrown `AppException` has empty `details` and retains the original exception as its cause, and the helper emits no log entry of its own

#### Scenario: Wrapped operation or guard carries an explicit detail
- **WHEN** application code invokes the exception helper's `request` or `isTrue` overload with an error code and an explicit detail message and the operation fails
- **THEN** the thrown `AppException` carries that explicit detail (and the original exception as cause for `request`) so boundary logging records it and 4xx responses return it without leaking raw internal exception messages
