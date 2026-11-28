"""Database-free Spring scaffolding."""

from pathlib import Path

from qsdl.artifacts import GeneratedFiles
from qsdl.dsl import Schema

from .. import models as spring
from ..artifact_plan import TemplateArtifact
from ..config import SpringConfig


class NoPersistence:
    """The web scaffold needs no additional persistence artifacts."""

    template_root = "_backend/no"

    @staticmethod
    def context(config: SpringConfig) -> dict[str, object]:
        return {"launch_configurations": [("Run Spring Boot", None)]}

    @staticmethod
    def bundle_sql(files: GeneratedFiles, schema: Schema, config: SpringConfig, output_path: Path | None) -> None:
        pass

    @staticmethod
    def enrich(models: list[spring.ModelClass], config: SpringConfig) -> None:
        pass

    @staticmethod
    def imports(template: str, api: spring.ApiClass | None, model: spring.ModelClass | None) -> list[str]:
        return []

    @staticmethod
    def api_files(api: spring.ApiClass) -> list[TemplateArtifact]:
        return []

    @staticmethod
    def model_files(model: spring.ModelClass) -> list[TemplateArtifact]:
        return []

    @staticmethod
    def supporting_files(package: spring.Package) -> list[TemplateArtifact]:
        return []
