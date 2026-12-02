# Copyright 2026 henn1001
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

"""QSDL import loading and graph processing."""

from pathlib import Path
from typing import Protocol, cast

from textx import get_location, get_model, textx_isinstance
from textx.exceptions import TextXSemanticError
from textx.metamodel import MetaAttr, TextXMetaModel
from textx.model import ObjCrossRef
from textx.scoping.providers import PlainNameImportURI

from qsdl import dsl
from qsdl.dsl.diagnostics import reporter_for


class ImportSelector(Protocol):
    """A named selector and its textX source span."""

    name: str
    _tx_position: int
    _tx_position_end: int


class ImportStatement(Protocol):
    """Attributes added to QSDL import statements by TextX."""

    importURI: str
    selectors: list[ImportSelector]
    _tx_loaded_models: list[dsl.Schema]
    _tx_position: int
    _tx_position_end: int


type ModelKey = Path | int


def canonical_path(filename: str | Path | None) -> Path | None:
    """Return a canonical absolute path for a model filename."""
    if filename is None:
        return None
    return Path(filename).expanduser().resolve()


def _source_path(schema: dsl.Schema) -> Path | None:
    """Return the canonical source path for a TextX model root."""
    parser = getattr(schema, "_tx_parser", None)
    parser_filename = getattr(parser, "file_name", None) if parser is not None else None
    return canonical_path(schema._tx_filename or parser_filename)


def _model_key(schema: dsl.Schema) -> ModelKey:
    """Identify file models by canonical path and anonymous models by identity."""
    return _source_path(schema) or id(schema)


def _model_label(schema: dsl.Schema) -> str:
    """Return a readable model identifier for diagnostics."""
    source_path = _source_path(schema)
    return str(source_path) if source_path is not None else f"<anonymous:{id(schema)}>"


class ImportLoadError(TextXSemanticError):
    """An import that prevents textX from constructing a linked model."""


class AmbiguousReferenceError(TextXSemanticError):
    """A reference for which textX found more than one candidate in a file."""


def _import_location(source: Path, statement: ImportStatement | ImportSelector, encoding: str) -> dict[str, str | int]:
    # textX has recorded the token offsets, but exposes its parser only after loading imports.
    try:
        prefix = source.read_text(encoding=encoding)[: statement._tx_position]
    except (OSError, UnicodeDecodeError):
        return {"filename": str(source)}
    return {
        "filename": str(source),
        "line": prefix.count("\n") + 1,
        "col": len(prefix) - prefix.rfind("\n"),
        "nchar": statement._tx_position_end - statement._tx_position,
    }


def visible_declarations(schema: dsl.Schema) -> list[dsl.Scalar | dsl.Enum | dsl.Base | dsl.Object]:
    """Return visible named declarations once by identity, before builtin fallback."""
    visible = {}
    visited = set()

    def visit(model: dsl.Schema) -> None:
        if id(model) in visited:
            return
        visited.add(id(model))
        for declaration in getattr(model, "_qsdl_source_types", model.types):
            if not isinstance(declaration, dsl.Api):
                visible[id(declaration)] = declaration
        for statement in cast(list[ImportStatement], model.imports):
            for target in statement._tx_loaded_models:
                if not statement.selectors:
                    visit(target)
                else:
                    names = {selector.name for selector in statement.selectors}
                    for declaration in getattr(target, "_qsdl_source_types", target.types):
                        if not isinstance(declaration, dsl.Api) and declaration.name in names:
                            visible[id(declaration)] = declaration

    visit(schema)
    return list(visible.values())


class CanonicalImportURI(PlainNameImportURI):
    """Load QSDL imports by canonical path without provider-level state."""

    def __call__(self, obj: object, attr: MetaAttr, obj_ref: ObjCrossRef) -> object | None:
        try:
            model = get_model(obj)
            matches = [
                declaration
                for declaration in visible_declarations(model)
                if declaration.name == obj_ref.obj_name and textx_isinstance(declaration, obj_ref.cls)
            ]
            if len(matches) > 1:
                line, col = model._tx_parser.pos_to_linecol(obj_ref.position)
                raise AmbiguousReferenceError(
                    f"name {obj_ref.obj_name} is not unique.",
                    line=line,
                    col=col,
                    nchar=len(obj_ref.obj_name),
                    filename=model._tx_filename,
                )
            return matches[0] if matches else None
        except TextXSemanticError as exc:
            if not reporter_for(obj).collecting or exc.message != f"name {obj_ref.obj_name} is not unique.":
                raise
            # During import lookup, textX can report the searched file instead of the reference's file.
            model = get_model(obj)
            line, col = model._tx_parser.pos_to_linecol(obj_ref.position)
            raise AmbiguousReferenceError(
                exc.message, line=line, col=col, nchar=len(obj_ref.obj_name), filename=model._tx_filename
            ) from exc

    def _load_referenced_models(self, model: dsl.Schema, encoding: str) -> None:
        """Validate and load imports relative to the importing schema."""
        imports = cast(list[ImportStatement], model.imports)
        source_path = _source_path(model)
        if source_path is None:
            if imports:
                raise TextXSemanticError("Imports require a schema loaded from a file.")
            return

        for import_statement in imports:
            import_uri = self.importURI_converter(import_statement.importURI)
            collecting = reporter_for(model).collecting
            if "\0" in import_uri:
                raise ImportLoadError(
                    f"Imported schema path {import_uri!r} contains an embedded NUL.",
                    **_import_location(source_path, import_statement, encoding),
                )
            if Path(import_uri).suffix != ".qsdl":
                message = f"Imported schema {import_statement.importURI!r} must use the .qsdl extension."
                if collecting:
                    raise ImportLoadError(message, **_import_location(source_path, import_statement, encoding))
                raise TextXSemanticError(message, filename=str(source_path))

            try:
                imported_path = canonical_path(source_path.parent / import_uri)
                import_statement._tx_loaded_models = model._tx_model_repository.load_models_using_filepattern(
                    str(imported_path),
                    model=model,
                    glob_args=self.glob_args,
                    encoding=encoding,
                    add_to_local_models=True,
                    # Share the directive specifications and reporting policy with imports.
                    model_params=model._tx_model_params,
                )
            except (OSError, UnicodeDecodeError) as exc:
                if not collecting:
                    raise
                raise ImportLoadError(
                    f"Cannot load imported schema {import_statement.importURI!r}: {exc}",
                    **_import_location(source_path, import_statement, encoding),
                ) from exc

            for selector in import_statement.selectors:
                if not any(
                    getattr(declaration, "name", None) == selector.name
                    for loaded in import_statement._tx_loaded_models
                    for declaration in loaded.types
                ):
                    raise ImportLoadError(
                        f"{selector.name!r} is not declared in {import_statement.importURI!r}.",
                        **_import_location(source_path, selector, encoding),
                    )


def collect_imported_schemas(schema: dsl.Schema) -> list[dsl.Schema]:
    """Return each imported schema once in dependency-first order.

    TextX safely loads circular graphs and caches imported models. QSDL applies
    its stricter no-cycles rule while traversing the resulting import graph.
    """
    reporter = reporter_for(schema)
    imported_schemas: list[dsl.Schema] = []
    active: list[ModelKey] = []
    active_labels: list[str] = []
    visited: set[ModelKey] = set()

    def visit(current_schema: dsl.Schema, imported_by: ImportStatement | None = None) -> None:
        key = _model_key(current_schema)
        if key in active:
            cycle_start = active.index(key)
            chain = active_labels[cycle_start:] + [_model_label(current_schema)]
            location = (
                get_location(imported_by) if imported_by is not None else {"filename": current_schema._tx_filename}
            )
            reporter.error("LOG-403", f"Circular import detected: {' -> '.join(chain)}", **location)
            reporter.namespace_complete = False
            return
        if key in visited:
            return

        active.append(key)
        active_labels.append(_model_label(current_schema))
        try:
            for import_statement in cast(list[ImportStatement], current_schema.imports):
                for loaded_schema in import_statement._tx_loaded_models:
                    visit(loaded_schema, import_statement)
        finally:
            active.pop()
            active_labels.pop()

        visited.add(key)
        if current_schema is not schema:
            imported_schemas.append(current_schema)

    visit(schema)
    return imported_schemas


def validate_and_assemble_imports(schema: dsl.Schema, metamodel: TextXMetaModel) -> None:
    """Validate source namespaces, assemble selected models, and check for collisions."""
    from . import model_validator as validator

    sources = [schema, *collect_imported_schemas(schema)]
    for source in sources:
        validator.validate_declarations(source, metamodel)
        validator.validate_unique_types(source, visible_declarations(source))
    _merge_imported_types(schema, sources)
    validator.validate_unique_types(schema, (item for item in schema.types if not isinstance(item, dsl.Api)))


def _merge_imported_types(schema: dsl.Schema, sources: list[dsl.Schema]) -> None:
    """Assemble explicitly selected declarations and their model dependencies."""
    from .directive_parser import response_header_dependencies

    schema._qsdl_source_types = tuple(schema.types)
    selected = set()
    composed = set()

    def compose(model: dsl.Schema) -> None:
        if id(model) in composed:
            return
        composed.add(id(model))
        selected.update(map(id, model.types))
        for statement in cast(list[ImportStatement], model.imports):
            for target in statement._tx_loaded_models:
                if not statement.selectors:
                    compose(target)
                else:
                    names = {selector.name for selector in statement.selectors}
                    selected.update(id(item) for item in target.types if getattr(item, "name", None) in names)

    compose(schema)
    declarations = [item for source in sources for item in source.types]
    included = {}

    def include(item: dsl.Scalar | dsl.Enum | dsl.Base | dsl.Object | dsl.Api | None) -> None:
        if item is None or id(item) in included:
            return
        included[id(item)] = item
        if isinstance(item, (dsl.Base, dsl.Object)):
            for base in item.supertypes:
                include(base)
            for field in item.fields:
                include(field.value)
        api = item if isinstance(item, dsl.Api) else item.api if isinstance(item, dsl.Object) else None
        if api is not None and id(item) in selected:
            for operation in api.operations:
                include(operation.value)
                for argument in operation.arguments:
                    include(argument.value)
                for dependency in response_header_dependencies(operation):
                    include(dependency)

    for item in declarations:
        if id(item) in selected:
            include(item)
    schema.types[:] = [item for item in declarations if id(item) in included]
    schema._qsdl_selected = selected
    for item in schema.types:
        if isinstance(item, dsl.Object) and id(item) not in selected:
            item.api = None
