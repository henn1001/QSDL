# Tasks

## 1. Resolve operation response codes in the DSL

- [x] 1.1 Register the core `@status` directive and typed accessor. Add directive and standalone validation coverage for integer boundaries, unregistered codes, and malformed, quoted, and out-of-range values; verify errors point to the directive.
- [x] 1.2 Attach synthetic defaults during custom operation completion and CRUD generation. Verify source versus synthetic provenance and the status for each operation kind, including nested create and relationship mutations. Document the directive and defaults in `docs/core/directives.md` and `docs/core/rules.md`; check the examples against DSL validation.

## 2. Render OpenAPI responses

- [x] 2.1 Render the resolved status and description in OpenAPI. Update existing exact-code assertions for generated operations and add generator coverage for a custom non-2xx code, response headers, preservation of a typed `204` or `205` response, and the unchanged default error entry. Run the focused OpenAPI tests.
- [x] 2.2 Update the OpenAPI guide and the matching custom-operation example to demonstrate `@status`. Regenerate and review OpenAPI output for the custom-operation and object API examples, including generated create and delete.

## 3. Render Spring responses

- [x] 3.1 Apply the resolved status in generated Spring controller success branches and leave unimplemented stubs at `501`. Add focused Spring generator coverage for body-bearing and bodyless branches and unchanged custom stubs; run the affected tests.
- [x] 3.2 Document the generated defaults and custom stub behavior in the Spring guide. Regenerate and review the matching Spring API examples.

## 4. Verify cross-generator behavior

- [x] 4.1 Run Ruff and the default pytest suite. Run only the affected Spring integration selections, using the one-to-many and complex entity graph cases to cover generated CRUD and relationship operations. Check that the generated OpenAPI and Spring responses agree on status and body behavior.
