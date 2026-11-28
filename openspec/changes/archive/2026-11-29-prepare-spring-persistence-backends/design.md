# Design

## Context

`src/qsdl/generators/spring/generate.py` builds Hibernate metadata during model parsing, selects some Hibernate files during artifact assembly, and bundles PostgreSQL migrations unconditionally. `import_resolver.py` and the service and mapper templates also branch on Hibernate. The Maven, application, and Compose templates still contain database wiring in `NO` mode.

## Goals / Non-Goals

**Goals:** Select persistence once per generation and give the selected backend ownership of its model enrichment, imports, and output contributions. Preserve common API and DTO planning.

**Non-Goals:** A generated Java repository interface shared by all backends, third-party persistence plugins, a backend-neutral storage model, or any jOOQ build or runtime integration.

## Decisions

1. **Keep the boundary inside the Spring generator.** Resolve `SpringConfig.database` at the generator entry point. Use a small internal backend interface for persistence enrichment and render contributions, with Hibernate and no-persistence implementations. Keep API planning, relationship information needed by the web scaffold, DTO selection, and package resolution shared. Do not spread checks for additional enum values or build a public plugin registry.
2. **Separate template contributions by responsibility.** Keep shared service signatures, DTO mapping, and project structure in common templates. The backend supplies the service bodies and related annotations, persistence mapper methods, corresponding imports, and Maven and runtime configuration fragments. Hibernate also supplies entities, repositories, persistence-only helpers and tests. The no-persistence backend supplies the existing service stubs. In particular, keep the transaction annotations and their imports together with the Hibernate service implementation: removing the JPA starter also removes dependencies that previously made those imports available. Prefer fragments over maintaining entire copies of shared templates.
3. **Bundle SQL only when the backend needs it.** Keep OpenAPI generation shared. Have Hibernate request the existing bundled PostgreSQL generation with its current configuration and scalar mappings; `NO` does not invoke it. A project that needs SQL without a persistence stack can use the standalone PostgreSQL generator.
4. **Interpret auditing in Hibernate.** Keep the top-level `use_auditing` setting and its default. Hibernate uses it to emit Envers dependencies, annotations, and settings. The no-persistence backend ignores it; do not make Envers part of shared context or infer a generic auditing policy for future backends.

**Implementation layout:** Under `src/qsdl/generators/spring/`, `imports/` defines and combines shared and backend-specific Java import rules. `artifact_plan.py` combines shared and backend template artifacts, including their destinations and file-local bindings. `backends/` owns persistence-specific model enrichment, artifact selection, template configuration, and SQL bundling.

## Risks / Trade-offs

- Splitting templates can change paths, imports, or whitespace. Compare pre- and post-change Hibernate artifacts for representative CRUD, relation, and configured projects; inspect any diff and run scoped generated-project tests.
- A clean-looking `NO` source tree can still carry database dependencies or reference a removed profile in generated tooling. Check the effective dependency tree, compiler processors, runtime configuration, and dev scripts; start a freshly generated application without a database.
- Regenerating over a previous scaffold can leave stale files. Verify omission in a clean output directory and do not add automatic deletion of user files.

## Migration Plan

Hibernate users keep their current configuration. Users who selected `NO` but relied on generated persistence dependencies or SQL must provide those separately or select Hibernate. When updating an existing `NO` project, review the regenerated output and remove obsolete generated persistence artifacts deliberately. No database migration or PetStore regeneration is part of this change.
