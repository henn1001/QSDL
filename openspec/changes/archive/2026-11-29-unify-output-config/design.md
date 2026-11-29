# Design

## Context

The shared writer loads ignore rules, Spring supplies the default ignore file as a template artifact, and the CLI adds version metadata separately. See [proposal.md](proposal.md) for scope.

## Goals / Non-Goals

**Goals:** Keep one owner for output metadata and reuse the existing ignore matcher.

**Non-Goals:** Preserve YAML comments or support legacy metadata files.

## Decisions

- Use PyYAML to read and write a YAML mapping. Validate that `ignore`, when present, is a list of strings. Pass entries directly to the existing pathspec matcher rather than converting them back to text and splitting on newlines.
- Let the writer own `.qsdl` outside the generated artifact list. Read it before materializing artifacts; update `version` only after artifact writes succeed. This keeps metadata outside ignore filtering and avoids recording a new version before artifact writes complete.
- Replace Spring's ignore file template with default patterns for initializing absent configuration. Apply the seeded defaults only on subsequent runs so first generation still writes `.gitignore`. Do not merge defaults into existing files: removing or omitting patterns from an existing file must not cause Spring to restore them.

## Risks / Trade-offs

- YAML rewrites can discard comments and change formatting. Comment preservation is out of scope; preserve the data, including the order of ignore entries.
- Legacy ignore rules no longer protect generated paths. Before upgrading, users must copy patterns they want to keep into `.qsdl` in the same order. Document single-quoting patterns that YAML might otherwise interpret as syntax.
