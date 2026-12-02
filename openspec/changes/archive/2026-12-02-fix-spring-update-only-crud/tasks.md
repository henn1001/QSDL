# Tasks

## 1. Spring generation

- [x] 1.1 Resolve generated PATCH read dependencies after controller grouping, then emit missing reads only in the service. Update the controller and generated controller test to use the resolved method. Add focused generator tests that assert UPDATE-only emits the service read but no item GET in the controller, Java API, or bundled OpenAPI, for both backends. Verify `GET` plus `UPDATE` reuses one getter with its existing signature, and a custom PATCH does not gain a read dependency.
- [x] 1.2 Add scoped generated-project coverage for UPDATE-only: run a Hibernate PATCH against an existing item and verify an omitted writable field is preserved; verify a composed child cannot be patched through the wrong parent. Generate the same UPDATE-only scaffold with `database=NO` and verify the Java sources and generated tests compile without a persistence stack.

## 2. Validation

- [x] 2.1 Run format and lint checks and the focused Spring generator tests. Run only the affected integration-marked cases with Maven. Regenerate `examples/04-apis/15-object-api-generation/schema.qsdl` into a clean output directory and review that its selected CREATE and custom PATCH contract remains unchanged.
