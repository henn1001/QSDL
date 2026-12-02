# output-config Specification

## Purpose

Store regeneration ignore rules and the version that last generated an output directory in one file.

## Requirements

### Requirement: Generation context selection
`qsdl generate` SHALL accept `--context PATH` to select the directory containing `.qsdl`. Relative context paths SHALL resolve from the working directory. When omitted, the context SHALL be the resolved output directory. The resolved output SHALL be the context directory or one of its descendants.

#### Scenario: Shared context
- **WHEN** generation targets `api/v2/service` with `--context .` from the project directory
- **THEN** QSDL uses `.qsdl` in the project directory and does not read or write `api/v2/service/.qsdl` as metadata

#### Scenario: No context override
- **WHEN** generation omits `--context`
- **THEN** QSDL reads and writes `<output-dir>/.qsdl`, including when the output directory is chosen by default

#### Scenario: Output outside context
- **WHEN** the resolved output directory is outside the resolved context, including via a symlink
- **THEN** QSDL fails before writing artifacts or metadata

### Requirement: Ordered output ignore rules
QSDL SHALL read ignore rules from the optional `ignore` list of strings in the context's YAML `.qsdl` file before writing artifacts. It SHALL apply the entries in order using the existing gitignore-style matching semantics against artifact paths relative to the context.

#### Scenario: Negation after a matching pattern
- **WHEN** an ignore entry matches an artifact path and a later negation excludes that path from the ignore rules
- **THEN** QSDL writes the artifact

#### Scenario: One output is ignored
- **WHEN** the shared context ignores `/api/v2/a/openapi.yaml` and the outputs for `api/v2/a` and `api/v2/b` each include `openapi.yaml`
- **THEN** QSDL skips the artifact for `a` and writes the artifact for `b`

#### Scenario: Spring defaults
- **WHEN** Spring generation uses the output directory as context and starts without a `.qsdl` file
- **THEN** QSDL writes the initial artifacts without applying the defaults, then seeds the file with Spring's default ignore patterns for subsequent generations

#### Scenario: Existing configuration
- **WHEN** Spring generation uses the output directory as context and starts with an existing `.qsdl` file
- **THEN** QSDL does not add default ignore patterns

#### Scenario: Spring output in a shared context
- **WHEN** Spring generates into a strict descendant of the context
- **THEN** QSDL does not seed default ignore patterns

### Requirement: Version recorded on success
After successful artifact writes, QSDL SHALL create or update the context's `.qsdl` with the running QSDL version as a string under `version`, preserving existing ignore entries and their order. Ignore rules SHALL NOT suppress this update. QSDL does not coordinate concurrent access to `.qsdl`.

#### Scenario: Catch-all ignore
- **WHEN** the ignore rules skip all generated artifacts and generation otherwise succeeds
- **THEN** QSDL still records the running version in the context's `.qsdl`

#### Scenario: Generation fails
- **WHEN** generation fails before completing artifact writes
- **THEN** that invocation does not change `.qsdl`

### Requirement: Legacy output metadata removed
QSDL SHALL NOT read, write, or migrate `.qignore`, `.qsdl-ignore`, or `.qversion` as output metadata. The CLI SHALL NOT accept `--write-version`.

#### Scenario: Legacy ignore file remains
- **WHEN** a legacy ignore file contains a matching rule and no rule in `.qsdl` ignores the artifact
- **THEN** the legacy rule does not suppress the artifact write
