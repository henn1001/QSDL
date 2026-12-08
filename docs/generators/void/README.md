# Void (No-Op) Generator

The `void` generator emits no artifacts. Note that `qsdl generate void` still creates or updates [`.qsdl` metadata](../../cli.md#output-configuration) in the output directory; to check a schema without writing anything to disk, run `qsdl validate -i schema.qsdl`.

`void` has no configuration options. Use it when you want to exercise the full `qsdl generate` pipeline (including `DirectoryWriter` and `.qsdl` version updates) without generating target files.
