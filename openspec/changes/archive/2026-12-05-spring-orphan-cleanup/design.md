# Design

## Context

Spring renders its artifact plan into `GeneratedFiles` and adds bundled resources before returning. `core.generate()` hands the complete collection to `DirectoryWriter.write()`, which applies context-relative ignores as it writes. The collection already carries Spring's `default_ignore` metadata and exposes the full path inventory via `paths()`.

## Goals / Non-Goals

**Goals:** Keep generator-specific ownership rules with the generated output and filesystem deletion in the writer. Keep pruning opt-in per invocation.

**Non-Goals:** Persisting an inventory, pruning non-Java Spring artifacts, or recognizing the old header during cleanup.

## Decisions

1. **Separate consent from eligibility.** Pass the CLI's `--prune-orphans` through `core.generate()` to the writer, defaulting to false. Add an optional declarative policy to `GeneratedFiles`, unset by default. A generator config field could reuse `--set`, but would also let a saved config silently enable deletion. Reject a pruning request with no policy before creating or modifying the output directory or `.qsdl`.
2. **Spring declares what it owns.** Spring attaches a policy equivalent to `OrphanPolicy(suffixes=(".java",), headers=(SPRING_JAVA_HEADER,))`. The writer interprets the policy; it does not know the generator name or execute generator callbacks. Use the same header constant to prefix Java output at Spring's artifact rendering boundary. Remove the old template comments rather than stacking a new header on top. Non-Java rendering is unchanged.
3. **Compare against the inventory, not the write report.** Build a set from `GeneratedFiles.paths()` so ignored current files remain protected. After the artifact write loop succeeds, walk the output root, not the potentially broader `.qsdl` context. Do not follow symlinks or consider non-regular files. Check suffix and inventory membership before reading only enough of a candidate to verify the top-level header. Log each removal and report deletion failures explicitly; update `.qsdl` metadata only after requested cleanup succeeds.

## Risks / Trade-offs

- A retired, locally edited Java file with the new header is eligible even if `.qsdl` ignores it. Remove the header to keep a retired file, or omit the flag to disable cleanup.
- The policy identifies ownership by a marker, not by invocation history. Generating different Spring projects into the same output root can prune the other project's marked files; use a separate output root for each project.
- Cleanup is not transactional. A deletion failure can leave earlier deletions and artifact writes in place; surface the failing path instead of claiming success.

## Migration Plan

Regenerate to put the new header on current Java files that are not ignored. Existing retired files with only the legacy header require manual cleanup. Old headers on current ignored files stay unchanged until the user updates them or lets QSDL rewrite them.
