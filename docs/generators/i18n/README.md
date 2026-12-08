# i18n Generator

The i18n generator produces YAML or JSON translation files from your schema's objects, bases, and enums, preserving manual translations when regenerating against an existing directory.

## Output

- **Objects and bases:** Nested field hierarchies (including nested `base` and `type` fields) with sentence-cased labels for the primary locale and `null` placeholders for extra locales. Each object/base includes a `__` key for the type label itself.
- **Enums:** Enum constants mapped to capitalized, space-separated labels (for example, `IN_PROGRESS` → `In progress`).
- **Existing-file merging:** When generating to a destination directory (`qsdl generate` or `I18nGenerator.generate(..., output_path=...)`), existing keys and translations are preserved and merged with newly added schema fields.

## Configuration

| Name | Type | Default | Description |
| --- | --- | --- | --- |
| `locale` | string | `"en"` | Primary locale (labels auto-generated for this locale). |
| `extra_locales` | string | `""` | Comma-separated extra locales to emit with `null` placeholders (e.g., `"de, fr"`). |
| `subfolder` | string | `""` | Subfolder inside each locale directory (used when `single_file=false` or `split_files=true`). |
| `enum` | boolean | `true` | Include `enum` types. |
| `base` | boolean | `true` | Include `base` types. |
| `object` | boolean | `true` | Include `type` (object) types. |
| `split_files` | boolean | `false` | Emit one file per object, base, and enum inside `<locale>/`. |
| `single_file` | boolean | `true` | Emit one combined file per locale (`<locale>.<ext>`) at the output root. |
| `single_file_name` | string | `"domain"` | Key prefix (`single_file=true`) or filename (`single_file=false`) for objects and bases. |
| `single_file_enum_name` | string | `"constant"` | Key prefix (`single_file=true`) or filename (`single_file=false`) for enums. |
| `flatten` | boolean | `false` | Flatten nested YAML/JSON maps into dot-separated keys (`domain.User.fullName`). |
| `file_extension` | string | `"yaml"` | Output file extension (e.g., `"yaml"`, `"yml"`, `"json"`). |
| `remove_unused_keys` | boolean | `false` | Drop keys from existing translation files when removed from the schema. |

## Output modes

### Single-file mode (default: `single_file=true`, `split_files=false`)

Writes one file per locale at the output root (`subfolder` is ignored), combining objects/bases under `<single_file_name>.*` and enums under `<single_file_enum_name>.*`:

```text
en.yaml
de.yaml
```

### Split-files mode (`split_files=true`)

Writes one file per object, base, and enum under `<locale>/[subfolder/]`:

```text
en/User.yaml
en/Address.yaml
en/Status.yaml
de/User.yaml
de/Address.yaml
de/Status.yaml
```

### Multi-file mode (`single_file=false`, `split_files=false`)

Writes separate `domain.yaml` and `constant.yaml` files inside `<locale>/[subfolder/]`:

```text
en/domain.yaml
en/constant.yaml
de/domain.yaml
de/constant.yaml
```

## Example

Given `type User { email: String, fullName: String }` and `enum Status { ACTIVE, INACTIVE }` with `-S extra_locales=de`:

**`en.yaml`** (auto-generated labels):

```yaml
constant.Status:
  ACTIVE: Active
  INACTIVE: Inactive
domain.User:
  __: User
  email: Email
  fullName: Full name
  id: Id
```

**`de.yaml`** (placeholders for manual translation):

```yaml
constant.Status:
  ACTIVE: null
  INACTIVE: null
domain.User:
  __: null
  email: null
  fullName: null
  id: null
```

Existing non-null values in `de.yaml` are kept untouched on subsequent regenerations. Set `-S remove_unused_keys=true` if removed schema fields should also be pruned from existing translation files.
