# Tasks

## 1. Import syntax and source scopes

- [x] 1.1 Extend `src/qsdl/dsl/definition/entity.tx` and the canonical loader to record named selectors and their locations. Add cases to `tests/rules/test_log_import.py` for multiple selectors, missing target declarations, invalid paths, and mixed-form cycles; run the import rules tests.
- [x] 1.2 Apply source-file visibility to textX references and `@headers` lookup in `directive_parser.py`. Test unselected and dependency-only names, diagnostics at the referencing file, builtin fallback, and unchanged whole-file linking. Document named syntax and visibility in the DSL reference and update the import rules in `docs/core/rules.md`.

## 2. Schema assembly and API activation

- [x] 2.1 Replace unconditional merging with declaration selection and a cycle-safe dependency walk. Verify mixed import order, canonical-path deduplication, conflicts across included models, inheritance, and retention through fields and active operations. Assert an unrelated forced declaration is not included.
- [x] 2.2 Gate nested APIs and CRUD on declaration selection, including relationship-derived CRUD, without dropping dependency-only model IDs. Test that selecting a type preserves its nested operations and normal CRUD, while using it only as a model dependency adds no routes. Document the difference with a base-import and a type-import example.
- [x] 2.3 Preserve source declaration diagnostics and root-only metadata validation; run assembled operation checks only on active routes. Test `qsdl validate` and generation against the same invalid selector and against a route collision that appears only once both declarations are selected.

## 3. Cross-target verification

- [x] 3.1 Run focused OpenAPI and Spring generator coverage on a mixed-import fixture. Verify that a WebSocket-style entrypoint keeps the selected order-book shape but omits order routes, and that a whole-file entrypoint still generates those routes. Regenerate and review the matching example output and run affected Spring integration tests in isolation.
- [x] 3.2 Run `uv run ruff format --check`, `uv run ruff check .`, and `uv run pytest` to check the shared DSL and generator behavior. Do not run the full integration suite.
