# Tasks

## 1. Output writer and Spring defaults

- [x] 1.1 Load `<output-dir>/.qsdl` in `src/qsdl/writer.py`, validate `ignore` as an ordered YAML list of strings, and pass it directly to the existing pathspec matcher. Remove legacy ignore-file handling. Update `tests/unit/test_writer.py` to cover ordering, negation, invalid configuration before writes, and legacy rules being ignored.
- [x] 1.2 Write the running version to `.qsdl` after successful artifact writes, outside ignore filtering. Verify in writer tests that a catch-all cannot suppress the update, an existing ignore list is preserved, and a failed artifact write does not advance the version.
- [x] 1.3 Replace the Spring `.qignore` template artifact in `src/qsdl/generators/spring/artifact_plan.py` with defaults for initializing absent configuration. Verify that first generation seeds the existing defaults and regeneration does not restore removed rules. Update `docs/generators/spring/README.md` and regenerate and review affected Spring examples.

## 2. CLI and user guidance

- [x] 2.1 Remove `--write-version` and the separate `.qversion` write from `src/qsdl/__main__.py`. Update `tests/unit/test_cli.py` to verify generation without the flag records the version, regeneration refreshes it, and the CLI rejects the removed option.
- [x] 2.2 Update `docs/cli.md` and `docs/guides/library-generation.md` to show the `.qsdl` format and manual conversion of ordered legacy patterns. Check the documented YAML example against the matcher and confirm the documented CLI options match `generate --help`.
