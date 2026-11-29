# output-config Specification

## Purpose

Store regeneration ignore rules and the version that last generated an output directory in one file.

## Requirements

### Requirement: Ordered output ignore rules
QSDL SHALL read ignore rules from the optional `ignore` list of strings in the output directory's YAML `.qsdl` file before writing artifacts. It SHALL apply the entries in order using the existing gitignore-style matching semantics.

#### Scenario: Negation after a matching pattern
- **WHEN** an ignore entry matches an artifact path and a later negation excludes that path from the ignore rules
- **THEN** QSDL writes the artifact

#### Scenario: Spring defaults
- **WHEN** Spring generation starts without a `.qsdl` file
- **THEN** QSDL writes the initial artifacts without applying the defaults, then seeds the file with Spring's default ignore patterns for subsequent generations

#### Scenario: Existing configuration
- **WHEN** Spring generation starts with an existing `.qsdl` file
- **THEN** QSDL does not add default ignore patterns

### Requirement: Version recorded on success
After successful artifact writes, QSDL SHALL create or update `.qsdl` with the running QSDL version as a string under `version`, preserving existing ignore entries and their order. Ignore rules SHALL NOT suppress this update.

#### Scenario: Catch-all ignore
- **WHEN** the ignore rules skip all generated artifacts and generation otherwise succeeds
- **THEN** QSDL still records the running version in `.qsdl`

### Requirement: Legacy output metadata removed
QSDL SHALL NOT read, write, or migrate `.qignore`, `.qsdl-ignore`, or `.qversion` as output metadata. The CLI SHALL NOT accept `--write-version`.

#### Scenario: Legacy ignore file remains
- **WHEN** a legacy ignore file contains a matching rule and no rule in `.qsdl` ignores the artifact
- **THEN** the legacy rule does not suppress the artifact write
