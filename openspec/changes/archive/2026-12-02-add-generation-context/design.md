# Design

## Context

`generate_cmd` in `src/qsdl/__main__.py` resolves the output default and calls `qsdl.core.generate`. `DirectoryWriter` in `src/qsdl/writer.py` currently uses that directory for artifact writes, ignore matching, and direct updates to `.qsdl`. Spring supplies `.gitignore` as a default via `GeneratedFiles.default_ignore`; the writer seeds it only when `.qsdl` is absent.

## Goals / Non-Goals

- Give the writer separate context and output roots while keeping one source of ignore rules and version metadata per context.
- A context is not a batch transaction. QSDL does not coordinate concurrent access to artifacts or `.qsdl`.
- Keep schema imports, input and generator config path resolution, and output-relative write reports unchanged.

## Decisions

1. **Pass the context through the generation entry points.** Add a keyword-only optional path to `qsdl.core.generate` and `DirectoryWriter`, supplied by `generate --context`. The writer resolves both roots and rejects an output outside the context before creating directories or writing files. Preserve the existing check that artifact destinations resolve inside the output root. A cwd default would silently move existing policy; a version-file override would separate policy from version.
2. **Match context-relative logical paths.** Prefix each logical artifact path with the resolved output directory's path relative to the context and match the resulting POSIX path against the ordered `ignore` list. Keep generator output names and write reports output-relative. Read only the selected context's `.qsdl`; merging output-local rules would introduce cross-file precedence.
3. **Keep shared ignore rules user-managed.** Seed Spring defaults only when the context equals the output and `.qsdl` is absent, as today. For a strict descendant output, update only `version` and preserve existing ignore rules and other keys. No lock or atomic replacement is required.

## Risks / Trade-offs

- Concurrent writes or edits to `.qsdl` are not protected. Callers must serialize access if they need reliable metadata updates. The version is not a batch-success marker.

## Migration Plan

Existing invocations need no changes. To opt in, create or update the shared `.qsdl`, rebase any existing output-local ignore patterns to context-relative paths without changing their order within each output, and pass the same `--context` to each invocation. Remove obsolete output-local files only after checking their contents; QSDL does not migrate or delete them. To revert, restore output-local rules and omit `--context`.
