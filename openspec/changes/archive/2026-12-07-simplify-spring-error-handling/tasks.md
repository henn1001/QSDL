# Tasks

## 1. Shared Spring scaffold

- [x] 1.1 Separate exception metadata from the response record, remove catalog conversions, and construct the MVC response in the advice. The focused Spring generator test checks both backends for the retained utility and record builder, DTO-free exception, and advice construction.
- [x] 1.2 Give duplicate-addition and missing-attachment errors dedicated codes without changing HTTP 400. Pet Store web tests assert the codes and details selected by the relationship helpers and exercise the duplicate-addition code in an HTTP response.

## 2. Pet Store examples

- [x] 2.1 Regenerate the Hibernate and web modules and adapt service tests and media overlays to the exception metadata API. The tracked diff preserves the bundled OpenAPI files; `ErrorResponseTest` covers detail copying and cause retention and compares the logged selected response with the HTTP response.
