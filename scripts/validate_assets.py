#!/usr/bin/env python3
"""Dependency-free sanity checks for generated Voltworks resources."""
from __future__ import annotations

import gzip
import json
import re
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "src/main/resources"
GEN = ROOT / "src/generated/resources"


def png_size(path: Path) -> tuple[int, int]:
    data = path.read_bytes()[:24]
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise AssertionError(f"Not a PNG: {path}")
    return struct.unpack(">II", data[16:24])


def main() -> None:
    for path in (MAIN / "assets/voltworks/textures").rglob("*.png"):
        size = png_size(path)
        expected = (256, 256) if "gui" in path.parts and path.name not in {
            "icon_machine.png", "icon_batbox.png", "icon_generator.png"} else (16, 16)
        assert size == expected, f"{path}: expected {expected}, got {size}"
    assert png_size(MAIN / "assets/voltworks/icon.png") == (256, 256)
    assert png_size(MAIN / "voltworks.png") == (256, 256)

    template = MAIN / "data/voltworks/structures/empty3x3x3.nbt"
    assert template.exists(), f"Missing GameTest structure: {template}"
    assert gzip.decompress(template.read_bytes()).startswith(b"\x0a\x00\x00"), "Invalid NBT GameTest structure"
    for name in ("blocks-isometric.png", "items-grid.png", "machine-gui.png", "batbox-gui.png",
                 "generator-gui.png"):
        preview = ROOT / "docs/screenshots" / name
        assert preview.exists(), f"Missing committed visual preview: {preview}"
        assert png_size(preview)[0] >= 256 and png_size(preview)[1] >= 256, f"Preview is too small: {preview}"

    json_files = list(GEN.rglob("*.json"))
    for path in json_files:
        json.loads(path.read_text(encoding="utf-8"))
        relative = path.relative_to(GEN).as_posix()
        if "/recipes/" in relative:
            assert ":" not in relative, f"Invalid recipe path: {relative}"
            assert re.fullmatch(r"[a-z0-9_./-]+", relative), f"Invalid resource path: {relative}"

    for path in GEN.glob("assets/voltworks/models/**/*.json"):
        value = json.loads(path.read_text(encoding="utf-8"))
        textures = value.get("textures", {})
        for texture in textures.values():
            if not isinstance(texture, str) or not texture.startswith("voltworks:"):
                continue
            namespace, name = texture.split(":", 1)
            texture_path = MAIN / f"assets/{namespace}/textures/{name}.png"
            assert texture_path.exists(), f"Missing texture {texture} referenced by {path}"

    for path in GEN.glob("assets/voltworks/blockstates/*.json"):
        value = json.loads(path.read_text(encoding="utf-8"))
        for variant in value.get("variants", {}).values():
            model = variant.get("model", "")
            if model.startswith("voltworks:"):
                name = model.split(":", 1)[1]
                assert (GEN / f"assets/voltworks/models/{name}.json").exists(), f"Missing model {model}"

    manifest = json.loads((MAIN / "voltworks/datagen_manifest.json").read_text(encoding="utf-8"))
    assert len(manifest["files"]) == len(json_files), "DataGen manifest is stale"

    # Every shipped texture must be attributed in texture_sources/SOURCES.json
    # as either a vendored output or original procedural art - and every
    # documented entry must still exist (no stale attribution).
    sources = json.loads((ROOT / "scripts/texture_sources/SOURCES.json").read_text(encoding="utf-8"))
    documented = set(sources["outputs"]) | set(sources["original_art"])
    textures = {path.relative_to(MAIN / "assets/voltworks/textures").as_posix()
                for path in (MAIN / "assets/voltworks/textures").rglob("*.png")}
    undocumented = sorted(textures - documented)
    assert not undocumented, f"Textures missing from SOURCES.json: {undocumented}"
    stale_docs = sorted(documented - textures - {"assets/voltworks/icon.png"})
    assert not stale_docs, f"SOURCES.json entries without a texture: {stale_docs}"
    print(f"Validated {len(json_files)} JSON files and all Voltworks texture/model references")


if __name__ == "__main__":
    main()
