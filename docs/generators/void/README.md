# Void (no-op) generator

The `void` generator emits no artifacts. `qsdl generate void` still writes [`.qsdl` metadata](../../cli.md#output-configuration). To validate without writing files, use `qsdl validate -i schema.qsdl`.

Use it when you want to:

- parse `.qsdl` schemas,
- run processors/validation,
- and exercise the core pipeline without generating artifacts.
