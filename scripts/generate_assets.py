#!/usr/bin/env python3
"""Deterministic Voltworks textures and starting data.

Textures are ASSEMBLED from vendored source art instead of being drawn from
scratch: vanilla Minecraft textures (Mojang, mirrored on GitHub), Mekanism
(MIT), Create (MIT), GregTech CEu (LGPL-3.0) and IndustrialCraft 2 pieces
live in ``scripts/texture_sources/`` together with the provenance note in
``docs/THIRD_PARTY_TEXTURES.md``.  Transforms are limited to lossless
operations: cropping first animation frames, luminance duotone ramps,
indicator recolors and compositing bands onto panels.

Run with: python3 scripts/generate_assets.py
"""
from __future__ import annotations

import gzip
import json
import shutil
import struct
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "src/main/resources"
GEN = ROOT / "src/generated/resources"
TEX = MAIN / "assets/voltworks/textures"
SRC = ROOT / "scripts/texture_sources"
OUT = GEN


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    value = hex_color.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def shade(color: str, factor: float) -> str:
    values = rgba(color)[:3]
    return "#" + "".join(f"{max(0, min(255, round(c * factor))):02X}" for c in values)


def pixel_text(draw: ImageDraw.ImageDraw, text: str, x: int, y: int, color: str) -> None:
    """Tiny original 3x5 font for physical LV markings on the block."""
    glyphs = {
        "L": ("100", "100", "100", "100", "111"),
        "V": ("101", "101", "101", "101", "010"),
        "O": ("111", "101", "101", "101", "111"),
        "U": ("101", "101", "101", "101", "111"),
        "T": ("111", "010", "010", "010", "010"),
    }
    cursor = x
    for char in text:
        glyph = glyphs.get(char)
        if glyph:
            for row, line in enumerate(glyph):
                for col, bit in enumerate(line):
                    if bit == "1":
                        draw.point((cursor + col, y + row), fill=rgba(color))
        cursor += 4


def save(image: Image.Image, group: str, name: str) -> None:
    path = TEX / group / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def load_src(relative: str) -> Image.Image:
    """Load a vendored source texture (see docs/THIRD_PARTY_TEXTURES.md)."""
    return Image.open(SRC / relative).convert("RGBA")


def frame16(image: Image.Image) -> Image.Image:
    """Reduce a source texture to a single 16x16 frame.

    Animated strips (Mekanism machine fronts) keep their first frame; 32x32
    detail textures (multipart cables, Create spout) are box-reduced.
    """
    width, height = image.size
    if (width, height) == (16, 16):
        return image
    if height > width:
        return image.crop((0, 0, 16, 16))
    return image.resize((16, 16), Image.Resampling.NEAREST)


def duotone(image: Image.Image, dark: str, light: str) -> Image.Image:
    """Map source luminance onto a two-color ramp; alpha stays untouched."""
    low, high = rgba(dark)[:3], rgba(light)[:3]
    source = image.load()
    output = Image.new("RGBA", image.size)
    target = output.load()
    for y in range(image.height):
        for x in range(image.width):
            red, green, blue, alpha = source[x, y]
            luminance = (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0
            target[x, y] = (
                round(low[0] + (high[0] - low[0]) * luminance),
                round(low[1] + (high[1] - low[1]) * luminance),
                round(low[2] + (high[2] - low[2]) * luminance),
                alpha,
            )
    return output


def draw_cable(dark: str, base: str, light: str) -> Image.Image:
    """Original16x16 wire texture: diagonal strand weave with a highlight.

    Used for the MV gold cable (warm brass palette per the MV style rule);
    the LV copper cables keep their sourced IC2 textures."""
    def hexrgb(s: str) -> tuple[int, int, int]:
        return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))  # type: ignore[return-value]
    d, b, l = hexrgb(dark), hexrgb(base), hexrgb(light)
    img = Image.new("RGBA", (16, 16), d + (255,))
    px = img.load()
    for y in range(16):
        for x in range(16):
            band = (x + y * 2) % 10
            c = l if band < 3 else b if band < 7 else d
            n = (_noise(x, y, 7) - 128) // 16
            px[x, y] = (max(0, min(255, c[0] + n)), max(0, min(255, c[1] + n)),
                        max(0, min(255, c[2] + n)), 255)
    return img


def draw_transformer_face(kind: str) -> Image.Image:
    """Original16x16 transformer faces: warm steel panel with brass accents.

    kind is 'front' (MV terminal), 'side' (bolted panel) or 'top'."""
    base = (0x7E, 0x86, 0x8C)
    dark = (0x4A, 0x50, 0x55)
    light = (0xB9, 0xC0, 0xC5)
    brass = (0xC9, 0x9A, 0x34)
    brass_d = (0x8A, 0x6A, 0x1F)
    orange = (0xD9, 0x8A, 0x33)
    img = Image.new("RGBA", (16, 16), dark + (255,))
    px = img.load()
    for y in range(1, 15):
        for x in range(1, 15):
            c = base
            if x == 1 or y == 1:
                c = light
            if x == 14 or y == 14:
                c = dark
            px[x, y] = c + (255,)
    if kind == "front":
        for y in range(16):
            for x in range(16):
                d2 = (x - 7.5) ** 2 + (y - 7.5) ** 2
                if d2 <= 20:
                    px[x, y] = brass + (255,)
                elif d2 <= 34:
                    px[x, y] = brass_d + (255,)
                if d2 <= 6:
                    px[x, y] = dark + (255,)
        for x in range(3, 13):
            px[x, 13] = orange + (255,)
    elif kind == "side":
        for bx, by in ((4, 4), (11, 4), (4, 11), (11, 11)):
            px[bx, by] = brass + (255,)
            px[bx + 1, by] = brass_d + (255,)
        for x in range(2, 14):
            px[x, 8] = dark + (255,)
    else:
        for x in range(3, 13):
            px[x, 3] = light + (255,)
            px[x, 12] = dark + (255,)
        for y in range(3, 13):
            px[3, y] = light + (255,)
            px[12, y] = dark + (255,)
        for i in range(6, 10):
            px[i, 8] = brass + (255,)
            px[8, i] = brass + (255,)
    return img


def draw_mfe_front(lit: bool) -> Image.Image:
    """Original16x16 MFE face: warm steel panel, brass frame, charge window."""
    base = (0x7E, 0x86, 0x8C)
    dark = (0x4A, 0x50, 0x55)
    light = (0xB9, 0xC0, 0xC5)
    brass = (0xC9, 0x9A, 0x34)
    brass_d = (0x8A, 0x6A, 0x1F)
    win = (0x2A, 0x2E, 0x31)
    glow = (0xD9, 0x8A, 0x33)
    glow_l = (0xF4, 0xBC, 0x72)
    img = Image.new("RGBA", (16, 16), dark + (255,))
    px = img.load()
    for y in range(1, 15):
        for x in range(1, 15):
            c = base
            if x == 1 or y == 1:
                c = light
            if x == 14 or y == 14:
                c = dark
            px[x, y] = c + (255,)
    for x in range(2, 14):
        px[x, 2] = brass + (255,)
        px[x, 13] = brass_d + (255,)
    for y in range(2, 14):
        px[2, y] = brass + (255,)
        px[13, y] = brass_d + (255,)
    for y in range(5, 11):
        for x in range(4, 12):
            px[x, y] = win + (255,)
    if lit:
        for y in range(6, 10):
            for x in range(5, 11):
                px[x, y] = glow + (255,)
        for x in range(6, 10):
            px[x, 7] = glow_l + (255,)
            px[x, 8] = glow_l + (255,)
    else:
        for x in range(5, 11, 2):
            px[x, 7] = dark + (255,)
    return img


def draw_geothermal_front() -> Image.Image:
    """Original16x16 geothermal face: steel panel with a molten lava window."""
    base = (0x7E, 0x86, 0x8C)
    dark = (0x4A, 0x50, 0x55)
    light = (0xB9, 0xC0, 0xC5)
    brass = (0xC9, 0x9A, 0x34)
    brass_d = (0x8A, 0x6A, 0x1F)
    img = Image.new("RGBA", (16, 16), dark + (255,))
    px = img.load()
    for y in range(1, 15):
        for x in range(1, 15):
            c = base
            if x == 1 or y == 1:
                c = light
            if x == 14 or y == 14:
                c = dark
            px[x, y] = c + (255,)
    # Brass window frame.
    for x in range(2, 14):
        px[x, 3] = brass + (255,)
        px[x, 12] = brass_d + (255,)
    for y in range(3, 13):
        px[2, y] = brass + (255,)
        px[13, y] = brass_d + (255,)
    # Molten window with deterministic speckle.
    for y in range(4, 12):
        for x in range(3, 13):
            n = _noise(x, y, 21)
            if n < 60:
                c = (0xA8, 0x3A, 0x10)
            elif n < 150:
                c = (0xE8, 0x74, 0x2A)
            else:
                c = (0xF4, 0xBC, 0x72)
            px[x, y] = c + (255,)
    return img


def draw_solar_top() -> Image.Image:
    """Original16x16 photovoltaic top: dark blue cell grid, brass frame."""
    cell = (0x1B, 0x2A, 0x4A)
    cell_l = (0x2E, 0x44, 0x70)
    grid = (0x0E, 0x17, 0x30)
    brass = (0xC9, 0x9A, 0x34)
    brass_d = (0x8A, 0x6A, 0x1F)
    img = Image.new("RGBA", (16, 16), grid + (255,))
    px = img.load()
    for y in range(2, 14):
        for x in range(2, 14):
            if x % 4 == 2 or y % 4 == 2:
                px[x, y] = grid + (255,)
            else:
                n = _noise(x, y, 33)
                c = cell_l if n > 170 else cell
                px[x, y] = c + (255,)
    for i in range(1, 15):
        px[i, 1] = brass + (255,)
        px[i, 14] = brass_d + (255,)
        px[1, i] = brass + (255,)
        px[14, i] = brass_d + (255,)
    return img


# Glyph pixel maps for the MV machine faces (window area x4..11, y4..11).
MV_GLYPHS = {
    "gear": [(8, 4), (7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (4, 8), (11, 8),
             (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10), (8, 11)],
    "press": [(8, 5), (8, 6), (8, 7), (6, 8), (7, 8), (8, 8), (9, 8), (10, 8),
              (7, 9), (8, 9), (9, 9), (8, 10)],
    "drop": [(8, 5), (7, 6), (8, 6), (9, 6), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7),
             (6, 8), (7, 8), (8, 8), (9, 8), (10, 8), (7, 9), (8, 9), (9, 9), (8, 10)],
    "coil": [(5, 6), (6, 7), (7, 6), (8, 7), (9, 6), (10, 7),
             (5, 9), (6, 8), (7, 9), (8, 8), (9, 9), (10, 8)],
    "flame": [(8, 4), (7, 5), (8, 5), (9, 5), (7, 6), (8, 6), (9, 6),
              (6, 7), (7, 7), (9, 7), (10, 7), (6, 8), (7, 8), (8, 8), (9, 8), (10, 8),
              (7, 9), (8, 9), (9, 9), (8, 10)],
    "hammer": [(4, 5), (5, 5), (6, 5), (7, 5), (8, 5), (9, 5), (10, 5), (11, 5),
               (4, 6), (7, 6), (8, 6), (11, 6), (7, 7), (8, 7), (7, 8), (8, 8),
               (7, 9), (8, 9), (7, 10), (8, 10)],
    "bubble": [(5, 8), (6, 7), (7, 8), (7, 9), (6, 10), (5, 9),
               (8, 6), (10, 6), (9, 5), (9, 7),
               (11, 10)],
    "spin": [(8, 4), (8, 5), (8, 6),
             (4, 8), (5, 8), (6, 8),
             (10, 8), (11, 8),
             (8, 10), (8, 11),
             (5, 5), (11, 5), (5, 11), (11, 11)],
    "port": [(6, 6), (7, 6), (8, 6), (9, 6),
             (6, 7), (9, 7),
             (6, 8), (9, 8),
             (6, 9), (7, 9), (8, 9), (9, 9),
             (7, 7), (8, 7), (7, 8), (8, 8)],
    "steam": [(7, 5), (8, 5), (9, 5),
              (6, 6), (7, 6), (8, 6), (9, 6), (10, 6),
              (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (11, 7),
              (6, 8), (7, 8), (8, 8), (9, 8), (10, 8),
              (7, 9), (8, 9), (9, 9),
              (8, 10)],
}


def draw_mv_front(glyph: str, lit: bool) -> Image.Image:
    """Original16x16 MV machine face: warm steel, brass frame, glyph window.

    The window glows when the machine is lit; the glyph itself is brass on
    the dark variant and hot-white on the lit one."""
    base = (0x7E, 0x86, 0x8C)
    dark = (0x4A, 0x50, 0x55)
    light = (0xB9, 0xC0, 0xC5)
    brass = (0xC9, 0x9A, 0x34)
    brass_d = (0x8A, 0x6A, 0x1F)
    win_dark = (0x2A, 0x2E, 0x31)
    win_lit = (0xD9, 0x8A, 0x33)
    glyph_off = brass
    glyph_on = (0xF4, 0xBC, 0x72)
    img = Image.new("RGBA", (16, 16), dark + (255,))
    px = img.load()
    for y in range(1, 15):
        for x in range(1, 15):
            c = base
            if x == 1 or y == 1:
                c = light
            if x == 14 or y == 14:
                c = dark
            px[x, y] = c + (255,)
    for x in range(2, 14):
        px[x, 2] = brass + (255,)
        px[x, 13] = brass_d + (255,)
    for y in range(2, 14):
        px[2, y] = brass + (255,)
        px[13, y] = brass_d + (255,)
    window = win_lit if lit else win_dark
    for y in range(4, 12):
        for x in range(4, 12):
            px[x, y] = window + (255,)
    glyph = glyph_on if lit else glyph_off
    for x, y in MV_GLYPHS[glyph if glyph in MV_GLYPHS else "gear"]:
        px[x, y] = glyph + (255,)
    return img


def draw_bronze_boiler_front(lit: bool) -> Image.Image:
    """Original16x16 Bronze Boiler face: iron firebox, bronze bands, coal glow."""
    img = Image.new("RGBA", (16, 16), (0x2A, 0x2E, 0x31, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = (0x4A, 0x50, 0x55)
            if x == 0 or y == 0:
                c = (0x7E, 0x86, 0x8C)
            if x == 15 or y == 15:
                c = (0x2A, 0x2E, 0x31)
            px[x, y] = c + (255,)
    for x in range(16):
        px[x, 2] = (0xB0, 0x8D, 0x57, 255)
        px[x, 3] = (0x8C, 0x6A, 0x3F, 255)
        px[x, 12] = (0x8C, 0x6A, 0x3F, 255)
        px[x, 13] = (0x6B, 0x4E, 0x2C, 255)
    for y in range(4, 12):
        px[2, y] = (0xB0, 0x8D, 0x57, 255)
        px[13, y] = (0x6B, 0x4E, 0x2C, 255)
    for y in range(5, 12):
        for x in range(5, 11):
            px[x, y] = (0x1C, 0x1A, 0x18, 255)
    coals = [(6, 9), (7, 9), (8, 9), (9, 9), (6, 10), (7, 10), (8, 10), (9, 10), (7, 8), (8, 8)]
    for x, y in coals:
        px[x, y] = (0xD9, 0x6A, 0x2B, 255) if lit else (0x5A, 0x3A, 0x28, 255)
    for x, y in ((7, 9), (8, 9), (7, 10)):
        px[x, y] = (0xFF, 0xB0, 0x4A, 255) if lit else (0x6B, 0x4E, 0x2C, 255)
    if lit:
        for x, y in ((8, 9), (8, 10)):
            px[x, y] = (0xFF, 0xEC, 0x8C, 255)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        px[x, y] = (0xE0, 0xC0, 0x8A, 255)
    for x in range(4, 12):
        px[x, 4] = (0x8C, 0x6A, 0x3F, 255)
        px[x, 11] = (0x6B, 0x4E, 0x2C, 255)
    return img


def make_block_textures() -> None:
    direct = {
        "tin_ore": "mekanism/block/tin_ore.png",
        "deepslate_tin_ore": "mekanism/block/deepslate_tin_ore.png",
        "tin_block": "mekanism/block/block_tin.png",
        "bronze_block": "mekanism/block/block_bronze.png",
        "coal_block": "vanilla/blocks/coal_block.png",
        "basic_machine_casing": "ic2/block/general/machine_side.png",
        "machine_side": "ic2/block/general/machine_side.png",
        "machine_top": "ic2/block/general/machine_top.png",
        "machine_bottom": "ic2/block/general/machine_bottom.png",
    }
    for name, source in direct.items():
        save(frame16(load_src(source)), "block", name)
    # Gelwood: vanilla wood recolored through the Voltworks duotone ramp.
    for name, source, dark, light in (
        ("gelwood_log", "vanilla/blocks/dark_oak_log.png", "#3E2C1E", "#9A7148"),
        ("gelwood_log_top", "vanilla/blocks/dark_oak_log_top.png", "#513A2A", "#C29A6C"),
        ("gelwood_leaves", "vanilla/blocks/oak_leaves.png", "#1E432E", "#6B9455"),
        ("gelwood_sapling", "vanilla/blocks/oak_sapling.png", "#2E553A", "#70B060"),
    ):
        save(duotone(load_src(source), dark, light), "block", name)
    # Cables: IC2 copper cable block textures — bare conductor and the
    # default white-insulated variant (IC2 blockstate default color).
    for name, source in (
        ("copper_cable", "ic2/block/wiring/copper_cable_0.png"),
        ("insulated_cable", "ic2/block/wiring/copper_cable_1_white.png"),
    ):
        save(frame16(load_src(source)), "block", name)
    # MV gold cable: original procedural art (warm brass conductor, orange
    # rubber double insulation) — the MV palette rule forbids reusing art.
    save(draw_cable("#6E5312", "#C99A34", "#F0D07A"), "block", "gold_cable")
    save(draw_cable("#8A4E14", "#D98A33", "#F4BC72"), "block", "insulated_gold_cable")
    save(draw_transformer_face("front"), "block", "transformer_front")
    save(draw_transformer_face("side"), "block", "transformer_side")
    save(draw_transformer_face("top"), "block", "transformer_top")
    # Machine fronts: IC2 processing/generator faces with their active
    # variants — the same machine lineup this mod implements.
    fronts = {
        "electric_furnace": ("ic2/block/machine/electric_furnace_front.png",
                             "ic2/block/machine/electric_furnace_front_active.png"),
        "macerator": ("ic2/block/machine/macerator_front.png",
                      "ic2/block/machine/macerator_front_active.png"),
        "extractor": ("ic2/block/machine/extractor_front.png",
                      "ic2/block/machine/extractor_front_active.png"),
        "compressor": ("ic2/block/machine/compressor_front.png",
                       "ic2/block/machine/compressor_front_active.png"),
        "solid_fuel_generator": ("ic2/block/machine/generator_front.png",
                                 "ic2/block/machine/generator_front_active.png"),
    }
    for kind, (off, on) in fronts.items():
        save(frame16(load_src(off)), "block", f"{kind}_front_off")
        save(frame16(load_src(on)), "block", f"{kind}_front_on")
    # BatBox: IC2 ships a single batbox face without an active variant, so
    # the off and on states share that texture.
    batbox_face = frame16(load_src("ic2/block/machine/batbox_front.png"))
    save(batbox_face, "block", "batbox_front_off")
    save(batbox_face, "block", "batbox_front_on")
    # MFE: original procedural face (MV warm steel + brass charge window).
    save(draw_mfe_front(lit=False), "block", "mfe_front_off")
    save(draw_mfe_front(lit=True), "block", "mfe_front_on")
    save(draw_geothermal_front(), "block", "geothermal_front")
    for kind, name in (("gear", "mv_macerator"), ("press", "mv_compressor"), ("drop", "mv_extractor"),
                       ("coil", "mv_electric_furnace"), ("flame", "electric_blast_furnace"),
                       ("hammer", "metal_former"), ("steam", "steel_boiler"),
                       ("bubble", "electrolyzer"), ("spin", "centrifuge"),
                       ("flame", "industrial_blast_furnace"), ("gear", "ore_grinder"),
                       ("drop", "steel_tank"), ("steam", "large_steam_turbine"),
                       ("port", "multiblock_hatch")):
        save(draw_mv_front(kind, lit=False), "block", f"{name}_front_off")
        save(draw_mv_front(kind, lit=True), "block", f"{name}_front_on")
    save(draw_bronze_boiler_front(lit=False), "block", "bronze_boiler_front_off")
    save(draw_bronze_boiler_front(lit=True), "block", "bronze_boiler_front_on")
    save(draw_solar_top(), "block", "solar_top")
    # MV world/material blocks: original procedural art (warm steel direction).
    save(draw_ore("#D7DBE0", "#8F959B"), "block", "nickel_ore")
    save(draw_ore("#D7DBE0", "#8F959B", deep=True), "block", "deepslate_nickel_ore")
    save(draw_ore("#EDF2F6", "#A6B0B8"), "block", "aluminum_ore")
    save(draw_metal_block("#343A3F", "#7E868C", "#C2C9CE", "#22262A"), "block", "steel_block")
    save(draw_metal_block("#59636B", "#B4BEC6", "#E9EFF3", "#454E55"), "block", "aluminum_block")
    save(draw_mv_casing(), "block", "mv_machine_casing")
    save(draw_coil(), "block", "cupronickel_heating_coil")


def add_volume(image: Image.Image) -> Image.Image:
    """Deterministic texture pass: top-light gradient, subtle speckle and a
    darker bottom edge give dusts and plates depth without changing their
    silhouette. The pattern is a pure coordinate hash, so runs stay
    byte-identical."""
    image = image.copy()
    pixels = image.load()
    width, height = image.size
    for y in range(height):
        for x in range(width):
            red, green, blue, alpha = pixels[x, y]
            if alpha == 0:
                continue
            gradient = 1.12 - 0.24 * (y / max(1, height - 1))
            gradient += 0.06 - 0.12 * (x / max(1, width - 1))
            speckle = 1.0 + (((x * 73 + y * 151 + x * y * 17) % 11) - 5) * 0.014
            factor = gradient * speckle
            if y >= height - 2:
                factor *= 0.82
            pixels[x, y] = (
                max(0, min(255, round(red * factor))),
                max(0, min(255, round(green * factor))),
                max(0, min(255, round(blue * factor))),
                alpha,
            )
    return image


def draw_ingot(dark: str, base: str, light: str, edge: str) -> Image.Image:
    """Original JAPPA-flavoured ingot: three visible faces at a ~45 degree
    view with crisp bevels and a top highlight (no flat horizontal brick)."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    # Top face (parallelogram), front face, right face.
    draw.polygon([(4, 5), (9, 3), (14, 6), (9, 8)], fill=rgba(light))
    draw.polygon([(4, 5), (9, 8), (9, 14), (4, 11)], fill=rgba(base))
    draw.polygon([(9, 8), (14, 6), (14, 12), (9, 14)], fill=rgba(dark))
    # Outline and bevels.
    draw.line([(4, 5), (9, 3), (14, 6), (14, 12), (9, 14), (4, 11), (4, 5)],
              fill=rgba(edge), width=1)
    draw.line([(5, 5), (9, 4), (13, 6)], fill=rgba("#FFFFFF"), width=1)
    draw.line([(5, 10), (9, 13)], fill=rgba(edge), width=1)
    return image


def draw_tree_tap() -> Image.Image:
    """Original wooden spout: a log saddle with a channel and a downspout."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    wood_edge, wood_dark, wood, wood_light = "#3E2C1E", "#5D4429", "#7A5A38", "#A87C4E"
    # Saddle block.
    draw.rectangle((2, 3, 12, 8), fill=rgba(wood), outline=rgba(wood_edge))
    draw.line([(3, 4), (11, 4)], fill=rgba(wood_light))
    # Carved channel.
    draw.rectangle((4, 5, 10, 7), fill=rgba(wood_dark))
    draw.line([(4, 5), (10, 5)], fill=rgba("#2E2116"))
    # Downspout on the right.
    draw.rectangle((10, 8, 13, 13), fill=rgba(wood), outline=rgba(wood_edge))
    draw.line([(11, 9), (11, 12)], fill=rgba(wood_light))
    draw.rectangle((11, 13, 12, 14), fill=rgba("#2E2116"))
    # Grain accents.
    draw.point((5, 4), fill=rgba(wood_dark))
    draw.point((8, 7), fill=rgba(wood_light))
    return image


def draw_mining_drill(diamond: bool) -> Image.Image:
    """Original electric drill sprite; the diamond variant gets a crystal bit."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    steel_edge, steel_dark, steel, steel_light = "#263238", "#455A64", "#78909A", "#B0BEC5"
    body_top = "#5C8FD6" if diamond else "#6E9EAA"
    draw.rectangle((5, 2, 10, 9), fill=rgba(steel), outline=rgba(steel_edge))
    draw.line([(6, 3), (9, 3)], fill=rgba(steel_light))
    draw.rectangle((6, 4, 9, 6), fill=rgba(body_top))
    draw.point((7, 5), fill=rgba("#D4E5D8"))
    draw.rectangle((5, 8, 10, 9), fill=rgba("#C98550"))
    # Chuck and bit.
    draw.rectangle((6, 10, 9, 11), fill=rgba(steel_dark), outline=rgba(steel_edge))
    bit = "#4AEDD9" if diamond else steel_light
    draw.polygon([(6, 12), (9, 12), (8, 15), (7, 15)], fill=rgba(bit),
                 outline=rgba(steel_edge))
    if diamond:
        draw.point((7, 13), fill=rgba("#FFFFFF"))
    return image


def draw_chainsaw() -> Image.Image:
    """Original electric chainsaw: bar with teeth and an orange motor body."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, dark = "#263238", "#8D4A22"
    # Guide bar with chain teeth.
    draw.rectangle((1, 6, 9, 9), fill=rgba("#90A4AE"), outline=rgba(edge))
    for x in range(1, 10, 2):
        draw.point((x, 5), fill=rgba("#CFD8DC"))
        draw.point((x, 10), fill=rgba("#78909A"))
    draw.line([(2, 7), (8, 7)], fill=rgba("#CFD8DC"))
    # Motor body and handle.
    draw.rectangle((9, 4, 14, 11), fill=rgba("#E07B39"), outline=rgba(edge))
    draw.line([(10, 5), (13, 5)], fill=rgba("#F5A25F"))
    draw.rectangle((10, 7, 12, 9), fill=rgba(dark))
    draw.rectangle((11, 2, 13, 4), fill=rgba("#455A64"), outline=rgba(edge))
    draw.point((12, 8), fill=rgba("#FFD54F"))
    return image


def draw_wire_cutters() -> Image.Image:
    """Original cutting pliers: steel jaws, copper pivot, orange grips."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge = "#263238"
    # Jaws.
    draw.polygon([(4, 2), (7, 2), (8, 6), (6, 7), (4, 5)], fill=rgba("#90A4AE"),
                 outline=rgba(edge))
    draw.polygon([(11, 2), (8, 2), (7, 6), (9, 7), (11, 5)], fill=rgba("#B0BEC5"),
                 outline=rgba(edge))
    # Pivot.
    draw.rectangle((7, 6, 9, 8), fill=rgba("#C98550"), outline=rgba(edge))
    draw.point((8, 7), fill=rgba("#F0C08A"))
    # Handles with grips.
    draw.line([(7, 9), (5, 14)], fill=rgba("#78909A"), width=2)
    draw.line([(9, 9), (11, 14)], fill=rgba("#78909A"), width=2)
    draw.line([(5, 12), (5, 14)], fill=rgba("#E07B39"), width=2)
    draw.line([(11, 12), (11, 14)], fill=rgba("#E07B39"), width=2)
    return image


def draw_soft_mallet() -> Image.Image:
    """Original rubber-faced wooden mallet."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, wood, wood_light, wood_dark = "#3E2C1E", "#7A5A38", "#A87C4E", "#5D4429"
    # Head with rubber faces.
    draw.rectangle((3, 3, 12, 7), fill=rgba(wood), outline=rgba(edge))
    draw.line([(4, 4), (11, 4)], fill=rgba(wood_light))
    draw.rectangle((2, 3, 3, 7), fill=rgba("#263238"), outline=rgba(edge))
    draw.rectangle((12, 3, 13, 7), fill=rgba("#263238"), outline=rgba(edge))
    # Handle.
    draw.rectangle((7, 8, 8, 14), fill=rgba(wood), outline=rgba(edge))
    draw.line([(7, 9), (7, 13)], fill=rgba(wood_light))
    draw.point((8, 12), fill=rgba(wood_dark))
    return image


def draw_multi_tool() -> Image.Image:
    """Original multi-tool: steel body, teal display, four mode LEDs."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, body, body_light = "#1B2932", "#455A64", "#78909A"
    draw.rectangle((5, 2, 10, 13), fill=rgba(body), outline=rgba(edge))
    draw.line([(6, 3), (9, 3)], fill=rgba(body_light))
    draw.rectangle((6, 4, 9, 6), fill=rgba("#2E4A5C"))
    draw.point((7, 5), fill=rgba("#83C99A"))
    # Mode LEDs: drill, saw, wrench, cutters.
    for index, color in enumerate(("#5C8FD6", "#E0A32E", "#62B982", "#D94B3D")):
        draw.point((6 + index, 8), fill=rgba(color))
    draw.rectangle((6, 10, 9, 11), fill=rgba("#C98550"))
    draw.polygon([(6, 13), (9, 13), (8, 15), (7, 15)], fill=rgba("#B0BEC5"),
                 outline=rgba(edge))
    return image


def draw_batpack() -> Image.Image:
    """Original accumulator backpack plate with four charged cells."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, plate = "#1B2932", "#2E3B42"
    draw.rectangle((3, 2, 12, 14), fill=rgba(plate), outline=rgba(edge))
    # Shoulder straps.
    draw.rectangle((1, 3, 2, 11), fill=rgba("#455A64"), outline=rgba(edge))
    draw.rectangle((13, 3, 14, 11), fill=rgba("#455A64"), outline=rgba(edge))
    # Cells.
    for x0, y0 in ((4, 3), (8, 3), (4, 8), (8, 8)):
        draw.rectangle((x0, y0, x0 + 3, y0 + 3), fill=rgba("#62B982"),
                       outline=rgba(edge))
        draw.line([(x0 + 1, y0 + 1), (x0 + 2, y0 + 1)], fill=rgba("#A5D6B4"))
    # Charge bolt.
    draw.polygon([(8, 12), (6, 13), (7, 13), (6, 14), (9, 12), (8, 12)],
                 fill=rgba("#E0A32E"))
    return image


def px(img: Image.Image, x: int, y: int, color: str, w: int = 1, h: int = 1) -> None:
    for dy in range(h):
        for dx in range(w):
            img.putpixel((x + dx, y + dy), rgba(color))


def draw_mining_laser() -> Image.Image:
    """Hand-held beam emitter: steel body, brass band, red-hot lens."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px(img, 2, 7, "#3A4147", 9, 4)
    px(img, 3, 8, "#5C666E", 7, 1)
    px(img, 3, 9, "#2C3237", 7, 1)
    px(img, 2, 7, "#22272B", 9, 1)
    px(img, 2, 10, "#1A1E22", 9, 1)
    px(img, 4, 11, "#2C3237", 3, 3)
    px(img, 4, 11, "#4A5157", 1, 2)
    px(img, 8, 7, "#B08D3F", 1, 4)
    px(img, 8, 7, "#DDBB66", 1, 1)
    px(img, 11, 6, "#7A2A20", 3, 6)
    px(img, 12, 7, "#FF5A3C", 2, 4)
    px(img, 12, 8, "#FFC9B0", 1, 1)
    px(img, 3, 6, "#5C666E", 5, 1)
    return img


def draw_jetpack() -> Image.Image:
    """Twin fuel tanks with straps and glowing nozzles."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px(img, 3, 3, "#3A4147", 4, 9)
    px(img, 9, 3, "#3A4147", 4, 9)
    px(img, 3, 3, "#5C666E", 4, 1)
    px(img, 9, 3, "#5C666E", 4, 1)
    px(img, 4, 5, "#7E8C8C", 1, 6)
    px(img, 10, 5, "#7E8C8C", 1, 6)
    px(img, 3, 7, "#B03A2E", 4, 1)
    px(img, 9, 7, "#B03A2E", 4, 1)
    px(img, 7, 4, "#22272B", 2, 8)
    px(img, 7, 4, "#4A5157", 1, 8)
    px(img, 4, 12, "#22272B", 2, 2)
    px(img, 10, 12, "#22272B", 2, 2)
    px(img, 4, 14, "#E0A32E", 2, 1)
    px(img, 10, 14, "#E0A32E", 2, 1)
    px(img, 4, 2, "#B08D3F", 2, 1)
    px(img, 10, 2, "#B08D3F", 2, 1)
    return img


def draw_lappack() -> Image.Image:
    """Heavy accumulator back: four charge cells behind a grille."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px(img, 2, 2, "#22272B", 12, 12)
    px(img, 3, 3, "#3A4147", 10, 10)
    px(img, 3, 3, "#5C666E", 10, 1)
    px(img, 3, 12, "#1A1E22", 10, 1)
    px(img, 5, 1, "#2C3237", 2, 3)
    px(img, 9, 1, "#2C3237", 2, 3)
    for cx, cy, col in ((4, 4, "#55C77A"), (9, 4, "#55C77A"), (4, 9, "#E0A32E"), (9, 9, "#D94B3D")):
        px(img, cx, cy, "#101316", 3, 3)
        px(img, cx + 1, cy + 1, col, 1, 1)
    px(img, 2, 5, "#4A5157", 1, 6)
    px(img, 13, 5, "#4A5157", 1, 6)
    return img


def draw_nano(kind: str) -> Image.Image:
    """Carbon-weave Nano Suit pieces with an orange trim."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    dark, base, trim = "#12151A", "#1F2530", "#FF8A2B"
    if kind == "helmet":
        px(img, 4, 3, base, 8, 6)
        px(img, 5, 2, base, 6, 1)
        px(img, 4, 3, "#2A3240", 8, 1)
        px(img, 5, 6, dark, 6, 2)
        px(img, 6, 6, trim, 4, 1)
        px(img, 4, 8, dark, 2, 2)
        px(img, 10, 8, dark, 2, 2)
        px(img, 4, 9, base, 8, 1)
    elif kind == "chestplate":
        px(img, 3, 3, base, 10, 9)
        px(img, 3, 3, "#2A3240", 10, 1)
        px(img, 2, 4, base, 1, 5)
        px(img, 13, 4, base, 1, 5)
        px(img, 7, 4, trim, 2, 5)
        px(img, 5, 10, dark, 6, 2)
        px(img, 3, 11, dark, 10, 1)
    elif kind == "leggings":
        px(img, 4, 2, base, 8, 4)
        px(img, 4, 6, base, 3, 8)
        px(img, 9, 6, base, 3, 8)
        px(img, 4, 2, "#2A3240", 8, 1)
        px(img, 7, 7, trim, 2, 2)
        px(img, 4, 13, dark, 3, 1)
        px(img, 9, 13, dark, 3, 1)
    else:
        px(img, 3, 8, base, 4, 5)
        px(img, 9, 8, base, 4, 5)
        px(img, 3, 8, "#2A3240", 4, 1)
        px(img, 9, 8, "#2A3240", 4, 1)
        px(img, 3, 12, dark, 4, 1)
        px(img, 9, 12, dark, 4, 1)
        px(img, 3, 13, trim, 4, 1)
        px(img, 9, 13, trim, 4, 1)
    px(img, 4, 4, "#39414F", 1, 1)
    return img


def draw_ore_scanner() -> Image.Image:
    """Original handheld scanner: dark body, teal screen, antenna."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, body = "#1B2932", "#37474F"
    draw.rectangle((4, 3, 11, 13), fill=rgba(body), outline=rgba(edge))
    # Antenna.
    draw.line([(10, 1), (10, 3)], fill=rgba("#90A4AE"))
    draw.point((10, 0), fill=rgba("#D94B3D"))
    # Screen with a sweep line and blip.
    draw.rectangle((5, 4, 10, 8), fill=rgba("#2E4A5C"), outline=rgba(edge))
    draw.line([(6, 7), (9, 7)], fill=rgba("#62B982"))
    draw.point((8, 5), fill=rgba("#83C99A"))
    # Buttons.
    for x in (5, 7, 9):
        draw.point((x, 10), fill=rgba("#90A4AE"))
    draw.point((5, 11), fill=rgba("#E0A32E"))
    draw.point((7, 11), fill=rgba("#D94B3D"))
    return image


def draw_manual() -> Image.Image:
    """Original guidebook: teal cover, copper corner, diamond emblem."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, cover, spine = "#101820", "#2E4A5C", "#1E3440"
    draw.rectangle((3, 2, 12, 14), fill=rgba(cover), outline=rgba(edge))
    draw.rectangle((3, 2, 4, 14), fill=rgba(spine))
    draw.rectangle((12, 3, 13, 13), fill=rgba("#E8E0CC"))
    draw.rectangle((3, 2, 6, 4), fill=rgba("#C98550"))
    # Diamond emblem.
    for x, y in ((7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8)):
        draw.point((x, y), fill=rgba("#D4E5D8"))
    draw.point((7, 7), fill=rgba("#FFFFFF"))
    return image


def draw_upgrade_card(kind: str) -> Image.Image:
    """Original upgrade module cards: blue overclocker, amber energy cell."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    edge, card = "#1B2932", "#37474F"
    draw.rectangle((3, 3, 12, 13), fill=rgba(card), outline=rgba(edge))
    # Gold contacts.
    for x in range(4, 12, 2):
        draw.line([(x, 12), (x + 1, 12)], fill=rgba("#E0A32E"))
    if kind == "overclocker":
        # Double chevron.
        draw.line([(5, 6), (7, 8), (5, 10)], fill=rgba("#5C8FD6"), width=1)
        draw.line([(8, 6), (10, 8), (8, 10)], fill=rgba("#81C0F0"), width=1)
    else:
        # Lightning bolt.
        draw.polygon([(8, 4), (6, 8), (7, 8), (6, 11), (9, 7), (8, 7), (9, 4)],
                     fill=rgba("#E0A32E"))
        draw.point((8, 5), fill=rgba("#FFD98A"))
    return image


def _noise(x: int, y: int, seed: int = 0) -> int:
    """Deterministic per-pixel hash so textures are byte-stable across runs."""
    value = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    return (value ^ (value >> 13)) & 0xFFFFFFFF


def draw_ore(light: str, dark: str, deep: bool = False) -> Image.Image:
    """Original ore texture: procedural stone base with clustered mineral speckles."""
    if deep:
        bases = ("#26282C", "#33363B", "#43474D")
    else:
        bases = ("#6E6E6E", "#8A8A8A", "#A3A3A3")
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    for y in range(16):
        for x in range(16):
            draw.point((x, y), fill=rgba(bases[_noise(x, y, 3) % len(bases)]))
    clusters = ((3, 4), (10, 3), (6, 10), (12, 11), (4, 13), (13, 6))
    for index, (cx, cy) in enumerate(clusters):
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if _noise(cx + dx, cy + dy, index) % 5 != 0:
                draw.point((cx + dx, cy + dy), fill=rgba(light))
        draw.point((cx + 1, cy + 1), fill=rgba(dark))
        if index % 2 == 0:
            draw.point((cx - 1, cy), fill=rgba(dark))
    return image


def draw_metal_block(dark: str, base: str, light: str, edge: str) -> Image.Image:
    """Original storage block: beveled metal slab with corner rivets."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 15, 15), fill=rgba(edge))
    draw.rectangle((1, 1, 14, 14), fill=rgba(base))
    draw.line([(2, 2), (13, 2)], fill=rgba(light))
    draw.line([(2, 3), (5, 3)], fill=rgba(light))
    draw.line([(2, 13), (13, 13)], fill=rgba(dark))
    draw.line([(13, 3), (13, 12)], fill=rgba(dark))
    for rx, ry in ((3, 3), (12, 3), (3, 12), (12, 12)):
        draw.point((rx, ry), fill=rgba(light))
        draw.point((rx, ry + 1), fill=rgba(dark))
    return image


def draw_mv_casing() -> Image.Image:
    """MV casing: warm steel grey with orange-brass accents (vs the LV teal)."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 15, 15), fill=rgba("#2E3134"))
    draw.rectangle((1, 1, 14, 14), fill=rgba("#6B7075"))
    draw.line([(2, 2), (13, 2)], fill=rgba("#9AA0A6"))
    draw.rectangle((2, 4, 13, 8), fill=rgba("#7C8288"))
    draw.line([(2, 4), (13, 4)], fill=rgba("#8E959B"))
    draw.rectangle((2, 10, 13, 12), fill=rgba("#D2832F"))
    draw.line([(2, 10), (13, 10)], fill=rgba("#E8A94B"))
    draw.line([(2, 12), (13, 12)], fill=rgba("#9A5B1E"))
    for bx, by in ((3, 6), (12, 6)):
        draw.point((bx, by), fill=rgba("#E8A94B"))
    for bx, by in ((3, 14), (12, 14)):
        draw.point((bx, by), fill=rgba("#4A4E52"))
    return image


def draw_coil() -> Image.Image:
    """Cupronickel heating coil: copper loops around a nickel core."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 15, 15), fill=rgba("#33261B"))
    for row in (2, 6, 10):
        draw.line([(2, row), (13, row)], fill=rgba("#C8752F"))
        draw.line([(2, row + 1), (13, row + 1)], fill=rgba("#E89B55"))
        draw.line([(2, row + 2), (13, row + 2)], fill=rgba("#8A4E1E"))
    for col in (4, 11):
        draw.line([(col, 1), (col, 14)], fill=rgba("#C9CDD1"))
        draw.line([(col + 1, 1), (col + 1, 14)], fill=rgba("#8F959B"))
    draw.rectangle((7, 4, 8, 5), fill=rgba("#E8A94B"))
    draw.rectangle((7, 12, 8, 13), fill=rgba("#E8A94B"))
    return image


def draw_dust(dark: str, base: str, light: str) -> Image.Image:
    """Powder pile with deterministic speckle shading."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    for y in range(6, 15):
        for x in range(1, 15):
            edge = y > 13 or x in (1, 14)
            roll = _noise(x, y, 11) % 10
            if edge and roll < 5:
                continue
            if y < 9 and roll < (9 - y) * 3:
                continue
            color = dark if (roll < 3 or y > 12) else light if roll > 8 else base
            draw.point((x, y), fill=rgba(color))
    for x in range(4, 12):
        draw.point((x, 5 + (_noise(x, 5, 12) % 2)), fill=rgba(base))
    return image


def draw_plate(dark: str, base: str, light: str) -> Image.Image:
    """Flat metal sheet with bevelled edges and a diagonal shine."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 2, 14, 13), fill=rgba(dark))
    draw.rectangle((1, 2, 14, 12), fill=rgba(base))
    draw.line([(2, 3), (13, 3)], fill=rgba(light))
    draw.line([(2, 4), (8, 4)], fill=rgba(light))
    draw.line([(2, 12), (13, 12)], fill=rgba(dark))
    for step in range(5):
        draw.point((4 + step, 9 - step), fill=rgba(light))
        draw.point((5 + step, 9 - step), fill=rgba(light))
    return image


def draw_raw(dark: str, base: str, light: str) -> Image.Image:
    """Raw ore lump straight out of the ground."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    blob = ((4, 5), (5, 4), (6, 4), (7, 4), (8, 4), (9, 5), (10, 6), (10, 7),
            (10, 8), (9, 9), (9, 10), (8, 11), (7, 11), (6, 11), (5, 10),
            (4, 9), (3, 8), (3, 7), (3, 6), (4, 6))
    for x, y in blob:
        draw.point((x, y), fill=rgba(dark))
        draw.point((x + 1, y + 1), fill=rgba(base))
    for x, y in ((5, 5), (6, 5), (5, 6), (7, 6), (8, 5), (6, 8), (8, 8)):
        draw.point((x, y), fill=rgba(light))
    return image


def draw_carbon(kind: str) -> Image.Image:
    """Carbon fibre/mesh/plate family in the original weave styling."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    if kind == "fiber":
        draw.rectangle((0, 0, 15, 15), fill=rgba("#17181B"))
        for y in range(1, 15, 3):
            for x in range(1, 15, 3):
                draw.line([(x, y), (x + 1, y + 1)], fill=rgba("#3D4046"))
                draw.point((x + 1, y), fill=rgba("#2E3136"))
    elif kind == "mesh":
        draw.rectangle((0, 0, 15, 15), fill=rgba("#141518"))
        for line in range(1, 16, 3):
            draw.line([(line, 1), (line, 14)], fill=rgba("#33363B"))
            draw.line([(1, line), (14, line)], fill=rgba("#33363B"))
            for cross in range(1, 16, 3):
                draw.point((line, cross), fill=rgba("#55595F"))
    else:
        draw.rectangle((0, 0, 15, 15), fill=rgba("#0E0F11"))
        draw.rectangle((1, 1, 14, 14), fill=rgba("#1B1D21"))
        for step in range(10):
            draw.point((3 + step, 12 - step), fill=rgba("#40444A"))
            draw.point((4 + step, 12 - step), fill=rgba("#2B2E33"))
        draw.line([(2, 2), (13, 2)], fill=rgba("#4A4E54"))
    return image


def draw_gold_wire() -> Image.Image:
    """Coiled gold wire for the MV cable chain."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((3, 2, 12, 13), fill=rgba("#8A6A10"))
    for y in range(3, 13, 2):
        draw.line([(4, y), (11, y)], fill=rgba("#F2C94C"))
        draw.point((4, y), fill=rgba("#FFF3B0"))
        draw.point((11, y + 1), fill=rgba("#B8860B"))
    draw.line([(7, 3), (7, 12)], fill=rgba("#FFF3B0"))
    draw.line([(8, 3), (8, 12)], fill=rgba("#D9A62A"))
    draw.rectangle((2, 4, 3, 11), fill=rgba("#B8860B"))
    draw.rectangle((12, 4, 13, 11), fill=rgba("#B8860B"))
    return image


def draw_wire(dark: str, main: str, light: str) -> Image.Image:
    """Coiled metal wire: same silhouette as the gold coil, own palette."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((3, 2, 12, 13), fill=rgba(dark))
    for y in range(3, 13, 2):
        draw.line([(4, y), (11, y)], fill=rgba(main))
        draw.point((4, y), fill=rgba(light))
        draw.point((11, y + 1), fill=rgba(dark))
    draw.line([(7, 3), (7, 12)], fill=rgba(light))
    draw.line([(8, 3), (8, 12)], fill=rgba(main))
    draw.rectangle((2, 4, 3, 11), fill=rgba(dark))
    draw.rectangle((12, 4, 13, 11), fill=rgba(dark))
    return image


def draw_rod(dark: str, main: str, light: str) -> Image.Image:
    """Straight metal rod: chamfered caps, bright highlight stripe."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((5, 1, 10, 3), fill=rgba(dark))
    draw.rectangle((5, 12, 10, 14), fill=rgba(dark))
    draw.rectangle((6, 3, 9, 12), fill=rgba(main))
    draw.line([(7, 3), (7, 12)], fill=rgba(light))
    draw.point((8, 4), fill=rgba(light))
    draw.point((8, 11), fill=rgba(dark))
    return image


def draw_fluid_still(dark: str, base: str, light: str) -> Image.Image:
    """Seamless16x16 still-fluid sheet: deterministic mottled cells."""
    image = Image.new("RGBA", (16, 16), rgba(base))
    px = image.load()
    for y in range(16):
        for x in range(16):
            v = (x * 7 + y * 13 + (x * y) % 5) % 11
            if v < 3:
                px[x, y] = rgba(dark)
            elif v > 8:
                px[x, y] = rgba(light)
    return image


def draw_fluid_flow(dark: str, base: str, light: str) -> Image.Image:
    """Seamless16x16 flowing-fluid sheet: horizontal streaks with a wave."""
    image = Image.new("RGBA", (16, 16), rgba(base))
    px = image.load()
    for y in range(16):
        wave = (y * 3) % 16
        for x in range(16):
            v = (x + wave) % 8
            if v < 2:
                px[x, y] = rgba(dark)
            elif v == 5:
                px[x, y] = rgba(light)
    return image


def draw_bucket(fluid_dark: str, fluid_main: str) -> Image.Image:
    """Iron bucket filled with the given fluid colour."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    # handle
    draw.arc((4, 1, 11, 8), 200, 340, fill=rgba("#8A9096"), width=1)
    # body
    draw.polygon([(3, 6), (12, 6), (11, 14), (4, 14)], fill=rgba("#9AA0A6"))
    draw.polygon([(4, 7), (11, 7), (10, 13), (5, 13)], fill=rgba(fluid_main))
    draw.line([(4, 7), (11, 7)], fill=rgba(fluid_dark))
    draw.line([(5, 8), (5, 12)], fill=rgba("#B8BEC4"))
    draw.line([(10, 8), (10, 12)], fill=rgba("#6E747A"))
    return image


def draw_adv_circuit() -> Image.Image:
    """Advanced circuit: green board, gold pads, black chip."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 1, 14, 14), fill=rgba("#123B22"))
    draw.rectangle((2, 2, 13, 13), fill=rgba("#2E7D46"))
    draw.line([(2, 2), (13, 2)], fill=rgba("#47A263"))
    for px, py in ((3, 3), (12, 3), (3, 12), (12, 12)):
        draw.rectangle((px, py, px + 1, py + 1), fill=rgba("#F2C94C"))
    draw.rectangle((5, 5, 10, 10), fill=rgba("#17181B"))
    draw.rectangle((5, 5, 10, 6), fill=rgba("#2E3136"))
    for pin in range(6, 10):
        draw.point((4, pin), fill=rgba("#F2C94C"))
        draw.point((11, pin), fill=rgba("#F2C94C"))
    draw.line([(6, 3), (9, 3)], fill=rgba("#F2C94C"))
    draw.line([(6, 12), (9, 12)], fill=rgba("#F2C94C"))
    return image


def draw_rotor(advanced: bool) -> Image.Image:
    """Turbine rotor: steel grey, or carbon dark with a brass hub when advanced."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    if advanced:
        rim, blade, hub = "#0E0F11", "#9AA4AB", "#D2832F"
    else:
        rim, blade, hub = "#3A4045", "#C2C9CE", "#7E868C"
    draw.ellipse((2, 2, 13, 13), fill=rgba(rim))
    draw.ellipse((3, 3, 12, 12), fill=rgba(blade if not advanced else "#2B2E33"))
    for angle in (0, 45, 90, 135):
        import math
        rad = math.radians(angle)
        x1 = 8 + math.cos(rad) * 4
        y1 = 8 + math.sin(rad) * 4
        x2 = 8 - math.cos(rad) * 4
        y2 = 8 - math.sin(rad) * 4
        draw.line([(x1, y1), (x2, y2)], fill=rgba(blade), width=1)
    draw.ellipse((6, 6, 9, 9), fill=rgba(hub))
    draw.point((7, 7), fill=rgba("#FFF3B0" if advanced else "#DCEAE7"))
    return image


def make_item_textures() -> None:
    direct = {
        "raw_tin": "mekanism/item/raw_tin.png",
        "tin_dust": "mekanism/item/dust_tin.png",
        "bronze_dust": "mekanism/item/dust_bronze.png",
        "copper_dust": "mekanism/item/dust_copper.png",
        "iron_dust": "mekanism/item/dust_iron.png",
        "gold_dust": "mekanism/item/dust_gold.png",
        "coal_dust": "mekanism/item/dust_coal.png",
        "electronic_circuit": "mekanism/item/basic_control_circuit.png",
        "re_battery": "mekanism/item/energy_tablet.png",
        "wrench": "gregtech/item/wrench.png",
        "iron_plate": "create/item/iron_sheet.png",
        "copper_plate": "create/item/copper_sheet.png",
        "bronze_plate": "create/item/brass_sheet.png",
    }
    # Only dusts and plates receive the depth pass; everything else (raw tin,
    # circuit, battery, approved wrench) keeps its exact pixels.
    volumed = {"tin_dust", "bronze_dust", "copper_dust", "iron_dust", "gold_dust",
               "coal_dust", "iron_plate", "copper_plate", "bronze_plate"}
    for name, source in direct.items():
        image = frame16(load_src(source))
        if name in volumed:
            image = add_volume(image)
        save(image, "item", name)
    # Tin plate: the Create iron sheet pushed onto the Voltworks tin ramp.
    save(add_volume(duotone(frame16(load_src("create/item/iron_sheet.png")),
                            "#7E8C8C", "#DCEAE7")), "item", "tin_plate")
    # Rubber and resin share the vanilla slime silhouette on two ramps.
    slime = frame16(load_src("vanilla/items/slime_ball.png"))
    save(duotone(slime, "#0E1114", "#40474E"), "item", "rubber")
    save(duotone(slime, "#8A5518", "#FFDF9A"), "item", "sticky_resin")
    # Original redraws: JAPPA-style ingots and the wooden tree tap.
    save(draw_ingot("#6E7C7C", "#9FAFAF", "#DCEAE7", "#4A5656"), "item", "tin_ingot")
    save(draw_ingot("#7A4E2C", "#B07844", "#E8B578", "#54341C"), "item", "bronze_ingot")
    save(draw_tree_tap(), "item", "tree_tap")
    # New electric tools, scanner, manual, BatPack and upgrade modules.
    save(draw_mining_drill(diamond=False), "item", "mining_drill")
    save(draw_mining_drill(diamond=True), "item", "diamond_drill")
    save(draw_chainsaw(), "item", "chainsaw")
    save(draw_wire_cutters(), "item", "wire_cutters")
    save(draw_soft_mallet(), "item", "soft_mallet")
    save(draw_multi_tool(), "item", "multi_tool")
    save(draw_batpack(), "item", "batpack")
    save(draw_mining_laser(), "item", "mining_laser")
    save(draw_jetpack(), "item", "jetpack")
    save(draw_lappack(), "item", "lappack")
    save(draw_nano("helmet"), "item", "nano_helmet")
    save(draw_nano("chestplate"), "item", "nano_chestplate")
    save(draw_nano("leggings"), "item", "nano_leggings")
    save(draw_nano("boots"), "item", "nano_boots")
    save(draw_ore_scanner(), "item", "ore_scanner")
    save(draw_manual(), "item", "voltworks_manual")
    save(draw_upgrade_card("overclocker"), "item", "overclocker_upgrade")
    save(draw_upgrade_card("energy"), "item", "energy_upgrade")
    # MV material family (original art, warm industrial palettes).
    save(draw_dust("#4A5157", "#7E868C", "#C2C9CE"), "item", "steel_dust")
    save(draw_ingot("#4A5157", "#7E868C", "#C2C9CE", "#343A3F"), "item", "steel_ingot")
    save(draw_plate("#4A5157", "#7E868C", "#C2C9CE"), "item", "steel_plate")
    save(draw_dust("#6E6A5A", "#A8A48F", "#DEDAC4"), "item", "nickel_dust")
    save(draw_ingot("#6E6A5A", "#A8A48F", "#DEDAC4", "#4E4B3E"), "item", "nickel_ingot")
    save(draw_plate("#6E6A5A", "#A8A48F", "#DEDAC4"), "item", "nickel_plate")
    save(draw_dust("#5E5A4E", "#948F7A", "#CFC9B0"), "item", "invar_dust")
    save(draw_ingot("#5E5A4E", "#948F7A", "#CFC9B0", "#44413A"), "item", "invar_ingot")
    save(draw_plate("#5E5A4E", "#948F7A", "#CFC9B0"), "item", "invar_plate")
    save(draw_dust("#78828A", "#B4BEC6", "#E9EFF3"), "item", "aluminum_dust")
    save(draw_ingot("#78828A", "#B4BEC6", "#E9EFF3", "#59636B"), "item", "aluminum_ingot")
    save(draw_plate("#78828A", "#B4BEC6", "#E9EFF3"), "item", "aluminum_plate")
    save(draw_dust("#4B4E55", "#868B94", "#C4C9D1"), "item", "titanium_dust")
    save(draw_ingot("#4B4E55", "#868B94", "#C4C9D1", "#35383D"), "item", "titanium_ingot")
    save(draw_plate("#4B4E55", "#868B94", "#C4C9D1"), "item", "titanium_plate")
    save(draw_raw("#6E6A5A", "#A8A48F", "#DEDAC4"), "item", "raw_nickel")
    save(draw_raw("#78828A", "#B4BEC6", "#E9EFF3"), "item", "raw_aluminum")
    save(draw_carbon("fiber"), "item", "carbon_fiber")
    save(draw_carbon("mesh"), "item", "carbon_mesh")
    save(draw_carbon("plate"), "item", "carbon_plate")
    save(draw_gold_wire(), "item", "gold_wire")
    save(draw_wire("#7A4A20", "#B87333", "#E0A468"), "item", "copper_wire")
    save(draw_wire("#5A5F63", "#A0A5AA", "#D5DADD"), "item", "iron_wire")
    save(draw_wire("#7F858A", "#C8CDD2", "#EDF1F4"), "item", "aluminum_wire")
    save(draw_wire("#4A5055", "#7E868C", "#B9C0C5"), "item", "steel_wire")
    save(draw_rod("#5A5F63", "#A0A5AA", "#D5DADD"), "item", "iron_rod")
    save(draw_rod("#7A4A20", "#B87333", "#E0A468"), "item", "copper_rod")
    save(draw_rod("#4A5055", "#7E868C", "#B9C0C5"), "item", "steel_rod")
    save(draw_rod("#7F858A", "#C8CDD2", "#EDF1F4"), "item", "aluminum_rod")
    save(draw_rod("#35383D", "#868B94", "#C4C9D1"), "item", "titanium_rod")
    save(draw_fluid_still("#C9CDD1", "#EDEFF1", "#FFFFFF"), "block", "steam_still")
    save(draw_fluid_flow("#C9CDD1", "#EDEFF1", "#FFFFFF"), "block", "steam_flow")
    save(draw_fluid_still("#7FB6D9", "#BFE3F5", "#E6F5FD"), "block", "oxygen_still")
    save(draw_fluid_flow("#7FB6D9", "#BFE3F5", "#E6F5FD"), "block", "oxygen_flow")
    save(draw_fluid_still("#9CC9BE", "#D8F2EC", "#EEFAF7"), "block", "hydrogen_still")
    save(draw_fluid_flow("#9CC9BE", "#D8F2EC", "#EEFAF7"), "block", "hydrogen_flow")
    save(draw_fluid_still("#3D2A1A", "#6B4A2F", "#8A6444"), "block", "liquid_rubber_still")
    save(draw_fluid_flow("#3D2A1A", "#6B4A2F", "#8A6444"), "block", "liquid_rubber_flow")
    save(draw_bucket("#3D2A1A", "#6B4A2F"), "item", "liquid_rubber_bucket")
    save(draw_adv_circuit(), "item", "advanced_circuit")
    save(draw_rotor(advanced=False), "item", "steel_turbine_rotor")
    save(draw_rotor(advanced=True), "item", "titanium_carbon_turbine_rotor")


def make_gui(name: str, slots: list[tuple[int, int]], arrow: bool) -> None:
    """Assemble the 256x256 GUI sheet from vanilla furnace chrome.

    Slot coordinates must stay in sync with MachineMenu. The empty progress
    arrow sits at (52,35) under MachineScreen's blit of the filled vanilla
    arrow sprite that lives at (176,0); the VU trough at (10,52) is a
    stretched Mekanism bar tile that the screen paints the charge over.
    """
    base = load_src("vanilla/gui/furnace.png")
    socket = base.crop((55, 16, 73, 34))           # vanilla slot socket, 18x18
    empty_arrow = base.crop((80, 35, 102, 50))     # vanilla dark progress arrow
    filled_source = base.crop((177, 14, 199, 30))  # vanilla white arrow, 22x16
    flat = base.crop((16, 60, 48, 70))             # flat panel swatch
    # Rebuild the filled sprite with a transparent background (the source
    # sheet bakes panel grey behind its sprites) and clear the old sprite
    # area: flame leftovers would otherwise float outside the panel.
    filled = Image.new("RGBA", (22, 16), (0, 0, 0, 0))
    sp, tp = filled_source.load(), filled.load()
    for y in range(16):
        for x in range(22):
            pixel = sp[x, y]
            if pixel[:3] != (198, 198, 198):
                tp[x, y] = pixel
    base.paste(Image.new("RGBA", (24, 32), (0, 0, 0, 0)), (176, 0))
    # Erase the vanilla machine sockets, flame and arrow: our menu places
    # its slots elsewhere.
    base.paste(flat.resize((89, 57)), (52, 14))
    # Recessed VU trough (MachineScreen paints the charge over it). The
    # source tile carries a white edge highlight, so it is pushed onto a
    # dark ramp instead of being stretched raw.
    bar = duotone(frame16(load_src("mekanism/gui/bar_base.png")).resize(
        (156, 7), Image.Resampling.NEAREST), "#12161A", "#2A323A")
    base.paste(bar, (10, 52))
    for x, y in slots:
        base.paste(socket, (x - 1, y - 1))
    if arrow:
        base.paste(empty_arrow, (52, 35))
        base.paste(filled, (176, 0))
    save(base, "gui", name)
    # NOTE: slot lists are passed by main(); the two right-hand sockets at
    # (152,35)/(152,62) belong to the upgrade module slots of every machine.
    # Inventory icons assembled from the matching block textures.
    icon_sources = {
        "machine": "ic2/block/general/machine_side.png",
        "generator": "ic2/block/machine/generator_front.png",
        "batbox": "ic2/block/machine/batbox_front.png",
    }
    key = name.split("_")[0]
    if key in icon_sources:
        save(frame16(load_src(icon_sources[key])), "gui", f"icon_{key}")


def make_icon() -> None:
    image = Image.new("RGBA", (256, 256), rgba("#17242C"))
    draw = ImageDraw.Draw(image)
    for i in range(0, 256, 16):
        draw.line((i, 0, i, 255), fill=rgba("#20313A"))
        draw.line((0, i, 255, i), fill=rgba("#20313A"))
    draw.rounded_rectangle((24, 24, 232, 232), radius=22, fill=rgba("#101920"), outline=rgba("#0B1217"), width=8)
    draw.rounded_rectangle((32, 32, 224, 224), radius=18, fill=rgba("#35454F"), outline=rgba("#78909A"), width=5)
    draw.line((48, 48, 208, 48), fill=rgba("#91A3A8"), width=5)
    draw.line((48, 48, 48, 208), fill=rgba("#687E88"), width=5)
    draw.line((48, 208, 208, 208), fill=rgba("#1B2932"), width=6)
    for x, y in ((48, 48), (208, 48), (48, 208), (208, 208)):
        draw.rectangle((x - 5, y - 5, x + 5, y + 5), fill=rgba("#1A272F"), outline=rgba("#9AACAF"))
        draw.point((x - 2, y - 2), fill=rgba("#D2DCD8"))
    draw.polygon([(145, 42), (70, 142), (122, 142), (90, 214), (190, 102), (137, 102)],
                 fill=rgba("#62B982"), outline=rgba("#101820"))
    draw.polygon([(145, 42), (70, 142), (122, 142), (137, 102)], fill=rgba("#83C99A"))
    draw.line((55, 55, 85, 55), fill=rgba("#C98550"), width=8)
    draw.line((171, 201, 201, 201), fill=rgba("#C98550"), width=8)
    pixel_text(draw, "LV", 103, 176, "#D4E5D8")
    image.save(MAIN / "assets/voltworks/icon.png")
    image.save(MAIN / "voltworks.png")
    image.resize((128, 128), Image.Resampling.NEAREST).save(ROOT / "icon.png")


def dump(relative: str, value) -> None:
    path = OUT / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def model(parent: str, textures: dict) -> dict:
    return {"parent": parent, "textures": textures}


def cable_element(box: tuple[int, int, int, int, int, int]) -> dict:
    x0, y0, z0, x1, y1, z1 = box
    faces = {direction: {"texture": "#wire"}
             for direction in ("north", "south", "east", "west", "up", "down")}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def cable_blockstate(name: str) -> dict:
    """Multipart state: the4x4 core plus one arm per connected face."""
    parts = [{"apply": {"model": f"voltworks:block/{name}_core"}}]
    for face in ("north", "south", "east", "west", "up", "down"):
        parts.append({"when": {face: "connected"},
                      "apply": {"model": f"voltworks:block/{name}_arm_{face}"}})
    return {"multipart": parts}


CABLE_ARMS = {
    "north": (6, 6, 0, 10, 10, 6),
    "south": (6, 6, 10, 10, 10, 16),
    "east": (10, 6, 6, 16, 10, 10),
    "west": (0, 6, 6, 6, 10, 10),
    "up": (6, 10, 6, 10, 16, 10),
    "down": (6, 0, 6, 10, 6, 10),
}


def make_models_and_states() -> None:
    simple = ["tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block", "basic_machine_casing", "gelwood_leaves",
              "nickel_ore", "deepslate_nickel_ore", "aluminum_ore", "steel_block", "aluminum_block", "mv_machine_casing", "cupronickel_heating_coil"]
    machines = ["solid_fuel_generator", "batbox", "mfe", "electric_furnace", "macerator", "extractor", "compressor",
                "mv_macerator", "mv_compressor", "mv_extractor", "mv_electric_furnace", "electric_blast_furnace",
                "metal_former", "bronze_boiler", "steel_boiler", "electrolyzer", "centrifuge",
                "industrial_blast_furnace", "ore_grinder", "steel_tank", "large_steam_turbine",
                "multiblock_hatch"]
    for name in simple:
        dump(f"assets/voltworks/blockstates/{name}.json", {"variants": {"": {"model": f"voltworks:block/{name}"}}})
        dump(f"assets/voltworks/models/block/{name}.json", model("minecraft:block/cube_all", {"all": f"voltworks:block/{name}"}))
        dump(f"assets/voltworks/models/item/{name}.json", model(f"voltworks:block/{name}", {}))
    dump("assets/voltworks/blockstates/gelwood_log.json", {"variants": {
        "axis=x": {"model": "voltworks:block/gelwood_log", "x": 90},
        "axis=y": {"model": "voltworks:block/gelwood_log"},
        "axis=z": {"model": "voltworks:block/gelwood_log", "x": 90, "y": 90},
    }})
    dump("assets/voltworks/models/block/gelwood_log.json", model("minecraft:block/cube_column", {
        "end": "voltworks:block/gelwood_log_top", "side": "voltworks:block/gelwood_log"}))
    dump("assets/voltworks/models/item/gelwood_log.json", model("voltworks:block/gelwood_log", {}))
    dump("assets/voltworks/blockstates/gelwood_sapling.json", {"variants": {"": {"model": "voltworks:block/gelwood_sapling"}}})
    dump("assets/voltworks/models/block/gelwood_sapling.json", model("minecraft:block/cross", {"cross": "voltworks:block/gelwood_sapling"}))
    dump("assets/voltworks/models/item/gelwood_sapling.json", model("minecraft:item/generated", {"layer0": "voltworks:block/gelwood_sapling"}))
    # Thin wires: cube_all model stays for the item icon; the block itself is
    # a multipart core + per-face arms (see CableBlock).
    for name in ("copper_cable", "insulated_cable", "gold_cable", "insulated_gold_cable"):
        texture = f"voltworks:block/{name}"
        dump(f"assets/voltworks/models/block/{name}.json", model("minecraft:block/cube_all", {"all": texture}))
        dump(f"assets/voltworks/models/item/{name}.json", model(f"voltworks:block/{name}", {}))
        dump(f"assets/voltworks/blockstates/{name}.json", cable_blockstate(name))
        dump(f"assets/voltworks/models/block/{name}_core.json", {
            "textures": {"wire": texture},
            "elements": [cable_element((6, 6, 6, 10, 10, 10))]})
        for face, box in CABLE_ARMS.items():
            dump(f"assets/voltworks/models/block/{name}_arm_{face}.json", {
                "textures": {"wire": texture},
                "elements": [cable_element(box)]})
    # Transformer: full cube, MV face on FACING (model front = north).
    faces = {
        "down": {"texture": "#top", "uv": [0, 0, 16, 16]},
        "up": {"texture": "#top", "uv": [0, 0, 16, 16]},
        "north": {"texture": "#front", "uv": [0, 0, 16, 16]},
        "south": {"texture": "#side", "uv": [0, 0, 16, 16]},
        "east": {"texture": "#side", "uv": [0, 0, 16, 16]},
        "west": {"texture": "#side", "uv": [0, 0, 16, 16]},
    }
    dump("assets/voltworks/models/block/transformer.json", {
        "parent": "block/block",
        "textures": {"front": "voltworks:block/transformer_front",
                     "side": "voltworks:block/transformer_side",
                     "top": "voltworks:block/transformer_top"},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}]})
    dump("assets/voltworks/models/item/transformer.json", model("voltworks:block/transformer", {}))
    rotations = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270},
                 "up": {"x": 270}, "down": {"x": 90}}
    variants = {}
    for mode in ("step_down", "step_up"):
        for facing, rot in rotations.items():
            entry = {"model": "voltworks:block/transformer"}
            entry.update(rot)
            variants[f"facing={facing},mode={mode}"] = entry
    dump("assets/voltworks/blockstates/transformer.json", {"variants": variants})
    # MV generators: custom faces on the shared warm-steel casing chrome.
    dump("assets/voltworks/models/block/geothermal_generator.json", {
        "parent": "block/block",
        "textures": {"front": "voltworks:block/geothermal_front",
                     "side": "voltworks:block/mv_machine_casing"},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
            "north": {"texture": "#front", "uv": [0, 0, 16, 16]},
            "south": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "east": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "west": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "up": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "down": {"texture": "#side", "uv": [0, 0, 16, 16]}}}]})
    dump("assets/voltworks/models/item/geothermal_generator.json",
         model("voltworks:block/geothermal_generator", {}))
    geo_variants = {}
    for facing, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        geo_variants[f"facing={facing}"] = {"model": "voltworks:block/geothermal_generator",
                                            "y": rotation}
    dump("assets/voltworks/blockstates/geothermal_generator.json", {"variants": geo_variants})
    dump("assets/voltworks/models/block/solar_panel.json", {
        "parent": "block/block",
        "textures": {"top": "voltworks:block/solar_top",
                     "side": "voltworks:block/mv_machine_casing"},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
            "up": {"texture": "#top", "uv": [0, 0, 16, 16]},
            "down": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "north": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "south": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "east": {"texture": "#side", "uv": [0, 0, 16, 16]},
            "west": {"texture": "#side", "uv": [0, 0, 16, 16]}}}]})
    dump("assets/voltworks/models/item/solar_panel.json", model("voltworks:block/solar_panel", {}))
    dump("assets/voltworks/blockstates/solar_panel.json",
         {"variants": {"": {"model": "voltworks:block/solar_panel"}}})
    for name in machines:
        variants = {}
        for facing, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            for lit in ("false", "true"):
                variants[f"facing={facing},lit={lit}"] = {"model": f"voltworks:block/{name}_front_{'on' if lit == 'true' else 'off'}", "y": rotation}
        dump(f"assets/voltworks/blockstates/{name}.json", {"variants": variants})
        for state in ("off", "on"):
            dump(f"assets/voltworks/models/block/{name}_front_{state}.json", model("minecraft:block/cube", {
                "particle": f"voltworks:block/{name}_front_{state}", "down": "voltworks:block/machine_bottom",
                "up": "voltworks:block/machine_top", "north": f"voltworks:block/{name}_front_{state}",
                "south": "voltworks:block/machine_side", "east": "voltworks:block/machine_side", "west": "voltworks:block/machine_side"}))
        dump(f"assets/voltworks/models/item/{name}.json", model(f"voltworks:block/{name}_front_off", {}))
    item_models = ["raw_tin", "tin_ingot", "bronze_ingot", "rubber", "sticky_resin", "copper_dust",
                   "tin_dust", "iron_dust", "gold_dust", "bronze_dust", "coal_dust", "iron_plate",
                   "copper_plate", "tin_plate", "bronze_plate", "electronic_circuit", "re_battery",
                   "wrench", "tree_tap", "voltworks_manual", "mining_drill", "diamond_drill",
                   "chainsaw", "wire_cutters", "soft_mallet", "multi_tool", "batpack",
                   "ore_scanner", "overclocker_upgrade", "energy_upgrade",
                   "raw_nickel", "raw_aluminum", "nickel_dust", "nickel_ingot", "nickel_plate",
                   "steel_dust", "steel_ingot", "steel_plate", "invar_dust", "invar_ingot", "invar_plate",
                   "aluminum_dust", "aluminum_ingot", "aluminum_plate", "titanium_dust", "titanium_ingot",
                   "titanium_plate", "carbon_fiber", "carbon_mesh", "carbon_plate", "gold_wire",
                   "copper_wire", "iron_wire", "aluminum_wire", "steel_wire",
                   "iron_rod", "copper_rod", "steel_rod", "aluminum_rod", "titanium_rod",
                   "liquid_rubber_bucket",
                   "advanced_circuit", "steel_turbine_rotor", "titanium_carbon_turbine_rotor",
                   "mining_laser", "jetpack", "lappack",
                   "nano_helmet", "nano_chestplate", "nano_leggings", "nano_boots"]
    for name in item_models:
        dump(f"assets/voltworks/models/item/{name}.json", model("minecraft:item/generated", {"layer0": f"voltworks:item/{name}"}))


EN = {
    "tin_ore": "Tin Ore", "deepslate_tin_ore": "Deepslate Tin Ore", "tin_block": "Block of Tin", "bronze_block": "Block of Bronze", "coal_block": "Block of Coal",
    "basic_machine_casing": "Basic Machine Casing", "gelwood_sapling": "Gelwood Sapling", "gelwood_log": "Gelwood Log", "gelwood_leaves": "Gelwood Leaves",
    "copper_cable": "Copper Cable (Uninsulated)", "insulated_cable": "Insulated Copper Cable",
    "gold_cable": "Gold Cable (Uninsulated)", "insulated_gold_cable": "Insulated Gold Cable",
    "transformer": "Transformer",
    "mfe": "MV MFE",
    "mv_macerator": "MV Macerator",
    "mv_compressor": "MV Compressor",
    "mv_extractor": "MV Extractor",
    "mv_electric_furnace": "MV Electric Furnace",
    "electric_blast_furnace": "Electric Blast Furnace",
    "metal_former": "Metal Former",
    "bronze_boiler": "Bronze Boiler", "steel_boiler": "Steel Boiler",
    "electrolyzer": "Electrolyzer", "centrifuge": "Centrifuge",
    "industrial_blast_furnace": "Industrial Blast Furnace", "ore_grinder": "Ore Grinder",
    "steel_tank": "Steel Tank", "large_steam_turbine": "Large Steam Turbine",
    "multiblock_hatch": "Multiblock Hatch",
    "geothermal_generator": "Geothermal Generator",
    "solar_panel": "MV Solar Panel", "solid_fuel_generator": "Solid Fuel Generator", "batbox": "LV BatBox",
    "electric_furnace": "Electric Furnace", "macerator": "Macerator", "extractor": "Extractor", "compressor": "Compressor", "raw_tin": "Raw Tin", "tin_ingot": "Tin Ingot",
    "bronze_ingot": "Bronze Ingot", "rubber": "Rubber", "sticky_resin": "Sticky Resin", "copper_dust": "Copper Dust", "tin_dust": "Tin Dust", "iron_dust": "Iron Dust",
    "gold_dust": "Gold Dust", "bronze_dust": "Bronze Dust", "coal_dust": "Coal Dust", "iron_plate": "Iron Plate", "copper_plate": "Copper Plate", "tin_plate": "Tin Plate",
    "bronze_plate": "Bronze Plate", "electronic_circuit": "Electronic Circuit", "re_battery": "RE-Battery", "wrench": "Wrench", "tree_tap": "Tree Tap",
    "voltworks_manual": "VoltWorks Manual", "mining_drill": "Mining Drill", "diamond_drill": "Diamond Drill", "chainsaw": "Electric Chainsaw",
    "wire_cutters": "Wire Cutters", "soft_mallet": "Soft Mallet", "multi_tool": "Electric Multi-Tool", "batpack": "BatPack",
    "mining_laser": "Mining Laser", "jetpack": "Electric Jetpack", "lappack": "Lappack",
    "nano_helmet": "Nano Helmet", "nano_chestplate": "Nano Chestplate",
    "nano_leggings": "Nano Leggings", "nano_boots": "Nano Boots",
    "ore_scanner": "Ore Scanner", "overclocker_upgrade": "Overclocker Upgrade", "energy_upgrade": "Energy Storage Upgrade",
    "nickel_ore": "Nickel Ore", "deepslate_nickel_ore": "Deepslate Nickel Ore", "aluminum_ore": "Aluminum Ore",
    "steel_block": "Block of Steel", "aluminum_block": "Block of Aluminum", "mv_machine_casing": "MV Machine Casing",
    "cupronickel_heating_coil": "Cupronickel Heating Coil",
    "raw_nickel": "Raw Nickel", "raw_aluminum": "Raw Aluminum",
    "nickel_dust": "Nickel Dust", "nickel_ingot": "Nickel Ingot", "nickel_plate": "Nickel Plate",
    "steel_dust": "Steel Dust", "steel_ingot": "Steel Ingot", "steel_plate": "Steel Plate",
    "invar_dust": "Invar Dust", "invar_ingot": "Invar Ingot", "invar_plate": "Invar Plate",
    "aluminum_dust": "Aluminum Dust", "aluminum_ingot": "Aluminum Ingot", "aluminum_plate": "Aluminum Plate",
    "titanium_dust": "Titanium Dust", "titanium_ingot": "Titanium Ingot", "titanium_plate": "Titanium Plate",
    "carbon_fiber": "Carbon Fiber", "carbon_mesh": "Carbon Mesh", "carbon_plate": "Carbon Plate",
    "gold_wire": "Gold Wire", "advanced_circuit": "Advanced Circuit",
    "copper_wire": "Copper Wire", "iron_wire": "Iron Wire",
    "aluminum_wire": "Aluminum Wire", "steel_wire": "Steel Wire",
    "iron_rod": "Iron Rod", "copper_rod": "Copper Rod", "steel_rod": "Steel Rod",
    "aluminum_rod": "Aluminum Rod", "titanium_rod": "Titanium Rod",
    "liquid_rubber_bucket": "Rubber Bucket",
    "steel_turbine_rotor": "Steel Turbine Rotor", "titanium_carbon_turbine_rotor": "Titanium-Carbon Turbine Rotor",
}
RU = {
    "tin_ore": "Оловянная руда", "deepslate_tin_ore": "Глубокосланцевая оловянная руда", "tin_block": "Блок олова", "bronze_block": "Блок бронзы", "coal_block": "Блок угля",
    "basic_machine_casing": "Базовый корпус механизма", "gelwood_sapling": "Саженец гевеи", "gelwood_log": "Древесина гевеи", "gelwood_leaves": "Листва гевеи",
    "copper_cable": "Медный кабель (неизолированный)", "insulated_cable": "Изолированный медный кабель",
    "gold_cable": "Золотой кабель (неизолированный)", "insulated_gold_cable": "Изолированный золотой кабель",
    "transformer": "Трансформатор",
    "mfe": "MV MFE", "solid_fuel_generator": "Генератор на твёрдом топливе", "batbox": "LV BatBox",
    "electric_furnace": "Электропечь", "macerator": "Дробитель", "extractor": "Экстрактор", "compressor": "Компрессор", "raw_tin": "Сырое олово", "tin_ingot": "Оловянный слиток",
    "bronze_ingot": "Бронзовый слиток", "rubber": "Резина", "sticky_resin": "Липкая смола", "copper_dust": "Медная пыль", "tin_dust": "Оловянная пыль", "iron_dust": "Железная пыль",
    "gold_dust": "Золотая пыль", "bronze_dust": "Бронзовая пыль", "coal_dust": "Угольная пыль", "iron_plate": "Железная пластина", "copper_plate": "Медная пластина", "tin_plate": "Оловянная пластина",
    "bronze_plate": "Бронзовая пластина", "electronic_circuit": "Электросхема", "re_battery": "RE-Battery", "wrench": "Гаечный ключ", "tree_tap": "Краник",
    "voltworks_manual": "Руководство VoltWorks", "mining_drill": "Шахтёрский бур", "diamond_drill": "Алмазный бур", "chainsaw": "Электропила",
    "wire_cutters": "Кусачки", "soft_mallet": "Киянка", "multi_tool": "Электро-мультитул", "batpack": "BatPack",
    "mining_laser": "Шахтёрный лазер", "jetpack": "Электрический джетпак", "lappack": "Лаппак",
    "nano_helmet": "Нано-шлем", "nano_chestplate": "Нано-нагрудник",
    "nano_leggings": "Нано-поножи", "nano_boots": "Нано-ботинки",
    "ore_scanner": "Сканер руд", "overclocker_upgrade": "Ускоритель", "energy_upgrade": "Энергоапгрейд",
    "nickel_ore": "Никелевая руда", "deepslate_nickel_ore": "Глубокосланцевая никелевая руда", "aluminum_ore": "Алюминиевая руда",
    "steel_block": "Блок стали", "aluminum_block": "Блок алюминия", "mv_machine_casing": "MV корпус механизма",
    "cupronickel_heating_coil": "Нагревательная спираль из купроникеля",
    "raw_nickel": "Сырой никель", "raw_aluminum": "Сырой алюминий",
    "nickel_dust": "Никелевая пыль", "nickel_ingot": "Никелевый слиток", "nickel_plate": "Никелевая пластина",
    "steel_dust": "Стальная пыль", "steel_ingot": "Стальной слиток", "steel_plate": "Стальная пластина",
    "invar_dust": "Инварная пыль", "invar_ingot": "Инварный слиток", "invar_plate": "Инварная пластина",
    "aluminum_dust": "Алюминиевая пыль", "aluminum_ingot": "Алюминиевый слиток", "aluminum_plate": "Алюминиевая пластина",
    "titanium_dust": "Титановая пыль", "titanium_ingot": "Титановый слиток", "titanium_plate": "Титановая пластина",
    "carbon_fiber": "Углеродное волокно", "carbon_mesh": "Углеродная сетка", "carbon_plate": "Углеродная пластина",
    "gold_wire": "Золотая проволока", "advanced_circuit": "Продвинутая схема",
    "steel_turbine_rotor": "Стальной ротор турбины", "titanium_carbon_turbine_rotor": "Титан-углеродный ротор турбины",
    "copper_wire": "Медная проволока", "iron_wire": "Железная проволока",
    "aluminum_wire": "Алюминиевая проволока", "steel_wire": "Стальная проволока",
    "iron_rod": "Железный стержень", "copper_rod": "Медный стержень", "steel_rod": "Стальной стержень",
    "aluminum_rod": "Алюминиевый стержень", "titanium_rod": "Титановый стержень",
    "liquid_rubber_bucket": "Ковш с жидкой резиной",
    "mv_macerator": "MV дробилка", "mv_compressor": "MV пресс", "mv_extractor": "MV экстрактор",
    "mv_electric_furnace": "MV электропечь", "electric_blast_furnace": "Электродоменная печь",
    "metal_former": "Металлоформовщик",
    "bronze_boiler": "Бронзовый котёл", "steel_boiler": "Стальной котёл",
    "electrolyzer": "Электролизёр", "centrifuge": "Центрифуга",
    "industrial_blast_furnace": "Промышленная плавильня", "ore_grinder": "Рудная дробилка",
    "steel_tank": "Стальной резервуар", "large_steam_turbine": "Большая паровая турбина",
    "multiblock_hatch": "Мультиблочный шлюз",
    "geothermal_generator": "Геотермальный генератор", "solar_panel": "Солнечная панель MV",
}

# UI strings: messages, tooltips, GUI labels (locale -> key -> text).
UI = {
    "en_us": {
        "itemGroup.voltworks": "VoltWorks",
        "itemGroup.voltworks.tab": "VoltWorks",
        "tooltip.voltworks.vu": "Stored: %s / %s VU",
        "tooltip.voltworks.tier": "%s (%s VU/t)",
        "tooltip.voltworks.capacity": "Capacity: %s VU",
        "tooltip.voltworks.upgrade_overclocker": "+25% speed, +40% VU cost per module",
        "tooltip.voltworks.upgrade_energy": "+10,000 VU buffer",
        "tooltip.voltworks.mode": "Mode: %s",
        "tooltip.voltworks.batpack": "Charges electric tools in your hands",
        "message.voltworks.side_mode": "Face %s: %s",
        "message.voltworks.side_input": "Input",
        "message.voltworks.side_output": "Output",
        "message.voltworks.side_disabled": "Disabled",
        "message.voltworks.output_moved": "BatBox output moved to %s",
        "message.voltworks.autoreject_on": "Auto-eject: ON",
        "message.voltworks.autoreject_off": "Auto-eject: OFF",
        "message.voltworks.suspend_on": "Machine suspended",
        "message.voltworks.suspend_off": "Machine resumed",
        "message.voltworks.cable_disconnected": "Cable side disconnected",
        "message.voltworks.cable_connected": "Cable side connected",
        "message.voltworks.transformer_moved": "MV face moved to %s",
        "message.voltworks.transformer_down": "Transformer: Step-Down (128 -> 32 VU)",
        "message.voltworks.transformer_up": "Transformer: Step-Up (32 -> 128 VU)",
        "message.voltworks.drill_mode": "Drill mode: %s",
        "message.voltworks.multitool_mode": "Multi-tool: %s",
        "message.voltworks.mode_normal": "Normal",
        "message.voltworks.mode_speed": "Speed",
        "message.voltworks.mode_big": "Big Holes (3x3)",
        "message.voltworks.mode_drill": "Drill",
        "message.voltworks.mode_saw": "Saw",
        "message.voltworks.mode_wrench": "Wrench",
        "message.voltworks.mode_cutters": "Cutters",
        "message.voltworks.scan_no_charge": "Ore scanner: not enough VU (%s required)",
        "message.voltworks.scan_empty": "No ores in this chunk",
        "message.voltworks.scan_result": "Ore scan: %s - %s blocks",
        "gui.voltworks.batch.single": "Single",
        "gui.voltworks.batch.n": "Batch x%s",
        "gui.voltworks.batch.tooltip": "Batch smelts8 /16 /64 items in one work cycle",
        "gui.voltworks.batch.tooltip2": "Not enough VU? Smelts only what is paid for",
        "gui.voltworks.form.plate": "Plate",
        "gui.voltworks.form.wire": "Wire",
        "gui.voltworks.form.rod": "Rod",
        "gui.voltworks.form.tooltip": "Forming mode: plate, wire or rod",
        "gui.voltworks.form.tooltip2": "Only recipes of the active mode run",
        "gui.voltworks.structure.e1": "Structure incomplete: replace the missing blocks",
        "gui.voltworks.structure.e2": "Structure needs more hatches (interface blocks)",
        "gui.voltworks.tank.empty": "Empty",
        "gui.voltworks.tank.amount": "%s / %s mB",
        "fluid.voltworks.steam": "Steam", "fluid_type.voltworks.steam": "Steam",
        "fluid.voltworks.oxygen": "Oxygen", "fluid_type.voltworks.oxygen": "Oxygen",
        "fluid.voltworks.hydrogen": "Hydrogen", "fluid_type.voltworks.hydrogen": "Hydrogen",
        "fluid.voltworks.liquid_rubber": "Liquid Rubber",
        "fluid_type.voltworks.liquid_rubber": "Liquid Rubber",
        "guide.voltworks.title": "VoltWorks Manual",
        "guide.voltworks.toc": "Contents",
        "guide.voltworks.c1.t": "Energy and Volt Units",
        "guide.voltworks.c1.p1": "Volt Units (VU) are the energy of Voltworks. Machines store VU in buffers and spend it every tick while working.",
        "guide.voltworks.c1.p2": "The LV tier moves at most32 VU per tick. Feeding an LV machine or cable more - for example MV at128 VU/t - overloads it: cables burn and machines explode.",
        "guide.voltworks.c1.p3": "Watch the bar in every machine GUI. An empty buffer stalls production until energy returns.",
        "guide.voltworks.c1.p4": "RE-Batteries, electric tools and the BatPack store charge in the same VU.",
        "guide.voltworks.c2.t": "Rubber and Materials",
        "guide.voltworks.c2.p1": "Gelwood trees grow in the world. Tap their logs with a Tree Tap to collect Sticky Resin.",
        "guide.voltworks.c2.p2": "The Extractor turns Sticky Resin into Rubber - three pieces per resin. Rubber insulates cables and builds tools.",
        "guide.voltworks.c2.p3": "Tin comes from Tin Ore and smelts into ingots. Bronze is crafted from Copper and Tin Ingots.",
        "guide.voltworks.c3.t": "Cables and Safety",
        "guide.voltworks.c3.p1": "Copper Cables carry VU between machines. Uninsulated cables shock mobs and players that touch them while energised.",
        "guide.voltworks.c3.p2": "Craft Insulated Copper Cable with Rubber to make wiring safe to walk past.",
        "guide.voltworks.c3.p3": "Wire Cutters sever a single cable side: right-click a connection to disconnect it, cutting both sides to run parallel lines flush without shorting.",
        "guide.voltworks.c4.t": "Power Generation and Storage",
        "guide.voltworks.c4.p1": "The Solid Fuel Generator burns furnace fuels and produces up to10 VU per tick.",
        "guide.voltworks.c4.p2": "The LV BatBox stores up to40,000 VU. Its single output face is moved by right-clicking a face with the Wrench.",
        "guide.voltworks.c4.p3": "Shift+right-click any machine with the Wrench to toggle auto-eject: finished items are pushed into an adjacent chest or hopper.",
        "guide.voltworks.c5.t": "LV Machines",
        "guide.voltworks.c5.p1": "The Macerator doubles ores: one ore block becomes two dusts, and dusts smelt back into ingots.",
        "guide.voltworks.c5.p2": "The Extractor processes resin and plants into Rubber. The Compressor presses ingots into plates and dusts into blocks.",
        "guide.voltworks.c5.p3": "The Electric Furnace smelts with VU instead of fuel. Toggle Single/Batch in its GUI: batches of8,16 or64 items share one work cycle.",
        "guide.voltworks.c5.p4": "If the buffer cannot pay for the whole batch, the furnace smelts only what the stored VU covers.",
        "guide.voltworks.c6.t": "Tools and Upgrades",
        "guide.voltworks.c6.p1": "Electric tools run on VU, not durability. The Mining Drill digs stone and soil; the Diamond Drill adds Normal, Speed and3x3 modes (Shift+RMB in air).",
        "guide.voltworks.c6.p2": "The Electric Chainsaw fells logs and leaves fast. Wire Cutters sever cable sides, the Soft Mallet suspends a machine, and the Multi-Tool switches between all of them.",
        "guide.voltworks.c6.p3": "The BatPack holds60,000 VU and feeds tools in your hands. The Ore Scanner costs100 VU per scan of the chunk under your feet.",
        "guide.voltworks.c6.p4": "Every machine has two upgrade slots: Overclockers add+25% speed for+40% VU, Energy Storage adds10,000 VU of buffer.",
        "guide.voltworks.c7.t": "MV Power and Transformers",
        "guide.voltworks.c7.p1": "The MFE holds400,000 VU and moves it at the MV rate of128 VU per tick. Every MV machine carries four upgrade slots.",
        "guide.voltworks.c7.p2": "The transformer's FACING side is the MV primary. Step-down, the default, takes MV there and releases LV from the other five faces.",
        "guide.voltworks.c7.p3": "Shift-click with the Wrench to aim the primary face or to flip between step-down and step-up.",
        "guide.voltworks.c7.p4": "Keep MV off LV wiring: a network runs at its strongest source tier, so LV cables burn away and machines explode.",
        "guide.voltworks.c8.t": "Multiblocks and Hologram",
        "guide.voltworks.c8.p1": "The Ore Grinder, Industrial Blast Furnace, Large Steam Turbine and Steel Tank are multiblocks: a controller, casing, coils and hatches.",
        "guide.voltworks.c8.p2": "Sneak + right-click the controller to project a ten-second hologram of the required shell before you build.",
        "guide.voltworks.c8.p3": "The structure re-checks every20 ticks; break one casing block and the machine stops until you repair it.",
        "guide.voltworks.c8.p4": "Boilers push steam through hatches into the turbine, and the Ore Grinder and Centrifuge turn each ore into triple dust.",
        "guide.voltworks.c9.t": "Electric Gear",
        "guide.voltworks.c9.p1": "The Mining Laser shatters the block you aim at: the VU price scales with hardness, and an empty laser mines nothing.",
        "guide.voltworks.c9.p2": "Right-click in the air with the Electric Jetpack to burn500 VU for one boost; a dry pack means a long fall.",
        "guide.voltworks.c9.p3": "The Lappack carries300,000 VU: it feeds the tools in your hands and keeps a worn Nano Suit topped up.",
        "guide.voltworks.c9.p4": "Nano Suit pieces hold50,000 VU each and soak incoming damage at100 VU per point until their charge runs out.",
        "tooltip.voltworks.jetpack": "Right-click in air:500 VU for one boost. No charge, no thrust.",
        "tooltip.voltworks.lappack": "300,000 VU. Feeds held tools and keeps a Nano Suit charged.",
        "tooltip.voltworks.nano": "Absorbs incoming damage at100 VU per point while charged.",
    },
    "ru_ru": {
        "itemGroup.voltworks": "VoltWorks",
        "itemGroup.voltworks.tab": "VoltWorks",
        "tooltip.voltworks.vu": "Заряд: %s / %s VU",
        "tooltip.voltworks.tier": "%s (%s VU/t)",
        "tooltip.voltworks.capacity": "Ёмкость: %s VU",
        "tooltip.voltworks.upgrade_overclocker": "+25% скорости, +40% расхода VU за модуль",
        "tooltip.voltworks.upgrade_energy": "+10 000 VU к буферу",
        "tooltip.voltworks.mode": "Режим: %s",
        "tooltip.voltworks.batpack": "Заряжает электроинструменты в руках",
        "message.voltworks.side_mode": "Грань %s: %s",
        "message.voltworks.side_input": "Вход",
        "message.voltworks.side_output": "Выход",
        "message.voltworks.side_disabled": "Отключено",
        "message.voltworks.output_moved": "Выход BatBox перенесён на %s",
        "message.voltworks.autoreject_on": "Авто-выгрузка: ВКЛ",
        "message.voltworks.autoreject_off": "Авто-выгрузка: ВЫКЛ",
        "message.voltworks.suspend_on": "Механизм поставлен на паузу",
        "message.voltworks.suspend_off": "Механизм снят с паузы",
        "message.voltworks.cable_disconnected": "Сторона кабеля отсоединена",
        "message.voltworks.cable_connected": "Сторона кабеля соединена",
        "message.voltworks.transformer_moved": "MV-грань перемещена: %s",
        "message.voltworks.transformer_down": "Трансформатор: понижающий (128 -> 32 VU)",
        "message.voltworks.transformer_up": "Трансформатор: повышающий (32 -> 128 VU)",
        "message.voltworks.drill_mode": "Режим бура: %s",
        "message.voltworks.multitool_mode": "Мультитул: %s",
        "message.voltworks.mode_normal": "Обычный",
        "message.voltworks.mode_speed": "Быстрый",
        "message.voltworks.mode_big": "Большие отверстия (3x3)",
        "message.voltworks.mode_drill": "Бур",
        "message.voltworks.mode_saw": "Пила",
        "message.voltworks.mode_wrench": "Ключ",
        "message.voltworks.mode_cutters": "Кусачки",
        "message.voltworks.scan_no_charge": "Сканер руд: недостаточно VU (нужно %s)",
        "message.voltworks.scan_empty": "В этом чанке нет руд",
        "message.voltworks.scan_result": "Скан руд: %s - %s блоков",
        "gui.voltworks.batch.single": "Одиночная",
        "gui.voltworks.batch.n": "Пакет x%s",
        "gui.voltworks.batch.tooltip": "Пакет плавит8 /16 /64 предмета за один цикл",
        "gui.voltworks.batch.tooltip2": "Не хватает VU? Плавится только оплаченное",
        "gui.voltworks.form.plate": "Пластина",
        "gui.voltworks.form.wire": "Проволока",
        "gui.voltworks.form.rod": "Стержень",
        "gui.voltworks.form.tooltip": "Режим формовки: пластина, проволока или стержень",
        "gui.voltworks.form.tooltip2": "Работают только рецепты активного режима",
        "gui.voltworks.structure.e1": "Структура неполная: замените недостающие блоки",
        "gui.voltworks.structure.e2": "Структуре не хватает шлюзов (интерфейсных блоков)",
        "gui.voltworks.tank.empty": "Пусто",
        "gui.voltworks.tank.amount": "%s / %s мБ",
        "fluid.voltworks.steam": "Пар", "fluid_type.voltworks.steam": "Пар",
        "fluid.voltworks.oxygen": "Кислород", "fluid_type.voltworks.oxygen": "Кислород",
        "fluid.voltworks.hydrogen": "Водород", "fluid_type.voltworks.hydrogen": "Водород",
        "fluid.voltworks.liquid_rubber": "Жидкая резина",
        "fluid_type.voltworks.liquid_rubber": "Жидкая резина",
        "guide.voltworks.title": "Руководство VoltWorks",
        "guide.voltworks.toc": "Содержание",
        "guide.voltworks.c1.t": "Энергия и вольт-единицы",
        "guide.voltworks.c1.p1": "Вольт-единицы (VU) - энергия Voltworks. Механизмы хранят VU в буферах и тратят каждый тик во время работы.",
        "guide.voltworks.c1.p2": "Тир LV переносит не более32 VU за тик. Подача в LV-механизм или кабель большего напряжения - например MV,128 VU/t - перегружает их: кабели сгорают, механизмы взрываются.",
        "guide.voltworks.c1.p3": "Следите за полосой в GUI механизма. Пустой буфер останавливает производство до появления энергии.",
        "guide.voltworks.c1.p4": "RE-Battery, электроинструменты и BatPack хранят заряд в тех же VU.",
        "guide.voltworks.c2.t": "Резина и материалы",
        "guide.voltworks.c2.p1": "Деревья гевеи растут в мире. Собирайте смолу с брёвен краником.",
        "guide.voltworks.c2.p2": "Экстрактор превращает липкую смолу в резину - три куска за смолу. Резина изолирует кабели и нужна инструментам.",
        "guide.voltworks.c2.p3": "Олово добывается из оловянной руды и плавится в слитки. Бронза крафтится из медного и оловянного слитков.",
        "guide.voltworks.c3.t": "Кабели и безопасность",
        "guide.voltworks.c3.p1": "Медные кабели переносят VU между механизмами. Неизолированный кабель бьёт током мобов и игроков при касании под напряжением.",
        "guide.voltworks.c3.p2": "Изолированный медный кабель крафтится из резины - по нему можно ходить безопасно.",
        "guide.voltworks.c3.p3": "Кусачки отсоединяют конкретную сторону кабеля: ПКМ по стыку разрывает связь. Разрежите обе стороны, чтобы вести параллельные линии вплотную без замыкания.",
        "guide.voltworks.c4.t": "Генерация и хранение",
        "guide.voltworks.c4.p1": "Генератор на твёрдом топливе сжигает топливо печи и выдаёт до10 VU за тик.",
        "guide.voltworks.c4.p2": "LV BatBox хранит до40 000 VU. Единственный выходной порт переносится ПКМ ключом по нужной грани.",
        "guide.voltworks.c4.p3": "Shift+ПКМ ключом по механизму переключает авто-выгрузку: готовые предметы уходят в соседний сундук или воронку.",
        "guide.voltworks.c5.t": "LV механизмы",
        "guide.voltworks.c5.p1": "Дробитель удваивает руды: один блок руды даёт две пыли, а пыли плавятся обратно в слитки.",
        "guide.voltworks.c5.p2": "Экстрактор перерабатывает смолу и растения в резину. Компрессор прессует слитки в пластины, а пыли - в блоки.",
        "guide.voltworks.c5.p3": "Электропечь плавит на VU вместо топлива. Переключатель Одиночная/Пакет в GUI: пачки8,16 или64 предметов делят один рабочий цикл.",
        "guide.voltworks.c5.p4": "Если буфера не хватает на весь стак, печь плавит столько, на сколько хватает VU.",
        "guide.voltworks.c6.t": "Инструменты и апгрейды",
        "guide.voltworks.c6.p1": "Электроинструменты работают на VU, а не на прочности. Шахтёрский бур копает породу и землю; алмазный бур добавляет режимы Обычный, Быстрый и3x3 (Shift+ПКМ в воздухе).",
        "guide.voltworks.c6.p2": "Электропила быстро рубит деревья и листву. Кусачки разрывают стороны кабелей, киянка ставит механизм на паузу, а мультитул переключается между всеми режимами.",
        "guide.voltworks.c6.p3": "BatPack вмещает60 000 VU и питает инструменты в руках. Сканер руд тратит100 VU за сканирование чанка под ногами.",
        "guide.voltworks.c6.p4": "В каждом механизме два слота апгрейдов: ускорители дают+25% скорости за+40% VU, энергоапгрейд добавляет10 000 VU буфера.",
        "guide.voltworks.c7.t": "Энергия MV и трансформаторы",
        "guide.voltworks.c7.p1": "MFE хранит400 000 VU и передаёт их на скорости MV -128 VU за тик. У всех MV-механизмов четыре слота апгрейдов.",
        "guide.voltworks.c7.p2": "Сторона FACING трансформатора - первичный вход MV. По умолчанию (step-down) он принимает там MV и выдаёт LV с пяти других граней.",
        "guide.voltworks.c7.p3": "Shift+ПКМ ключом задаёт первичную грань и переключает step-down/step-up.",
        "guide.voltworks.c7.p4": "Не подавайте MV на LV-кабели: сеть работает на тире сильнейшего источника - кабели сгорают, механизмы взрываются.",
        "guide.voltworks.c8.t": "Мультиблоки и голограмма",
        "guide.voltworks.c8.p1": "Рудная дробилка, промышленная плавильня, крупная паровая турбина и стальной танк - мультиблоки: контроллер, корпус, катушки и хэтчи.",
        "guide.voltworks.c8.p2": "Shift+ПКМ по контроллеру проецирует голограмму будущей оболочки на десять секунд.",
        "guide.voltworks.c8.p3": "Структура перепроверяется каждые20 тиков; сломайте корпус - механизм остановится до починки.",
        "guide.voltworks.c8.p4": "Котлы гонят пар через хэтчи в турбину, а дробилка и центрифуга превращают руду в тройную пыль.",
        "guide.voltworks.c9.t": "Электроэкипировка",
        "guide.voltworks.c9.p1": "Шахтёрный лазер раскалывает блок нацеливания: цена в VU растёт с прочностью, разряженный лазер ничего не добывает.",
        "guide.voltworks.c9.p2": "ПКМ в воздухе джетпаком сжигает500 VU за один рывок; разрядился в полёте - падаешь.",
        "guide.voltworks.c9.p3": "Лаппак вмещает300 000 VU: питает инструменты в руках и поддерживает заряд Нано-брони.",
        "guide.voltworks.c9.p4": "Детали Нано-брони держат по50 000 VU и поглощают урон по100 VU за единицу, пока хватает заряда.",
        "tooltip.voltworks.jetpack": "ПКМ в воздухе:500 VU за один рывок. Нет заряда - нет тяги.",
        "tooltip.voltworks.lappack": "300 000 VU. Питает инструменты и заряжает Нано-броню.",
        "tooltip.voltworks.nano": "Поглощает урон из заряда по100 VU за единицу.",
    },
}


def make_lang() -> None:
    for locale, names in (("en_us", EN), ("ru_ru", RU)):
        values = {}
        for name, text in names.items():
            values[f"block.voltworks.{name}"] = text
            values[f"item.voltworks.{name}"] = text
        values.update(UI[locale])
        dump(f"assets/voltworks/lang/{locale}.json", values)


def item(name: str) -> dict:
    return {"item": name if ":" in name else f"voltworks:{name}"}


def shaped(result: str, pattern: list[str], keys: dict[str, str], count: int = 1) -> dict:
    return {"type": "minecraft:crafting_shaped", "pattern": pattern, "key": {k: item(v) for k, v in keys.items()}, "result": item(result) | ({"count": count} if count != 1 else {})}


def shapeless(result: str, inputs: list[str], count: int = 1) -> dict:
    return {"type": "minecraft:crafting_shapeless", "ingredients": [item(i) for i in inputs], "result": item(result) | ({"count": count} if count != 1 else {})}


def smelting(result: str, inputs: list[str]) -> None:
    for source in inputs:
        name = source.replace("minecraft:", "").replace("voltworks:", "").replace(":", "_")
        dump(f"data/voltworks/recipes/{result.replace(':', '_')}_from_{name}.json", {
            "type": "minecraft:smelting", "ingredient": item(source), "result": item(result), "experience": 0.2, "cookingtime": 200})


def machine_recipe(kind: str, name: str, source: str, result: str, count: int = 1, input_count: int = 1, energy: int = 8, time: int = 200, input2: dict | None = None, mode: str = "") -> None:
    name = name.replace(":", "_").replace("/", "_")
    payload = {
        "type": f"voltworks:{kind}", "input": item(source), "input_count": input_count,
        "result": item(result) | ({"count": count} if count != 1 else {}), "energy": energy, "time": time}
    if input2 is not None:
        payload["input2"] = input2
    if mode:
        payload["mode"] = mode
    dump(f"data/voltworks/recipes/{kind}/{name}.json", payload)


def make_recipes() -> None:
    dump("data/voltworks/recipes/bronze_ingot.json", shapeless("bronze_ingot", ["minecraft:copper_ingot", "voltworks:tin_ingot"], 2))
    dump("data/voltworks/recipes/copper_cable.json", shaped("copper_cable", ["CCC"], {"C": "minecraft:copper_ingot"}, 6))
    dump("data/voltworks/recipes/insulated_cable.json", shapeless("insulated_cable", ["voltworks:copper_cable", "voltworks:rubber"], 2))
    dump("data/voltworks/recipes/gold_cable.json", shaped("gold_cable", ["GGG"], {"G": "minecraft:gold_ingot"}, 6))
    # Double rubber insulation: two rubber per cable, one insulated output.
    dump("data/voltworks/recipes/insulated_gold_cable.json",
         shapeless("insulated_gold_cable", ["voltworks:gold_cable", "voltworks:rubber", "voltworks:rubber"], 1))
    dump("data/voltworks/recipes/mining_laser.json", shaped("mining_laser", ["PAP", "CRC", "RER"],
         {"P": "voltworks:titanium_plate", "A": "voltworks:advanced_circuit",
          "C": "voltworks:copper_cable", "R": "voltworks:titanium_rod",
          "E": "voltworks:electronic_circuit"}))
    dump("data/voltworks/recipes/jetpack.json", shaped("jetpack", ["P P", "RBR", "CAC"],
         {"P": "voltworks:steel_plate", "R": "voltworks:titanium_rod", "B": "voltworks:batpack",
          "A": "voltworks:advanced_circuit", "C": "voltworks:copper_cable"}))
    dump("data/voltworks/recipes/lappack.json", shaped("lappack", ["P P", "BMB", "PCP"],
         {"P": "voltworks:steel_plate", "B": "voltworks:batpack",
          "M": "voltworks:mv_machine_casing", "C": "voltworks:copper_cable"}))
    dump("data/voltworks/recipes/nano_helmet.json", shaped("nano_helmet", ["PPP", "PAP"],
         {"P": "voltworks:carbon_plate", "A": "voltworks:advanced_circuit"}))
    dump("data/voltworks/recipes/nano_chestplate.json", shaped("nano_chestplate", ["P P", "PPP", "PPP"],
         {"P": "voltworks:carbon_plate"}))
    dump("data/voltworks/recipes/nano_leggings.json", shaped("nano_leggings", ["PPP", "P P", "P P"],
         {"P": "voltworks:carbon_plate"}))
    dump("data/voltworks/recipes/nano_boots.json", shaped("nano_boots", ["P P", "P P"],
         {"P": "voltworks:carbon_plate"}))
    dump("data/voltworks/recipes/transformer.json", shaped("transformer", ["SCS", "CEC", "SCS"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable", "E": "voltworks:electronic_circuit"}))
    dump("data/voltworks/recipes/mfe.json", shaped("mfe", ["SCS", "TCT", "SCS"],
         {"S": "voltworks:steel_plate", "T": "voltworks:transformer", "C": "voltworks:copper_cable"}))
    dump("data/voltworks/recipes/geothermal_generator.json", shaped("geothermal_generator",
         ["RCR", "GCG", "CCC"], {"R": "minecraft:redstone", "G": "minecraft:glass",
                                 "C": "voltworks:copper_cable"}))
    dump("data/voltworks/recipes/solar_panel.json", shaped("solar_panel",
         ["GGG", "RER", "CCC"], {"G": "minecraft:glass", "R": "minecraft:redstone",
                                 "E": "voltworks:electronic_circuit", "C": "voltworks:copper_cable"}))
    # MV line: the LV machine plus steel, an MV casing and advanced circuits.
    mv_upgrades = {
        "mv_macerator": "voltworks:macerator",
        "mv_compressor": "voltworks:compressor",
        "mv_extractor": "voltworks:extractor",
        "mv_electric_furnace": "voltworks:electric_furnace",
    }
    for name, base_machine in mv_upgrades.items():
        dump(f"data/voltworks/recipes/{name}.json", shaped(name, ["SCS", "AMA", "CLC"],
             {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
              "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
              "L": base_machine}))
    dump("data/voltworks/recipes/electric_blast_furnace.json", shaped("electric_blast_furnace",
         ["SCS", "ACA", "CBC"], {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
                                 "A": "voltworks:advanced_circuit",
                                 "B": "voltworks:cupronickel_heating_coil"}))
    dump("data/voltworks/recipes/metal_former.json", shaped("metal_former", ["SCS", "AMA", "CLC"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
          "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
          "L": "voltworks:compressor"}))
    dump("data/voltworks/recipes/bronze_boiler.json", shaped("bronze_boiler", ["PPP", "CMC", " E "],
         {"P": "voltworks:bronze_plate", "M": "minecraft:furnace",
          "C": "voltworks:copper_cable", "E": "voltworks:electronic_circuit"}))
    dump("data/voltworks/recipes/steel_boiler.json", shaped("steel_boiler", ["SCS", "AMA", "CLC"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
          "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
          "L": "voltworks:bronze_boiler"}))
    dump("data/voltworks/recipes/electrolyzer.json", shaped("electrolyzer", ["SCS", "AMA", "CLC"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
          "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
          "L": "voltworks:bronze_boiler"}))
    dump("data/voltworks/recipes/centrifuge.json", shaped("centrifuge", ["SCS", "AMA", "CLC"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
          "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
          "L": "voltworks:mv_macerator"}))
    dump("data/voltworks/recipes/industrial_blast_furnace.json", shaped("industrial_blast_furnace",
         ["SCS", "AMA", "CLC"], {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
                                 "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
                                 "L": "voltworks:electric_blast_furnace"}))
    dump("data/voltworks/recipes/ore_grinder.json", shaped("ore_grinder", ["SCS", "AMA", "CLC"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
          "A": "voltworks:advanced_circuit", "M": "voltworks:mv_machine_casing",
          "L": "voltworks:macerator"}))
    dump("data/voltworks/recipes/steel_tank.json", shaped("steel_tank", ["SCS", "S S", "SCS"],
         {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable"}))
    dump("data/voltworks/recipes/large_steam_turbine.json", shaped("large_steam_turbine",
         ["SCS", "MTM", "CLC"], {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable",
                                 "M": "voltworks:mv_machine_casing",
                                 "T": "voltworks:steel_turbine_rotor",
                                 "L": "voltworks:bronze_boiler"}))
    dump("data/voltworks/recipes/multiblock_hatch.json", shaped("multiblock_hatch",
         ["SCS", "C C", "SCS"], {"S": "voltworks:steel_plate", "C": "voltworks:copper_cable"}, 2))
    dump("data/voltworks/recipes/basic_machine_casing.json", shaped("basic_machine_casing", ["PPP", "P P", "PPP"], {"P": "voltworks:iron_plate"}))
    dump("data/voltworks/recipes/electronic_circuit.json", shaped("electronic_circuit", [" C ", "RPR", " C "], {"C": "voltworks:copper_cable", "R": "minecraft:redstone", "P": "voltworks:iron_plate"}))
    dump("data/voltworks/recipes/re_battery.json", shaped("re_battery", ["PCP", "R R", "PPP"], {"P": "voltworks:iron_plate", "C": "voltworks:copper_cable", "R": "voltworks:rubber"}))
    dump("data/voltworks/recipes/wrench.json", shaped("wrench", ["II ", " S ", " S "], {"I": "minecraft:iron_ingot", "S": "minecraft:stick"}))
    dump("data/voltworks/recipes/tree_tap.json", shaped("tree_tap", ["I ", "SR", " S"], {"I": "minecraft:iron_ingot", "S": "minecraft:stick", "R": "voltworks:rubber"}))
    # Guidebook, electric tools, BatPack, scanner and upgrade modules.
    dump("data/voltworks/recipes/voltworks_manual.json",
         shapeless("voltworks_manual", ["minecraft:book", "minecraft:copper_ingot"]))
    dump("data/voltworks/recipes/mining_drill.json", shaped("mining_drill",
         ["PCP", "I I", "R R"], {"P": "voltworks:iron_plate", "C": "voltworks:electronic_circuit",
                                  "I": "minecraft:iron_ingot", "R": "voltworks:rubber"}))
    dump("data/voltworks/recipes/diamond_drill.json",
         shapeless("diamond_drill", ["voltworks:mining_drill", "minecraft:diamond", "minecraft:diamond"]))
    dump("data/voltworks/recipes/chainsaw.json", shaped("chainsaw",
         ["P P", "CEC", "R R"], {"P": "voltworks:iron_plate", "C": "voltworks:copper_cable",
                                  "E": "voltworks:electronic_circuit", "R": "voltworks:rubber"}))
    dump("data/voltworks/recipes/wire_cutters.json", shaped("wire_cutters",
         ["I I", " C ", "R R"], {"I": "minecraft:iron_ingot", "C": "voltworks:copper_cable",
                                  "R": "voltworks:rubber"}))
    dump("data/voltworks/recipes/soft_mallet.json", shaped("soft_mallet",
         ["RR", " S", " S"], {"R": "voltworks:rubber", "S": "minecraft:stick"}))
    dump("data/voltworks/recipes/multi_tool.json", shapeless("multi_tool",
         ["voltworks:mining_drill", "voltworks:chainsaw", "voltworks:wrench", "voltworks:wire_cutters"]))
    dump("data/voltworks/recipes/batpack.json", shaped("batpack",
         ["P P", "RBR", "PBP"], {"P": "voltworks:iron_plate", "R": "voltworks:rubber",
                                  "B": "voltworks:re_battery"}))
    dump("data/voltworks/recipes/ore_scanner.json", shaped("ore_scanner",
         ["C C", "RER", "P P"], {"C": "voltworks:copper_cable", "R": "voltworks:rubber",
                                  "E": "voltworks:electronic_circuit", "P": "voltworks:iron_plate"}))
    dump("data/voltworks/recipes/overclocker_upgrade.json", shaped("overclocker_upgrade",
         [" R ", "RER", " R "], {"R": "minecraft:redstone", "E": "voltworks:electronic_circuit"}))
    dump("data/voltworks/recipes/energy_upgrade.json", shaped("energy_upgrade",
         [" R ", "RBR", " R "], {"R": "minecraft:redstone", "B": "voltworks:re_battery"}))
    dump("data/voltworks/recipes/solid_fuel_generator.json", shaped("solid_fuel_generator", ["CCC", "ECE", " F "], {"C": "voltworks:copper_cable", "E": "voltworks:electronic_circuit", "F": "minecraft:furnace"}))
    dump("data/voltworks/recipes/batbox.json", shaped("batbox", ["PPP", "CBC", "ECE"], {"P": "voltworks:iron_plate", "C": "voltworks:copper_cable", "B": "voltworks:re_battery", "E": "voltworks:electronic_circuit"}))
    for name, middle in (("electric_furnace", "minecraft:furnace"), ("macerator", "voltworks:iron_plate"), ("extractor", "voltworks:rubber"), ("compressor", "minecraft:anvil")):
        dump(f"data/voltworks/recipes/{name}.json", shaped(name, ["PPP", "CMC", " E "], {"P": "voltworks:iron_plate", "C": "voltworks:copper_cable", "M": middle, "E": "voltworks:electronic_circuit"}))
    for plate, ingot in (("iron_plate", "minecraft:iron_ingot"), ("copper_plate", "minecraft:copper_ingot"), ("tin_plate", "voltworks:tin_ingot"), ("bronze_plate", "voltworks:bronze_ingot")):
        dump(f"data/voltworks/recipes/{plate}.json", shapeless(plate, [ingot]))
    smelting("voltworks:tin_ingot", ["voltworks:tin_ore", "voltworks:deepslate_tin_ore", "voltworks:raw_tin"])
    smelting("voltworks:bronze_ingot", ["voltworks:bronze_dust"])
    smelting("minecraft:iron_ingot", ["voltworks:iron_dust"])
    smelting("minecraft:gold_ingot", ["voltworks:gold_dust"])
    for kind, source, result, count, energy, time in [
        ("macerator", "minecraft:copper_ore", "copper_dust", 2, 8, 160), ("macerator", "minecraft:deepslate_copper_ore", "copper_dust", 2, 8, 160),
        ("macerator", "minecraft:raw_copper", "copper_dust", 2, 8, 160), ("macerator", "minecraft:copper_ingot", "copper_dust", 1, 4, 100),
        ("macerator", "minecraft:iron_ore", "iron_dust", 2, 8, 160), ("macerator", "minecraft:deepslate_iron_ore", "iron_dust", 2, 8, 160),
        ("macerator", "minecraft:raw_iron", "iron_dust", 2, 8, 160), ("macerator", "minecraft:iron_ingot", "iron_dust", 1, 4, 100),
        ("macerator", "minecraft:gold_ore", "gold_dust", 2, 8, 160), ("macerator", "minecraft:deepslate_gold_ore", "gold_dust", 2, 8, 160),
        ("macerator", "minecraft:raw_gold", "gold_dust", 2, 8, 160), ("macerator", "minecraft:gold_ingot", "gold_dust", 1, 4, 100),
        ("macerator", "minecraft:coal", "coal_dust", 1, 4, 100), ("macerator", "voltworks:tin_ore", "tin_dust", 2, 8, 160),
        ("macerator", "voltworks:deepslate_tin_ore", "tin_dust", 2, 8, 160), ("macerator", "voltworks:raw_tin", "tin_dust", 2, 8, 160),
        ("macerator", "voltworks:tin_ingot", "tin_dust", 1, 4, 100), ("macerator", "voltworks:bronze_ingot", "bronze_dust", 1, 4, 100),
        ("extractor", "voltworks:sticky_resin", "rubber", 3, 6, 120), ("extractor", "voltworks:gelwood_sapling", "rubber", 1, 6, 80),
    ]:
        machine_recipe(kind, f"{source.replace(':', '_')}_to_{result}", source, result, count, 1, energy, time)
    # Centrifuge: the MV triple-yield separator - raw ores to dust x3, slow
    # and power hungry compared to the macerator's x2.
    for source, result in [
        ("minecraft:raw_iron", "iron_dust"), ("minecraft:raw_copper", "copper_dust"),
        ("minecraft:raw_gold", "gold_dust"), ("voltworks:raw_tin", "tin_dust"),
        ("voltworks:raw_nickel", "nickel_dust"), ("voltworks:raw_aluminum", "aluminum_dust"),
    ]:
        machine_recipe("centrifuge", f"{source.replace(':', '_')}_to_{result}", source, result, 3, 1, 16, 240)
    # Ore Grinder: the multiblock triples ORE BLOCKS (the centrifuge takes
    # raw pieces), so both MV paths stay distinct.
    for source, result in [
        ("minecraft:iron_ore", "iron_dust"), ("minecraft:deepslate_iron_ore", "iron_dust"),
        ("minecraft:copper_ore", "copper_dust"), ("minecraft:deepslate_copper_ore", "copper_dust"),
        ("minecraft:gold_ore", "gold_dust"), ("minecraft:deepslate_gold_ore", "gold_dust"),
        ("voltworks:tin_ore", "tin_dust"), ("voltworks:deepslate_tin_ore", "tin_dust"),
        ("voltworks:nickel_ore", "nickel_dust"), ("voltworks:deepslate_nickel_ore", "nickel_dust"),
        ("voltworks:aluminum_ore", "aluminum_dust"),
    ]:
        machine_recipe("ore_grinder", f"{source.replace(':', '_')}_to_{result}", source, result, 3, 1, 16, 240)
    for plate, ingot in (("iron_plate", "minecraft:iron_ingot"), ("copper_plate", "minecraft:copper_ingot"), ("tin_plate", "voltworks:tin_ingot"), ("bronze_plate", "voltworks:bronze_ingot")):
        machine_recipe("compressor", f"{ingot.replace(':', '_')}_to_{plate}", ingot, plate, 1, 1, 8, 120)
    for dust, block in (("copper_dust", "minecraft:copper_block"), ("iron_dust", "minecraft:iron_block"), ("gold_dust", "minecraft:gold_block"), ("tin_dust", "tin_block"), ("bronze_dust", "bronze_block"), ("coal_dust", "coal_block")):
        machine_recipe("compressor", f"four_{dust}_to_{block}", f"voltworks:{dust}", block, 1, 4, 12, 160)

    # --- MV materials: steel only via blast furnace, alloys, carbon chain. ---
    # Iron + coal dust -> steel; slow and power hungry (single MV blast furnace).
    machine_recipe("blast_furnace", "iron_and_coal_dust_to_steel", "minecraft:iron_ingot", "steel_ingot",
                   1, 1, energy=64, time=6000, input2={"tag": "forge:dusts/coal"})
    for source, result, count in (
        ("voltworks:tin_ore", "tin_dust", 2), ("voltworks:deepslate_tin_ore", "tin_dust", 2),
        ("voltworks:nickel_ore", "nickel_dust", 2), ("voltworks:deepslate_nickel_ore", "nickel_dust", 2),
        ("voltworks:raw_nickel", "nickel_dust", 2), ("voltworks:nickel_ingot", "nickel_dust", 1),
        ("voltworks:aluminum_ore", "aluminum_dust", 2), ("voltworks:raw_aluminum", "aluminum_dust", 2),
        ("voltworks:aluminum_ingot", "aluminum_dust", 1),
        ("voltworks:steel_ingot", "steel_dust", 1), ("voltworks:invar_ingot", "invar_dust", 1),
        ("voltworks:titanium_ingot", "titanium_dust", 1)):
        if source.startswith("voltworks:tin"):
            continue  # tin already registered above
        machine_recipe("macerator", f"{source.replace(':', '_')}_to_{result}", source, result, count, 1, 8, 160)
    smelting("voltworks:nickel_ingot", ["voltworks:nickel_dust", "voltworks:raw_nickel"])
    smelting("voltworks:aluminum_ingot", ["voltworks:aluminum_dust", "voltworks:raw_aluminum"])
    smelting("voltworks:steel_ingot", ["voltworks:steel_dust"])
    smelting("voltworks:invar_ingot", ["voltworks:invar_dust"])
    smelting("voltworks:titanium_ingot", ["voltworks:titanium_dust"])
    for plate, ingot in (("nickel_plate", "voltworks:nickel_ingot"), ("steel_plate", "voltworks:steel_ingot"),
                         ("invar_plate", "voltworks:invar_ingot"), ("aluminum_plate", "voltworks:aluminum_ingot"),
                         ("titanium_plate", "voltworks:titanium_ingot")):
        dump(f"data/voltworks/recipes/{plate}.json", shapeless(plate, [ingot]))
        machine_recipe("compressor", f"{ingot.replace(':', '_')}_to_{plate}", ingot, plate, 1, 1, 8, 120)
    # Invar: 2 iron dust + 1 nickel dust.
    dump("data/voltworks/recipes/invar_dust.json",
         shapeless("invar_dust", ["voltworks:iron_dust", "voltworks:iron_dust", "voltworks:nickel_dust"]))
    # Carbon chain: press coal dust into fibre, weave fibre into mesh, press mesh into plate.
    machine_recipe("compressor", "coal_dust_to_carbon_fiber", "voltworks:coal_dust", "carbon_fiber", 1, 2, 12, 200)
    dump("data/voltworks/recipes/carbon_mesh.json", shaped("carbon_mesh", ["FF", "FF"], {"F": "voltworks:carbon_fiber"}))
    machine_recipe("compressor", "carbon_mesh_to_carbon_plate", "voltworks:carbon_mesh", "carbon_plate", 1, 1, 16, 240)
    # Gold wire and the double-insulated MV cable chain (cable block lands with the MV grid).
    dump("data/voltworks/recipes/gold_wire.json", shapeless("gold_wire", ["minecraft:gold_ingot"], 2))
    # Advanced circuit: cable + redstone + glowstone + lapis + steel plate.
    dump("data/voltworks/recipes/advanced_circuit.json", shapeless("advanced_circuit",
         ["voltworks:copper_cable", "minecraft:redstone", "minecraft:glowstone_dust",
          "minecraft:lapis_lazuli", "voltworks:steel_plate"]))
    # Heating coil column blocks for the industrial blast furnace.
    dump("data/voltworks/recipes/cupronickel_heating_coil.json",
         shapeless("cupronickel_heating_coil", ["minecraft:copper_ingot", "voltworks:nickel_ingot"], 2))
    # MV machine casing (steel plate pattern of the LV casing).
    dump("data/voltworks/recipes/mv_machine_casing.json",
         shaped("mv_machine_casing", ["PPP", "P P", "PPP"], {"P": "voltworks:steel_plate"}))
    for block, ingot in (("steel_block", "voltworks:steel_ingot"), ("aluminum_block", "voltworks:aluminum_ingot")):
        dump(f"data/voltworks/recipes/{block}.json", shaped(block, ["III", "III", "III"], {"I": ingot}))
        machine_recipe("compressor", f"four_{block.replace('_block', '_dust')}_to_{block}",
                       f"voltworks:{block.replace('_block', '_dust')}", block, 1, 4, 12, 160)
    # Turbine rotors.
    dump("data/voltworks/recipes/steel_turbine_rotor.json",
         shaped("steel_turbine_rotor", ["P P", "S S", "P P"], {"P": "voltworks:steel_plate", "S": "voltworks:steel_ingot"}))
    dump("data/voltworks/recipes/titanium_carbon_turbine_rotor.json",
         shaped("titanium_carbon_turbine_rotor", ["TCT", "M M", "TCT"],
                {"T": "voltworks:titanium_plate", "C": "voltworks:carbon_plate", "M": "voltworks:carbon_mesh"}))

    # Metal Former: mode-pinned recipes. Plates mirror the compressor, wires
    # come from plates, rods from ingots; the GUI mode picks the active set.
    mf_plates = [("minecraft:iron_ingot", "voltworks:iron_plate"),
                 ("minecraft:copper_ingot", "voltworks:copper_plate"),
                 ("voltworks:tin_ingot", "voltworks:tin_plate"),
                 ("voltworks:bronze_ingot", "voltworks:bronze_plate"),
                 ("voltworks:steel_ingot", "voltworks:steel_plate"),
                 ("voltworks:nickel_ingot", "voltworks:nickel_plate"),
                 ("voltworks:invar_ingot", "voltworks:invar_plate"),
                 ("voltworks:aluminum_ingot", "voltworks:aluminum_plate"),
                 ("voltworks:titanium_ingot", "voltworks:titanium_plate")]
    for source, plate in mf_plates:
        machine_recipe("metal_former", f"{source.replace(':', '_')}_to_{plate.replace(':', '_')}",
                       source, plate, 1, 1, 8, 120, mode="plate")
    mf_wires = [("voltworks:copper_plate", "voltworks:copper_wire"),
                ("voltworks:iron_plate", "voltworks:iron_wire"),
                ("voltworks:aluminum_plate", "voltworks:aluminum_wire"),
                ("voltworks:steel_plate", "voltworks:steel_wire")]
    for source, wire in mf_wires:
        machine_recipe("metal_former", f"{source.replace(':', '_')}_to_{wire.replace(':', '_')}",
                       source, wire, 2, 1, 8, 120, mode="wire")
    mf_rods = [("minecraft:iron_ingot", "voltworks:iron_rod"),
               ("minecraft:copper_ingot", "voltworks:copper_rod"),
               ("voltworks:steel_ingot", "voltworks:steel_rod"),
               ("voltworks:aluminum_ingot", "voltworks:aluminum_rod"),
               ("voltworks:titanium_ingot", "voltworks:titanium_rod")]
    for source, rod in mf_rods:
        machine_recipe("metal_former", f"{source.replace(':', '_')}_to_{rod.replace(':', '_')}",
                       source, rod, 2, 1, 8, 120, mode="rod")


def loot(name: str, drop: str | None = None) -> None:
    dump(f"data/voltworks/loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1.0, "entries": [{"type": "minecraft:item", "name": drop or f"voltworks:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def make_loot_and_tags() -> None:
    blocks = ["tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block", "basic_machine_casing", "gelwood_sapling", "gelwood_log", "gelwood_leaves", "copper_cable", "insulated_cable", "gold_cable", "insulated_gold_cable", "transformer", "mfe", "geothermal_generator", "solar_panel",
              "mv_macerator", "mv_compressor", "mv_extractor", "mv_electric_furnace", "electric_blast_furnace", "metal_former", "bronze_boiler", "steel_boiler", "electrolyzer", "centrifuge",
              "industrial_blast_furnace", "ore_grinder", "steel_tank", "large_steam_turbine", "multiblock_hatch",
              "solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor",
              "nickel_ore", "deepslate_nickel_ore", "aluminum_ore", "steel_block", "aluminum_block", "mv_machine_casing", "cupronickel_heating_coil"]
    for name in blocks:
        drop = "voltworks:raw_tin" if name in ("tin_ore", "deepslate_tin_ore") else "voltworks:raw_nickel" if name in ("nickel_ore", "deepslate_nickel_ore") else "voltworks:raw_aluminum" if name == "aluminum_ore" else "voltworks:basic_machine_casing" if name in ("solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor") else None
        loot(name, drop)
    dump("data/forge/tags/blocks/ores/tin.json", {"replace": False, "values": ["voltworks:tin_ore", "voltworks:deepslate_tin_ore"]})
    dump("data/forge/tags/blocks/ores/nickel.json", {"replace": False, "values": ["voltworks:nickel_ore", "voltworks:deepslate_nickel_ore"]})
    dump("data/forge/tags/blocks/ores/aluminum.json", {"replace": False, "values": ["voltworks:aluminum_ore"]})
    for kind, values in {
        "ingots/tin": ["voltworks:tin_ingot"], "ingots/bronze": ["voltworks:bronze_ingot"],
        "ingots/steel": ["voltworks:steel_ingot"], "ingots/nickel": ["voltworks:nickel_ingot"],
        "ingots/invar": ["voltworks:invar_ingot"], "ingots/aluminum": ["voltworks:aluminum_ingot"],
        "ingots/titanium": ["voltworks:titanium_ingot"],
        "ores/tin": ["voltworks:tin_ore", "voltworks:deepslate_tin_ore"],
        "ores/nickel": ["voltworks:nickel_ore", "voltworks:deepslate_nickel_ore"],
        "ores/aluminum": ["voltworks:aluminum_ore"],
        "plates/iron": ["voltworks:iron_plate"], "plates/copper": ["voltworks:copper_plate"], "plates/tin": ["voltworks:tin_plate"], "plates/bronze": ["voltworks:bronze_plate"],
        "plates/steel": ["voltworks:steel_plate"], "plates/nickel": ["voltworks:nickel_plate"],
        "plates/invar": ["voltworks:invar_plate"], "plates/aluminum": ["voltworks:aluminum_plate"],
        "plates/titanium": ["voltworks:titanium_plate"],
        "dusts/copper": ["voltworks:copper_dust"], "dusts/tin": ["voltworks:tin_dust"], "dusts/iron": ["voltworks:iron_dust"], "dusts/gold": ["voltworks:gold_dust"], "dusts/bronze": ["voltworks:bronze_dust"], "dusts/coal": ["voltworks:coal_dust"],
        "dusts/steel": ["voltworks:steel_dust"], "dusts/nickel": ["voltworks:nickel_dust"],
        "dusts/invar": ["voltworks:invar_dust"], "dusts/aluminum": ["voltworks:aluminum_dust"],
        "dusts/titanium": ["voltworks:titanium_dust"],
        "raw_materials/tin": ["voltworks:raw_tin"], "raw_materials/nickel": ["voltworks:raw_nickel"],
        "raw_materials/aluminum": ["voltworks:raw_aluminum"],
        "rubber": ["voltworks:rubber"], "cables": ["voltworks:copper_cable", "voltworks:insulated_cable"],
    }.items():
        dump(f"data/forge/tags/items/{kind}.json", {"replace": False, "values": values})


def make_worldgen() -> None:
    dump("data/voltworks/worldgen/configured_feature/tin_ore.json", {"type": "minecraft:ore", "config": {
        "discard_chance_on_air_exposure": 0.0, "size": 8, "targets": [
            {"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:stone"}, "state": {"Name": "voltworks:tin_ore"}},
            {"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:deepslate"}, "state": {"Name": "voltworks:deepslate_tin_ore"}},
        ]}})
    dump("data/voltworks/worldgen/placed_feature/tin_ore.json", {"feature": "voltworks:tin_ore", "placement": [
        {"type": "minecraft:count", "count": 10}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
         "max_inclusive": {"above_bottom": 120}, "min_inclusive": {"above_bottom": 40}}},
        {"type": "minecraft:biome"}]})
    for ore_name, size in (("nickel_ore", 6), ("aluminum_ore", 8)):
        targets = [
            {"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:stone"}, "state": {"Name": f"voltworks:{ore_name}"}}]
        if ore_name == "nickel_ore":
            targets.append({"target": {"predicate_type": "minecraft:block_match", "block": "minecraft:deepslate"},
                            "state": {"Name": "voltworks:deepslate_nickel_ore"}})
        dump(f"data/voltworks/worldgen/configured_feature/{ore_name}.json", {"type": "minecraft:ore", "config": {
            "discard_chance_on_air_exposure": 0.0, "size": size, "targets": targets}})
    # Nickel: rare and deep. Aluminum: common-ish mid heights (stone band).
    dump("data/voltworks/worldgen/placed_feature/nickel_ore.json", {"feature": "voltworks:nickel_ore", "placement": [
        {"type": "minecraft:count", "count": 4}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
         "max_inclusive": {"above_bottom": 40}, "min_inclusive": {"above_bottom": 8}}},
        {"type": "minecraft:biome"}]})
    dump("data/voltworks/worldgen/placed_feature/aluminum_ore.json", {"feature": "voltworks:aluminum_ore", "placement": [
        {"type": "minecraft:count", "count": 8}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
         "max_inclusive": {"above_bottom": 160}, "min_inclusive": {"above_bottom": 104}}},
        {"type": "minecraft:biome"}]})
    dump("data/voltworks/worldgen/configured_feature/gelwood_tree.json", {"type": "voltworks:gelwood_tree", "config": {}})
    dump("data/voltworks/worldgen/placed_feature/gelwood_tree.json", {"feature": "voltworks:gelwood_tree", "placement": [
        {"type": "minecraft:count", "count": 2}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"},
        {"type": "minecraft:biome"}]})
    for feature in ("tin_ore", "nickel_ore", "aluminum_ore", "gelwood_tree"):
        dump(f"data/forge/worldgen/biome_modifiers/add_{feature}.json", {"type": "forge:add_features", "biomes": "#forge:is_overworld", "features": f"voltworks:{feature}", "step": "underground_ores" if feature.endswith("_ore") else "vegetal_decoration"})


def write_manifest() -> None:
    files = {}
    for path in sorted(OUT.rglob("*.json")):
        files[path.relative_to(OUT).as_posix()] = json.loads(path.read_text(encoding="utf-8"))
    manifest = MAIN / "voltworks/datagen_manifest.json"
    manifest.parent.mkdir(parents=True, exist_ok=True)
    manifest.write_text(json.dumps({"files": files}, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def _nbt_name(value: str) -> bytes:
    encoded = value.encode("utf-8")
    return struct.pack(">H", len(encoded)) + encoded


def _nbt_tag(kind: int, name: str, payload: bytes) -> bytes:
    return bytes([kind]) + _nbt_name(name) + payload


def _nbt_int_list(name: str, values: list[int]) -> bytes:
    return _nbt_tag(9, name, bytes([3]) + struct.pack(">i", len(values)) +
                    b"".join(struct.pack(">i", value) for value in values))


def _nbt_compound_list(name: str, values: list[bytes]) -> bytes:
    return _nbt_tag(9, name, bytes([10]) + struct.pack(">i", len(values)) + b"".join(values))


def write_empty_gametest_template() -> None:
    """Write original all-air structures for Forge 47 GameTests.

    The3x3x3 room covers the single machines; the7x7x7 room leaves space
    for the multiblock shells (up to3x5x3 plus a boiler beside them).
    """
    for size in (3, 7):
        blocks = []
        for z in range(size):
            for y in range(size):
                for x in range(size):
                    blocks.append(_nbt_int_list("pos", [x, y, z]) +
                                  _nbt_tag(3, "state", struct.pack(">i", 0)) + b"\0")
        palette = _nbt_tag(8, "Name", _nbt_name("minecraft:air")) + b"\0"
        root = _nbt_tag(10, "", _nbt_int_list("size", [size, size, size]) +
                        _nbt_compound_list("entities", []) +
                        _nbt_compound_list("blocks", blocks) +
                        _nbt_compound_list("palette", [palette]) +
                        _nbt_tag(3, "DataVersion", struct.pack(">i", 3120)) + b"\0")
        destination = MAIN / f"data/voltworks/structures/empty{size}x{size}x{size}.nbt"
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(gzip.compress(root, compresslevel=9, mtime=0))


def main() -> None:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True, exist_ok=True)
    make_block_textures()
    make_item_textures()
    # Slot layout stays in sync with MachineMenu, including the two upgrade
    # module sockets on the right edge of every machine GUI.
    make_gui("machine_gui", [(26, 35), (116, 35), (71, 62), (152, 35), (152, 62)], arrow=True)
    make_gui("generator_gui", [(26, 35), (116, 35), (152, 35), (152, 62)], arrow=False)
    make_gui("batbox_gui", [(26, 35), (26, 62), (152, 35), (152, 62)], arrow=False)
    make_gui("mfe_gui", [(26, 35), (26, 62), (134, 35), (152, 35), (134, 62), (152, 62)], arrow=False)
    make_gui("mv_machine_gui", [(26, 35), (116, 35), (71, 62),
                                (134, 35), (152, 35), (134, 62), (152, 62)], arrow=True)
    make_gui("boiler_gui", [(26, 35)], arrow=False)
    make_gui("tank_gui", [], arrow=False)
    make_icon()
    make_models_and_states()
    make_lang()
    make_recipes()
    make_loot_and_tags()
    make_worldgen()
    write_empty_gametest_template()
    write_manifest()
    print(f"Generated Voltworks assets in {MAIN} and starting data in {OUT}")


if __name__ == "__main__":
    main()
