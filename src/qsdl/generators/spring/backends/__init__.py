"""Internal persistence backend contract and registry."""

from pathlib import Path
from typing import Protocol

from qsdl.artifacts import GeneratedFiles
from qsdl.dsl import Schema

from .. import models as spring
from ..artifact_plan import TemplateArtifact
from ..config import Database, SpringConfig
from .hibernate import Hibernate
from .no import NoPersistence


class PersistenceBackend(Protocol):
    """Contribute persistence-specific metadata, imports, and artifacts."""

    template_root: str

    def context(self, config: SpringConfig) -> dict[str, object]: ...
    def bundle_sql(
        self, files: GeneratedFiles, schema: Schema, config: SpringConfig, output_path: Path | None
    ) -> None: ...
    def enrich(self, models: list[spring.ModelClass], config: SpringConfig) -> None: ...
    def imports(
        self, template: str, api: spring.ApiClass | None, model: spring.ModelClass | None
    ) -> list[str | None]: ...
    def api_files(self, api: spring.ApiClass) -> list[TemplateArtifact]: ...
    def model_files(self, model: spring.ModelClass) -> list[TemplateArtifact]: ...
    def supporting_files(self, package: spring.Package) -> list[TemplateArtifact]: ...


BACKENDS: dict[Database, PersistenceBackend] = {
    Database.NO: NoPersistence(),
    Database.HIBERNATE: Hibernate(),
}
