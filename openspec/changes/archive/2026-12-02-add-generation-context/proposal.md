# Proposal

## Why

Generating multiple schemas into separate directories creates a version-only `.qsdl` in every output. Projects need to share one `.qsdl` for version metadata and regeneration ignores without giving up separate output directories.

## What Changes

- Add an optional `qsdl generate --context PATH` that selects the directory containing `.qsdl`. If omitted, use the resolved output directory.
- Keep `version` and ordered `ignore` rules in the same file. Evaluate ignore paths relative to the context and require the output to be within it.
- Record the version on successful generation without coordinating concurrent writes.
- Preserve Spring's existing default-ignore behavior when using the output directory as context; leave shared ignore rules user-managed.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `output-config`: Context selection, context-relative ignore matching, and default-ignore behavior.

## Impact

- QSDL generation CLI, library entry point, directory writer, and their tests.
- CLI documentation for `--context` and how to move existing ignore rules into a shared file.
- No changes to schema imports, generator configuration, artifact layout, or downstream build scripts in this change.
