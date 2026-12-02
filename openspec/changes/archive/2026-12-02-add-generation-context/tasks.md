# Tasks

## 1. Context selection and filtering

- [x] 1.1 Resolve and validate context and output roots in `src/qsdl/writer.py`; load only the context's `.qsdl`, match ordered rules against context-relative paths, and keep write reports output-relative. Verify in `tests/unit/test_writer.py` with two sibling outputs, negation, no override, and an output that escapes the context via a symlink.
- [x] 1.2 Thread optional `--context PATH` through `src/qsdl/__main__.py` and `src/qsdl/core.py`. Verify in `tests/unit/test_cli.py` and `tests/unit/test_core.py` that relative contexts use cwd, omitted context uses the chosen output, and invalid containment gives a CLI error. Update `docs/cli.md` with context selection and an ignore-rule migration example; check the example against the CLI tests.

## 2. Shared metadata publication

- [x] 2.1 Record the version in the context `.qsdl` after successful writes. Verify that catch-all ignores still update the version, failed artifact writes leave metadata unchanged, and existing rules retain their order. Document that QSDL does not protect concurrent access.
- [x] 2.2 Keep Spring default seeding when context equals output and `.qsdl` is absent. Verify that a strict descendant output never seeds defaults and retains the shared ignore rules.

## 3. Integration checks

- [x] 3.1 Run format and lint checks and the default non-integration test suite. Exercise OpenAPI generation into separate directories with `--context .`; verify one context `.qsdl`, no output-local `.qsdl` files, and unchanged generated artifacts without ignore rules. Run an isolated Spring smoke test covering initial generation and regeneration with seeded ignores; do not run the full integration suite.
