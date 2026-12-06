"""Plan Spring template artifacts without rendering them."""

from __future__ import annotations

from collections.abc import Iterator, Mapping, Sequence
from dataclasses import dataclass, field
from typing import TYPE_CHECKING

from . import models as spring

if TYPE_CHECKING:
    from .backends import PersistenceBackend


@dataclass(frozen=True)
class TemplateArtifact:
    """A template, its output path, and its file-local Jinja bindings."""

    template: str
    destination: str
    bindings: Mapping[str, object] = field(default_factory=dict)


def java_artifact(
    template: str, package: str, class_name: str | None = None, *, test: bool = False, **bindings: object
) -> TemplateArtifact:
    """Plan a Java file from a template stem relative to the main or test Java root."""
    root = "src/test/java" if test else "src/main/java"
    if class_name is None:
        class_name = template.rsplit("/", 1)[-1]
    package_path = package.replace(".", "/")
    return TemplateArtifact(f"{root}/{template}.j2", f"{root}/{package_path}/{class_name}.java", bindings)


DEFAULT_IGNORE = (".gitignore",)


def plan_artifacts(
    package: spring.Package,
    models: Sequence[spring.ModelClass],
    apis: Sequence[spring.ApiClass],
    services: Sequence[spring.ServiceClass],
    enums: Sequence[spring.EnumClass],
    backend: PersistenceBackend,
) -> Iterator[TemplateArtifact]:
    """Combine the shared project scaffold with the selected backend's contributions."""
    yield from _supporting_artifacts(package)
    yield from backend.supporting_files(package)

    for model in models:
        if model.is_query_filter:
            yield java_artifact("domain/Request", model.package.domain, model.name, model=model)
        elif model.has_request:
            yield java_artifact("domain/Request", model.package.domain, f"{model.name}Request", model=model)
        if model.has_response and not model.is_query_filter:
            yield java_artifact("domain/Response", model.package.domain, model.name, model=model)
        if model.is_object:
            yield java_artifact("domain/Mapper", model.package.mapper, f"{model.name}Mapper", model=model)
        yield from backend.model_files(model)

    for api in apis:
        bindings = {"api": api}
        yield java_artifact("api/Api", api.package.api, f"{api.name}Api", **bindings)
        yield java_artifact("api/Controller", api.package.controller, f"{api.name}Controller", **bindings)
        if api.services:
            yield java_artifact(
                "api/DControllerTest", api.package.controller, f"{api.name}ControllerTest", test=True, **bindings
            )

    for service in services:
        yield java_artifact(
            "service/Service",
            service.package.service,
            f"{service.model.name}Service",
            service=service,
            model=service.model,
        )
        yield from backend.service_files(service)

    for enum in enums:
        yield java_artifact("constant/Enum", enum.package.enum, enum.source.name, enum=enum)


def _supporting_artifacts(package: spring.Package) -> Iterator[TemplateArtifact]:
    yield from (
        TemplateArtifact("pom.j2", "pom.xml"),
        TemplateArtifact("README.j2", "README.md"),
        TemplateArtifact(".gitignore.j2", ".gitignore"),
        TemplateArtifact("dev.j2", "dev.sh"),
        TemplateArtifact("docker-compose.j2", "docker-compose.yml"),
        TemplateArtifact(".vscode/extensions.j2", ".vscode/extensions.json"),
        TemplateArtifact(".vscode/launch.j2", ".vscode/launch.json.template"),
        TemplateArtifact(".vscode/settings.j2", ".vscode/settings.json.template"),
        TemplateArtifact("src/main/resources/application.j2", "src/main/resources/application.yaml"),
        TemplateArtifact("src/main/resources/public/index.j2", "src/main/resources/public/index.html"),
        TemplateArtifact("src/main/resources/public/error/404.j2", "src/main/resources/public/error/404.html"),
        java_artifact("SpringBootApp", package.base),
        java_artifact("TestUtils", package.base, test=True),
        java_artifact("TestConfiguration", package.base, test=True),
        java_artifact("config/AppConfiguration", package.config),
        java_artifact("config/AppProperties", package.config),
        java_artifact("constant/ErrorCode", package.enum),
        java_artifact("constant/Constant", package.enum),
        java_artifact("api/BaseController", package.shared_controller),
        java_artifact("api/HomeController", package.shared_controller),
        java_artifact("util/JsonUtil", package.util),
        java_artifact("util/JsonMergePatchConverter", package.util),
        java_artifact("util/JsonMergePatchUtil", package.util),
        java_artifact("util/TimeUtil", package.util),
        java_artifact("util/Validator", package.util),
        java_artifact("util/IdGenerator", package.util),
        java_artifact("util/WorkLoopOrchestrator", package.util),
        java_artifact("exception/AppException", package.exception),
        java_artifact("exception/AppExceptionUtil", package.exception),
        java_artifact("exception/GlobalExceptionHandler", package.exception),
        java_artifact("model/AppError", package.model),
        java_artifact("model/CursorPageable", package.model),
        java_artifact("model/CursorPage", package.model),
    )
