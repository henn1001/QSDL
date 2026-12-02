from pathlib import Path, PurePosixPath

import pytest

from qsdl.artifacts import GeneratedFiles
from qsdl.writer import DirectoryWriter


def test_writer_creates_parents_and_preserves_exact_text_and_bytes(tmp_path: Path) -> None:
    files = GeneratedFiles()
    files.add_text("nested/text.txt", "héllo\n")
    files.add_bytes("nested/data.bin", b"\x00\xff\x01")

    report = DirectoryWriter(tmp_path).write(files)

    assert report.written == (PurePosixPath("nested/data.bin"), PurePosixPath("nested/text.txt"))
    assert report.skipped == ()
    assert (tmp_path / "nested/text.txt").read_bytes() == "héllo\n".encode()
    assert (tmp_path / "nested/data.bin").read_bytes() == b"\x00\xff\x01"


def test_writer_leaves_unrelated_stale_files_untouched(tmp_path: Path) -> None:
    stale = tmp_path / "stale.txt"
    stale.write_text("keep", encoding="utf-8")

    files = GeneratedFiles()
    files.add_text("new.txt", "new")
    DirectoryWriter(tmp_path).write(files)

    assert stale.read_text(encoding="utf-8") == "keep"


def test_writer_applies_ordered_ignore_patterns(tmp_path: Path) -> None:
    (tmp_path / ".qsdl").write_text("ignore: ['*.tmp', '!keep.tmp', 'src/**/ignored.java']\n", encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("src/main/ignored.java", "ignored")
    files.add_text("keep.tmp", "kept")
    files.add_text("notes.tmp", "ignored")

    report = DirectoryWriter(tmp_path).write(files)

    assert report.written == (PurePosixPath("keep.tmp"),)
    assert report.skipped == (PurePosixPath("notes.tmp"), PurePosixPath("src/main/ignored.java"))


@pytest.mark.parametrize("config", ["[]", "ignore: '*.txt'", "ignore: [true]", "ignore: null"])
def test_writer_rejects_invalid_config_before_writes(tmp_path: Path, config: str) -> None:
    (tmp_path / ".qsdl").write_text(config, encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("value.txt", "value")

    with pytest.raises(ValueError, match=r"\.qsdl"):
        DirectoryWriter(tmp_path).write(files)

    assert not (tmp_path / "value.txt").exists()


@pytest.mark.parametrize("legacy", [".qignore", ".qsdl-ignore"])
def test_writer_does_not_read_legacy_ignore_files(tmp_path: Path, legacy: str) -> None:
    (tmp_path / legacy).write_text("value.txt\n", encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("value.txt", "value")

    assert DirectoryWriter(tmp_path).write(files).written == (PurePosixPath("value.txt"),)


def test_ignore_policy_is_reloaded_for_each_write(tmp_path: Path) -> None:
    config = tmp_path / ".qsdl"
    config.write_text("ignore: [value.txt]\n", encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("value.txt", "value")

    first = DirectoryWriter(tmp_path).write(files)
    config.write_text("{}", encoding="utf-8")
    second = DirectoryWriter(tmp_path).write(files)

    assert first.skipped == (PurePosixPath("value.txt"),)
    assert second.written == (PurePosixPath("value.txt"),)


def test_writer_records_version_despite_catch_all(tmp_path: Path) -> None:
    import yaml

    from qsdl import __version__

    config = tmp_path / ".qsdl"
    config.write_text("version: old\nignore: ['!keep.txt', '*']\n", encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("keep.txt", "skipped")

    output = tmp_path / "out"
    assert DirectoryWriter(output, context_path=tmp_path).write(files).written == ()
    assert not (output / ".qsdl").exists()
    assert yaml.safe_load(config.read_text(encoding="utf-8")) == {
        "version": __version__,
        "ignore": ["!keep.txt", "*"],
    }


def test_writer_does_not_update_version_after_a_failed_write(tmp_path: Path) -> None:
    config = tmp_path / ".qsdl"
    config.write_text("version: old\n", encoding="utf-8")
    output = tmp_path / "out"
    (output / "blocked.txt").mkdir(parents=True)
    files = GeneratedFiles()
    files.add_text("blocked.txt", "not written")

    with pytest.raises(IsADirectoryError):
        DirectoryWriter(output, context_path=tmp_path).write(files)

    assert config.read_text(encoding="utf-8") == "version: old\n"


def test_writer_rejects_a_parent_symlink_that_escapes_root(tmp_path: Path) -> None:
    outside = tmp_path / "outside"
    outside.mkdir()
    root = tmp_path / "root"
    root.mkdir()
    link = root / "escape"
    try:
        link.symlink_to(outside, target_is_directory=True)
    except OSError:
        pytest.skip("directory symlinks are not available on this platform")

    files = GeneratedFiles()
    files.add_text("escape/file.txt", "must not be written")

    with pytest.raises(ValueError, match="escapes writer root"):
        DirectoryWriter(root).write(files)

    assert not (outside / "file.txt").exists()


def test_writer_uses_context_relative_rules(tmp_path: Path) -> None:
    (tmp_path / ".qsdl").write_text("ignore: ['/a/*.txt', '!/a/keep.txt']\n", encoding="utf-8")
    a = tmp_path / "a"
    a.mkdir()
    (a / ".qsdl").write_text("ignore: ['*']\n", encoding="utf-8")
    files = GeneratedFiles()
    files.add_text("value.txt", "value")
    files.add_text("keep.txt", "keep")

    assert DirectoryWriter(a, context_path=tmp_path).write(files).skipped == (PurePosixPath("value.txt"),)
    assert DirectoryWriter(tmp_path / "b", context_path=tmp_path).write(files).skipped == ()
    assert not (tmp_path / "b/.qsdl").exists()
    assert (a / ".qsdl").read_text(encoding="utf-8") == "ignore: ['*']\n"


def test_writer_rejects_output_symlink_outside_context(tmp_path: Path) -> None:
    context = tmp_path / "context"
    context.mkdir()
    output = context / "linked"
    try:
        output.symlink_to(tmp_path, target_is_directory=True)
    except OSError:
        pytest.skip("directory symlinks are not available on this platform")

    with pytest.raises(ValueError, match="outside generation context"):
        DirectoryWriter(output, context_path=context).write(GeneratedFiles())

    assert not (context / ".qsdl").exists()
    assert not (tmp_path / ".qsdl").exists()


@pytest.mark.parametrize("existing_config", [False, True])
def test_shared_context_does_not_seed_defaults(tmp_path: Path, existing_config: bool) -> None:
    import yaml

    config = tmp_path / ".qsdl"
    if existing_config:
        config.write_text("ignore: ['*.tmp']\n", encoding="utf-8")
    files = GeneratedFiles(default_ignore=(".gitignore",))
    files.add_text(".gitignore", "generated")
    output = tmp_path / "out"

    DirectoryWriter(output, context_path=tmp_path).write(files)
    assert (output / ".gitignore").exists()
    assert not (output / ".qsdl").exists()
    assert yaml.safe_load(config.read_text(encoding="utf-8")).get("ignore") == (["*.tmp"] if existing_config else None)
