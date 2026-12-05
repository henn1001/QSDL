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

"""Filesystem materialization for generated artifacts."""

from dataclasses import dataclass
from pathlib import Path, PurePosixPath
from stat import S_ISREG

import pathspec
import yaml

from qsdl import __version__, logger
from qsdl.artifacts import GeneratedFiles, OrphanPolicy

log = logger.getLogger(__name__)


@dataclass(frozen=True, slots=True)
class WriteReport:
    """Result of materializing generated artifacts."""

    written: tuple[PurePosixPath, ...]
    skipped: tuple[PurePosixPath, ...]


class IgnorePolicy:
    """A compiled output ignore policy."""

    def __init__(self, spec: pathspec.PathSpec | None = None) -> None:
        self._spec = spec

    @classmethod
    def from_patterns(cls, patterns: list[str]) -> "IgnorePolicy":
        """Compile an ordered list of gitignore patterns."""
        return cls(pathspec.PathSpec.from_lines("gitwildmatch", patterns))

    def matches(self, path: PurePosixPath) -> bool:
        """Return whether a logical artifact path matches the policy."""
        if not isinstance(path, PurePosixPath):
            raise TypeError(f"ignored path must be PurePosixPath, got {path!r}")
        return self._spec is not None and self._spec.match_file(path.as_posix())


class DirectoryWriter:
    """Materialize generated artifacts below a local directory."""

    def __init__(self, root: Path, *, context_path: Path | None = None) -> None:
        self.root = Path(root)
        self.context_path = Path(context_path) if context_path is not None else self.root

    def write(self, files: GeneratedFiles, *, prune_orphans: bool = False) -> WriteReport:
        """Write non-ignored artifacts, then optionally remove marked orphans."""
        if not isinstance(files, GeneratedFiles):
            raise TypeError(f"can only write GeneratedFiles, got {files!r}")
        orphan_policy = files.orphan_policy if prune_orphans else None
        if prune_orphans and orphan_policy is None:
            raise ValueError("orphan pruning is unsupported: generator has no cleanup policy")
        current_paths = set(files.paths()) if prune_orphans else set()

        resolved_root = self.root.resolve()
        context = self.context_path.resolve()
        if not resolved_root.is_relative_to(context):
            raise ValueError(f"output directory {resolved_root} is outside generation context {context}")
        output_prefix = PurePosixPath(resolved_root.relative_to(context).as_posix())
        config_path = context / ".qsdl"
        self._require_below_root(PurePosixPath(".qsdl"), config_path, config_path.resolve(), context)
        self.root.mkdir(parents=True, exist_ok=True)
        config_exists = config_path.exists()
        config = yaml.safe_load(config_path.read_text(encoding="utf-8")) if config_exists else {}
        if not isinstance(config, dict):
            raise ValueError(f"{config_path}: expected a YAML mapping")
        patterns = config.get("ignore", [])
        if not isinstance(patterns, list) or not all(isinstance(pattern, str) for pattern in patterns):
            raise ValueError(f"{config_path}: ignore must be a list of strings")
        ignore_policy = IgnorePolicy.from_patterns(patterns)
        written: list[PurePosixPath] = []
        skipped: list[PurePosixPath] = []

        for artifact in files:
            path = artifact.path
            destination = self.root.joinpath(*path.parts)
            if ignore_policy.matches(output_prefix / path):
                log.info("skipping ignored file: %s", destination)
                skipped.append(path)
                continue

            resolved_destination = destination.resolve(strict=False)
            self._require_below_root(path, destination, resolved_destination, resolved_root)

            destination.parent.mkdir(parents=True, exist_ok=True)
            resolved_destination = destination.resolve(strict=False)
            self._require_below_root(path, destination, resolved_destination, resolved_root)

            log.info("writing file: %s", destination)
            if isinstance(artifact.content, str):
                destination.write_bytes(artifact.content.encode("utf-8"))
            else:
                destination.write_bytes(artifact.content)
            written.append(path)

        if orphan_policy is not None:
            self._prune_orphans(resolved_root, current_paths, orphan_policy)

        if context == resolved_root and not config_exists and files.default_ignore:
            config["ignore"] = list(files.default_ignore)
        config["version"] = __version__
        config_path.write_text(yaml.safe_dump(config, sort_keys=False), encoding="utf-8")
        return WriteReport(tuple(written), tuple(skipped))

    @staticmethod
    def _prune_orphans(root: Path, current_paths: set[PurePosixPath], policy: OrphanPolicy) -> None:
        headers = tuple(header.encode("utf-8") for header in policy.headers if header)
        if not headers:
            return
        # Read at most enough bytes for the longest header with CRLF line endings.
        read_limit = max(len(header.replace(b"\n", b"\r\n")) for header in headers) + 2

        def raise_walk_error(error: OSError) -> None:
            raise error

        for directory, _, names in root.walk(on_error=raise_walk_error, follow_symlinks=False):
            for name in names:
                candidate = directory / name
                if candidate.suffix not in policy.suffixes or candidate.relative_to(root) in current_paths:
                    continue
                if not S_ISREG(candidate.lstat().st_mode):
                    continue
                with candidate.open("rb") as stream:
                    prefix = stream.read(read_limit).replace(b"\r\n", b"\n")
                if not any(prefix == header or prefix.startswith(header + b"\n") for header in headers):
                    continue
                try:
                    candidate.unlink()
                except OSError as error:
                    raise OSError(f"failed to prune orphan {candidate}: {error}") from error
                log.info("pruned orphan: %s", candidate)

    @staticmethod
    def _require_below_root(
        path: PurePosixPath,
        destination: Path,
        resolved_destination: Path,
        resolved_root: Path,
    ) -> None:
        if not resolved_destination.is_relative_to(resolved_root):
            raise ValueError(
                f"artifact path escapes writer root: {path.as_posix()!r} -> "
                f"{destination!s} resolves outside {resolved_root!s}"
            )
