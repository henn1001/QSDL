# Proposal

## Why

Output ignore rules and the generator version currently live in separate files, and recording the version requires a flag. Keep both in one structured output configuration and record the version on every successful generation.

## What Changes

- Store ordered ignore rules and the QSDL version in `<output-dir>/.qsdl` as YAML.
- **BREAKING:** Remove `--write-version` and support for `.qignore`, `.qsdl-ignore`, and `.qversion`. Do not migrate legacy files automatically.

## Capabilities

### New Capabilities

- `output-config`: Output ignore rules and generation version metadata.

### Modified Capabilities

## Impact

Shared output writer, CLI, Spring default ignore rules, and CLI and generator documentation.
