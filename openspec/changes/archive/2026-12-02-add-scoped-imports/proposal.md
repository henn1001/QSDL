# Proposal

## Why

Repositories such as Atlas `api/v2` generate multiple OpenAPI contracts from a shared QSDL model. Whole-file imports make reusing one declaration pull in unrelated models and routes, so authors split files around import side effects instead of grouping related definitions.

## What Changes

- Add named imports, such as `import { OrderBookPriceLevelItem } from "order_edx.qsdl"`, alongside unchanged whole-file imports.
- Include each explicitly selected declaration with its normal semantics. A selected `type` includes its nested API and follows normal CRUD rules; sibling declarations and standalone API blocks are not implicitly selected.
- Resolve and retain the model dependencies needed by selected declarations without activating the APIs of dependency-only types. If a dependency is also selected, include it once with its API behavior.
- Keep aliases, qualified names, and selecting individual operations out of scope.

## Capabilities

### New Capabilities

- `schema-imports`: Whole-file and named imports, source-file name resolution, model dependency inclusion, and API composition.

### Modified Capabilities

## Impact

The shared QSDL front end and schema completion need separate rules for name visibility, model inclusion, and API activation. Validation and generators consume the resulting schema; this is not an OpenAPI-only output filter. Existing whole-file entrypoints require no migration.
