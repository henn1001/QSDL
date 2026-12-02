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

"""Generator Main entrypoint"""

from functools import partial
from pathlib import Path

import qsdl.dsl.textx as xtx
from qsdl.artifacts import GeneratedFiles
from qsdl.dsl import Schema
from qsdl.generators import Generator
from qsdl.generators.directive_payloads import embedded_scalar_mappings
from qsdl.generators.openapi import generator as openapi_generator
from qsdl.generators.openapi.config import IDTYPE as OpenApiIDType
from qsdl.generators.openapi.config import OPENAPI_SCALAR, OpenApiConfig
from qsdl.render import render_text

from . import util
from .artifact_plan import DEFAULT_IGNORE, plan_artifacts
from .backends import BACKENDS
from .config import IDTYPE, SPRING_CONTROLLER, SPRING_PACKAGE, SPRING_SCALAR, SpringConfig
from .imports import generate_imports_for_template
from .models import ApiClass, EnumClass, ModelClass, Package


def parse_apis(schema: Schema) -> list[ApiClass]:
    """Parse QSDL schema into custom apis.

    Args:
        schema (Schema): The QSDL schema model.

    Returns:
        list[ApiClass]: The parsed apis.
    """
    apis = []

    api_list = xtx.get_children_of_api(schema)

    for api in api_list:
        # we can skip empty apis
        if not api.operations:
            continue

        api_class = ApiClass(api)
        apis.append(api_class)

    apis = util.sort_api_controller(apis)
    for api in apis:
        api.resolve_service_operations()

    return apis


def parse_models(schema: Schema) -> list[ModelClass]:
    """Parse QSDL schema into custom models.

    Args:
        schema (Schema): The QSDL schema model.
    Returns:
        list[ModelClass]: The parsed models.
    """
    models = []

    base_list = xtx.get_children_of_base(schema)
    obj_list = xtx.get_children_of_object(schema)

    for entity in base_list + obj_list:
        new_model = ModelClass(entity)
        models.append(new_model)

    # add domain parents for each model
    util.add_parents_to_model(models)

    # build models from operations query parameters
    filter_models = util.build_filter_models()
    models.extend(filter_models)

    # build request-body DTOs from write operations with inline scalar parameters
    request_body_models = util.build_request_body_models()
    models.extend(request_body_models)

    return models


def parse_enums(schema: Schema) -> list[EnumClass]:
    """Parse QSDL schema into custom enum models.

    Args:
        schema (Schema): The QSDL schema model.
    Returns:
        list[ModelClass]: The parsed enum models.
    """
    enums = []

    dsl_enums = xtx.get_children_of_enum(schema)

    for dsl_enum in dsl_enums:
        enum = EnumClass(dsl_enum)
        enums.append(enum)

    return enums


class SpringGenerator(Generator):
    """Generate artifacts for the spring target."""

    config_class = SpringConfig
    directive_specs = (SPRING_CONTROLLER, SPRING_PACKAGE, SPRING_SCALAR)

    def generate(self, schema: Schema, config: SpringConfig, output_path: Path | None = None) -> GeneratedFiles:
        """Generate Spring, OpenAPI, and PostgreSQL artifacts in memory."""

        if config.id_type not in IDTYPE.__members__:
            raise ValueError("id_type must be `LONG` or `STRING`")

        if config.id_type == IDTYPE.LONG:
            id_name = "id"
            id_type = "Long"
        else:
            id_name = "uid"
            id_type = "String"

        files = GeneratedFiles(default_ignore=DEFAULT_IGNORE)
        backend = BACKENDS[config.database]

        # Reset generator-local state for every build.
        util.Store.schema = schema
        util.Store.config = config
        util.Store.models = []
        util.Store.apis = []
        util.Store.enums = []
        util.Store.packages = []
        util.Store.package = package = Package(config)
        util.custom_types["ID"] = id_type

        # parse models and apis
        util.Store.models = parse_models(schema)
        backend.enrich(util.Store.models, config)
        util.Store.enums = parse_enums(schema)
        util.Store.apis = parse_apis(schema)

        # post-process models to determine which actually need Request DTOs based on API usage
        util.resolve_request_dto_usage()

        namespaced_packages: dict[str, Package] = {}
        for model in util.Store.models:
            namespaced_packages.setdefault(model.package.namespace, model.package)
        util.Store.packages = list(namespaced_packages.values())

        # build the render arguments
        context = {
            "title": config.title,
            "group_id": config.group_id,
            "artifact_id": config.artifact_id,
            "base_package": config.base_package,
            "models": util.Store.models,
            "package": package,
            "packages": util.Store.packages,
            "basePath": schema.servers[0] if schema.servers else "/api/v1",
            "backend_templates": backend.template_root,
            **backend.context(config),
            "id_name": id_name,
            "id_type": id_type,
            "generate_imports_for_template": partial(generate_imports_for_template, backend_imports=backend.imports),
            "request_type": util.request_type_name,
            "table_prefix": config.table_prefix,
        }
        template_root = Path(__file__).parent / "template"
        plan = plan_artifacts(package, util.Store.models, util.Store.apis, util.Store.enums, backend)
        for artifact in plan:
            files.add_text(
                artifact.destination,
                render_text(
                    template_root / artifact.template,
                    context | artifact.bindings,
                    macro_path=template_root / "_macro",
                ),
            )

        openapi_config = OpenApiConfig(id_type=OpenApiIDType(config.id_type.value))

        # Bundled artifacts still use their own valid mappings, while only
        # Spring's specs bind to the schema for this generation request.
        with embedded_scalar_mappings(schema, OPENAPI_SCALAR):
            files.extend(
                openapi_generator.generate(schema, openapi_config, output_path),
                prefix="src/main/resources",
            )
        backend.bundle_sql(files, schema, config, output_path)

        return files
