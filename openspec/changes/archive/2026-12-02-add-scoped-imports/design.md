# Design

## Context

`CanonicalImportURI` loads and caches files for textX; `merge_imported_types()` then appends all imported declarations to the root. Completion validates the merged schema and synthesizes CRUD before the generators traverse it. `@headers` references are resolved separately from textX against the merged schema. See [the proposal](proposal.md) for the Atlas use case and [the spec](specs/schema-imports/spec.md) for the import contract.

## Goals / Non-Goals

**Goals:** Keep one canonical declaration identity per loaded file, resolve references in their source scope, and give validation and generators the same assembled API boundary.

**Non-Goals:** No OpenAPI-only pruning pass, new module namespace system, or changes to the existing rules for which unused bases and enums are emitted.

## Decisions

### Track selection on import edges, not on loaded files

Extend `Import` in `entity.tx` with an optional selector list while retaining the existing relative path handling and canonical textX repository. Build file scopes from local declarations and visible imports before linking references. Resolve each named selector against declarations owned by its target file, not against the target's imported names. A whole-file edge exposes the target's composed scope, but it does not turn a named edge below it into a whole-file edge. Use the same scope rules for textX references and directive-backed references such as `@headers`.

Caching separate copies for each selector would duplicate declaration identities and make mixed whole-file and named imports order-dependent. Keep the cached file intact and select from it separately.

### Compute model inclusion separately from API activation

Start with root declarations and traverse composition edges: whole-file edges contribute the target's declarations and its import choices; named edges contribute just the named declarations. Then follow resolved inheritance, field and active-operation references to include dependencies. Use declaration identity to deduplicate; expand an already included type's API dependencies if it is also selected for composition. Walk model references with a visited set so recursive references terminate independently of file-cycle checks.

Assign dependency-only objects their normal model shape, including synthetic IDs, but exclude their APIs from the completed generator-facing operation set and skip their CRUD synthesis. Guard against relationship-derived CRUD accidentally activating a dependency API; exercise this separately from direct CRUD. Keep existing base and enum retention and force propagation rules, applying them to the assembled model rather than every loaded declaration. Do not follow inactive operations to seed model retention.

This is earlier than filtering emitted routes: inactive APIs must not create operations, influence route validation, or seed extra output in any generator. Audit shared traversal and direct object API access so both honor the assembled boundary.

### Validate source files and assembled APIs separately

Parse and link loaded files, report selector errors at the selector, and preserve declaration-level checks and source attribution. Keep root metadata checks root-only. Run cross-declaration checks against the appropriate scope: names against visibility and assembled model identity, route uniqueness against active operations. Do not flatten files just to perform validation, since that conflates unrelated names and routes. Use the same path for validation and generation, including existing generator directive handling.

## Risks / Trade-offs

- **Reference paths drift:** Test the same import boundary for fields, inheritance, operation signatures, and typed headers.
- **A shared type is reached in multiple roles:** Test mixed imports in both statement orders and retain a deterministic order for assembled declarations.
- **Generators assume every object has an API:** Verify that a dependency-only object still supplies its complete model and no routes. Check Spring's API discovery as well as OpenAPI component and route assembly.

## Migration Plan

Existing inputs need no changes. Convert an import to named form only where the consumer needs selected declarations rather than the whole API fragment. To roll back a consumer to an older QSDL version without changing its published routes, restore the previous file split before switching back to whole-file imports.
