# Tasks

## 1. Cleanup policy and writer

- [x] 1.1 Add optional declarative cleanup policy metadata to `GeneratedFiles` in `src/qsdl/artifacts.py`. Verify in `tests/unit/test_artifacts.py` that the policy is absent by default and attaching it does not change `paths()`.
- [x] 1.2 Implement opt-in pruning in `src/qsdl/writer.py`. Verify in `tests/unit/test_writer.py` that it preserves ignored current artifacts but removes ignored retired artifacts with a matching header; skips nonmatching files, symlinks and sibling outputs; does nothing by default or after a failed artifact write; and rejects missing policies without output changes.

## 2. Spring policy and header

- [x] 2.1 Declare the `.java` policy in Spring generation, prefix Java artifacts with the new top-level header, and remove the old template headers. Verify with focused tests under `tests/functional/generators/spring/` that main and test Java start with the new block, non-Java files are unchanged, and the legacy header is not in the policy.
- [x] 2.2 Update `docs/generators/spring/README.md` to distinguish Java pruning from manual cleanup of legacy-marked Java and obsolete non-Java outputs. Verify the database-free regeneration guidance no longer says QSDL never deletes files.

## 3. CLI integration

- [x] 3.1 Route `--prune-orphans` from the CLI through `src/qsdl/core.py` to the writer. Verify in `tests/unit/test_cli.py` that Spring prunes a marked stale Java file with the flag and leaves it alone without the flag, and that an unsupported generator fails without modifying output.
- [x] 3.2 Document the option in `docs/cli.md` and verify the published invocation and help match the CLI tests.

## 4. Cross-cutting validation

- [x] 4.1 Run Ruff format/lint and the default pytest suite. Regenerate a representative Spring example from `examples/00-pet-store` and review the Java header changes and unaffected non-Java output.
- [x] 4.2 Run the scoped integration tests in `tests/e2e/c5_relations/test_update_only.py` to verify generated Spring projects still compile and run; do not run the full integration suite.
