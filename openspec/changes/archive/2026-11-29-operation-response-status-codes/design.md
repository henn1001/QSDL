# Design

## Context

`model_parser.py` completes custom operations and builds generated CRUD operations from `CrudEnum`. Generated relationship add/remove and create all use POST, but only create returns a resource. The OpenAPI template currently emits a fixed `'200'` entry, and the Spring controller template uses `HttpStatus.OK` for both generated return branches.

## Goals / Non-Goals

**Goals:** Resolve the code once in the DSL, preserve directive provenance, and use that value in both generators where they control the response.

**Non-Goals:** Generate custom handler implementations, add response variants or a `Location` header, or change body and header modeling.

## Decisions

1. **Use a typed core directive, not generator options.** Bind `@status` on operations through the existing integer decoder and a range validator. Expose it through `OperationDirectiveView`. A source directive remains the canonical node; attach a synthetic `200` during custom operation completion only when the directive is absent. This makes the same value and diagnostics available to standalone validation and generation, without a second operation field.
2. **Attach generated codes in the CRUD builder.** Resolve by operation kind, including nested operations, not by HTTP method. This distinguishes POST creates from bodyless POST relationship mutations and keeps PATCH at `200` because it returns the updated representation.
3. **Render the numeric code without enum restrictions.** In OpenAPI, use the code as a quoted key, with a standard reason phrase where available and a generic nonempty description otherwise. Keep the existing schema, header, and default error rendering. In Spring, use the numeric `ResponseEntity` status builder on implemented generated controller branches and preserve the body-bearing and bodyless paths. Keep the API defaults and custom controller stubs at `501`; using the declared code there would make an unimplemented operation report a different outcome.

## Risks / Trade-offs

- **Exact-code checks break after regeneration.** Regenerate the API description and Spring server together and update consumers that expect `200` on create, delete, or relationship mutations. No opt-in or compatibility flag is planned.
- **Author-selected codes can disagree with the wire contract.** QSDL preserves even a typed OpenAPI response at `204` or `205`. Document that authors must use `Void` when they want a bodyless declaration and must implement custom handlers to match the declared contract. Do not silently drop a declared body or add a compatibility check.
