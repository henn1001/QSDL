# PlantUML Generator

The PlantUML generator produces a Markdown document with three embedded PlantUML diagrams plus rendered PNG images for enums, base types, and domain objects.

## Output

- `plantuml.md` — Markdown containing the three `@startuml ... @enduml` blocks
- `plantuml.enums.png` — All `enum` declarations and their values
- `plantuml.bases.png` — All `base` types with their fields and `extends` inheritance
- `plantuml.overview.png` — Domain `type` objects grouped by `@namespace`, showing fields (with inherited fields preceding the synthetic `id`), operations with HTTP methods, `--o` aggregations, and `--*` compositions

## Configuration

`plantuml` has no configuration options.

## Requirements & caveats

- **Network access for PNG rendering:** `plantuml` renders the three PNG images by calling the public PlantUML server (`http://www.plantuml.com/plantuml/img/`). Running `qsdl generate plantuml` offline or in an air-gapped environment fails during PNG conversion.
- Fields marked `@ignore` are omitted from all diagrams.
