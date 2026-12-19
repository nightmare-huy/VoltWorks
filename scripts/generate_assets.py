#!/usr/bin/env python3
"""Deterministic, original pixel art and starting data for Voltworks.

No third-party art is used. Run with: .venv/bin/python scripts/generate_assets.py
"""
from __future__ import annotations

import gzip
import json
import math
import random
import shutil
import struct
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "src/main/resources"
GEN = ROOT / "src/generated/resources"
TEX = MAIN / "assets/voltworks/textures"
OUT = GEN


# ---------------------------------------------------------------------------
# Industrial palette.
#
# Derived from open-source technical-mod references (Mekanism-style industrial
# grays, IC2-remake steels) but the shapes below are original: warm-neutral
# dark steel chassis, saturated copper, matte tin, warm bronze, dark rubber
# and bright indicator lamps. No acid or flat computer colors.
# ---------------------------------------------------------------------------
PALETTE = {
    "steel":        "#3E454C",  # warm-neutral dark steel body
    "steel_panel":  "#333A41",  # recessed service panel
    "steel_dark":   "#22272D",  # chassis shadow
    "steel_deep":   "#171B20",  # deep recesses / ports
    "hole":         "#0C1014",  # darkest port interior
    "bevel_light":  "#7E8891",  # top-left bevel (light source)
    "bevel_mid":    "#5C666E",  # left bevel
    "bevel_dark":   "#181D22",  # bottom edge shadow
    "bevel_darker": "#232930",  # right edge shadow
    "lip_light":    "#4E5861",  # bottom lip of a recess
    "lip_mid":      "#3A434B",  # right lip of a recess
    "rivet":        "#9AA5AC",
    "rivet_hi":     "#D3DADF",
    "copper":       "#C8703C",  # saturated copper
    "copper_hi":    "#E9A06B",
    "copper_lo":    "#8A4A26",
    "tin":          "#A3B0B0",  # matte tin
    "bronze":       "#C08048",  # warm bronze
    "rubber":       "#22262B",  # dark rubber
    "ind_on":       "#6FE39A",  # bright working indicator
    "ind_on_hi":    "#B2FFCB",
    "ind_off":      "#394148",  # oxidized, dark indicator
    "glow_warm":    "#FFC46B",
    "glow_hot":     "#FFE8B0",
    "ember":        "#B4682A",
}


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    value = hex_color.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def noise(base: str, seed: int, amount: int = 10, size: int = 16) -> Image.Image:
    """Subtle, deterministic pixel clusters instead of flat computer noise."""
    rng = random.Random(seed)
    color = rgba(base)
    image = Image.new("RGBA", (size, size), color)
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            cluster = rng.randint(-amount, amount) // 2
            delta = cluster + (1 if (x + y) % 5 == 0 else 0)
            pixels[x, y] = tuple(max(0, min(255, c + delta)) for c in color[:3]) + (255,)
    return image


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


def outline(draw: ImageDraw.ImageDraw, points, color="#101820", width=1) -> None:
    draw.line(points + [points[0]], fill=rgba(color), width=width, joint="curve")


def metal_base(seed: int, accent: str = "#6E9EAA") -> tuple[Image.Image, ImageDraw.ImageDraw]:
    """Dark industrial steel chassis with a top-left light and physical fasteners."""
    p = PALETTE
    image = noise(p["steel"], seed, 7)
    draw = ImageDraw.Draw(image)
    # Outer frame: light from the upper-left, shadow to the lower-right.
    draw.rectangle((0, 0, 15, 15), outline=rgba(p["steel_dark"]))
    draw.line((1, 1, 14, 1), fill=rgba(p["bevel_light"]))
    draw.line((1, 1, 1, 14), fill=rgba(p["bevel_mid"]))
    draw.line((2, 14, 14, 14), fill=rgba(p["bevel_dark"]))
    draw.line((14, 2, 14, 14), fill=rgba(p["bevel_darker"]))
    # Recessed inner plate: shadowed top/left lip, lit bottom/right lip.
    draw.rectangle((3, 3, 12, 12), fill=rgba(p["steel_panel"]), outline=rgba(p["steel_deep"]))
    draw.line((4, 4, 11, 4), fill=rgba(p["steel_deep"]))
    draw.line((4, 4, 4, 11), fill=rgba(p["steel_dark"]))
    draw.line((4, 11, 11, 11), fill=rgba(p["lip_light"]))
    draw.line((11, 4, 11, 11), fill=rgba(p["lip_mid"]))
    # Corner rivets: dark socket, steel body, specular highlight.
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        draw.rectangle((x, y, x + 1, y + 1), fill=rgba(p["steel_deep"]))
        draw.point((x + 1, y + 1), fill=rgba("#0E1216"))
        draw.rectangle((x, y, min(14, x + 1), min(14, y + 1)), fill=rgba(p["rivet"]))
        draw.point((x, y), fill=rgba(p["rivet_hi"]))
        draw.point((x + 1, y + 1), fill=rgba("#6E777E"))
    # Ventilation slots catch a little light on their lower edge.
    for y in (5, 7, 9):
        draw.line((4, y, 6, y), fill=rgba(p["steel_deep"]))
        draw.point((4, y - 1), fill=rgba("#68737B"))
        draw.point((6, y - 1), fill=rgba("#525C64"))
    # Physical accent stripe (cable-test label).
    draw.line((5, 12, 10, 12), fill=rgba(accent))
    draw.point((11, 12), fill=rgba(shade(accent, 0.6)))
    draw.point((5, 12 - 1), fill=rgba(shade(accent, 1.25)))
    return image, draw


def machine_front(kind: str, lit: bool) -> Image.Image:
    p = PALETTE
    accents = {
        "solid_fuel_generator": "#D88435", "batbox": "#62B982",
        "electric_furnace": "#C96543", "macerator": "#6E9FB5",
        "extractor": "#9B78B0", "compressor": "#8299A5",
    }
    image, draw = metal_base(sum(ord(c) for c in kind) + (100 if lit else 0), accents[kind])
    accent = accents[kind] if lit else "#46565F"
    # Deeply recessed service panel: shadowed top/left, lit bottom/right lip.
    draw.rectangle((3, 3, 12, 12), fill=rgba("#2C333A" if lit else "#242A30"),
                   outline=rgba(p["hole"]))
    draw.line((4, 4, 11, 4), fill=rgba(p["hole"]))
    draw.line((4, 4, 4, 11), fill=rgba(p["steel_deep"]))
    draw.line((4, 11, 11, 11), fill=rgba(p["lip_light"]))
    draw.line((11, 4, 11, 11), fill=rgba(p["lip_mid"]))

    def glow(points, color):
        for x, y in points:
            draw.point((x, y), fill=rgba(color))

    if kind == "solid_fuel_generator":
        # Firebox door. Cold silhouette when idle, ember bed + flame when lit.
        draw.rectangle((5, 4, 10, 11), fill=rgba("#171B20"), outline=rgba(p["hole"]))
        draw.line((6, 4, 9, 4), fill=rgba("#3E454C"))
        if lit:
            draw.rectangle((6, 6, 9, 10), fill=rgba("#7A3E18"))
            draw.polygon([(7, 5), (9, 7), (9, 10), (6, 10), (5, 8)], fill=rgba("#F2A33C"))
            draw.polygon([(7, 7), (8, 8), (8, 10), (6, 9)], fill=rgba("#FFD97A"))
            draw.point((7, 6), fill=rgba(p["glow_hot"]))
            # Heat spill onto the door frame.
            glow([(4, 6), (4, 9), (11, 6), (11, 9), (7, 3), (8, 3)], p["ember"])
            glow([(4, 7), (11, 7)], "#8A4A26")
        else:
            draw.polygon([(7, 5), (9, 7), (9, 10), (6, 10), (5, 8)], fill=rgba("#3A4148"))
            draw.line((6, 10, 9, 10), fill=rgba("#22272C"))
            draw.point((7, 7), fill=rgba("#454D55"))
        draw.line((6, 11, 9, 11), fill=rgba("#0E1216"))
    elif kind == "batbox":
        # The front is the only output: etched LV tier mark and a deep,
        # copper-contact port cut into the right edge of the chassis.
        # "LV" embossed into the plate (shadow pass, then metal pass).
        pixel_text(draw, "LV", 5, 5, "#171B20")
        pixel_text(draw, "LV", 4, 4, "#C4D2CE" if lit else "#8A9793")
        # Charge strip below the mark: dark when idle, bright when working.
        draw.line((4, 9, 10, 9), fill=rgba("#2A3036" if not lit else p["ind_on"]))
        draw.line((4, 10, 10, 10), fill=rgba("#20252A" if not lit else shade(p["ind_on"], 0.75)))
        if lit:
            draw.point((4, 9), fill=rgba(p["ind_on_hi"]))
            draw.point((10, 9), fill=rgba(p["ind_on_hi"]))
        # Deep output socket with copper contacts.
        draw.rectangle((11, 4, 14, 11), fill=rgba(p["hole"]))
        draw.line((11, 4, 14, 4), fill=rgba("#07090B"))
        draw.rectangle((12, 5, 13, 10), fill=rgba("#1C242B"), outline=rgba("#0A0D10"))
        draw.line((12, 5, 12, 10), fill=rgba(p["copper_hi"]))
        draw.line((13, 5, 13, 10), fill=rgba(p["copper_lo"]))
        draw.point((12, 5), fill=rgba("#F6C79B"))
        if lit:
            glow([(11, 5), (11, 10)], "#2F6E4C")
            draw.point((11, 7), fill=rgba(p["ind_on"]))
    elif kind == "electric_furnace":
        # Smelting window with heating coils.
        draw.rectangle((5, 5, 10, 11), fill=rgba("#171B20"), outline=rgba(p["hole"]))
        if lit:
            draw.rectangle((6, 6, 9, 10), fill=rgba("#7A3A16"))
            for y in (7, 9):
                draw.line((6, y, 9, y), fill=rgba("#FFB347"))
                draw.point((6, y), fill=rgba(p["glow_hot"]))
            draw.polygon([(7, 6), (9, 8), (9, 10), (7, 10), (6, 8)], fill=rgba("#E07A2E"))
            draw.point((7, 8), fill=rgba(p["glow_hot"]))
            glow([(4, 5), (4, 10), (11, 5), (11, 10), (5, 4), (10, 4)], "#8A4A26")
        else:
            for y in (7, 9):
                draw.line((6, y, 9, y), fill=rgba("#4A545D"))
            draw.polygon([(7, 6), (9, 8), (9, 10), (7, 10), (6, 8)], fill=rgba("#333A41"))
            draw.point((7, 8), fill=rgba("#454D55"))
    elif kind == "macerator":
        # Grinding gear inside a hopper throat.
        draw.polygon([(5, 4), (11, 4), (9, 8), (9, 11), (7, 11), (7, 8)], fill=rgba("#1B2126"),
                     outline=rgba(p["hole"]))
        if lit:
            for angle in (0, 90, 180, 270):
                rad = math.radians(angle)
                x = 8 + int(round(math.cos(rad) * 3))
                y = 7 + int(round(math.sin(rad) * 3))
                draw.line((8, 7, x, y), fill=rgba("#C4CFD4"), width=2)
            draw.ellipse((6, 5, 10, 9), fill=rgba("#8FA0A8"), outline=rgba("#E9F2F4"))
            draw.point((7, 6), fill=rgba("#FFFFFF"))
            glow([(4, 5), (11, 5), (8, 12)], "#4E7A8C")
        else:
            for angle in (0, 90, 180, 270):
                rad = math.radians(angle)
                x = 8 + int(round(math.cos(rad) * 3))
                y = 7 + int(round(math.sin(rad) * 3))
                draw.line((8, 7, x, y), fill=rgba("#4A545D"), width=2)
            draw.ellipse((6, 5, 10, 9), fill=rgba("#333A41"), outline=rgba("#4A545D"))
    elif kind == "extractor":
        # Collection flask: empty and dark when idle, fluid and bubbling when lit.
        draw.polygon([(6, 4), (10, 4), (10, 6), (12, 11), (11, 12), (5, 12), (4, 11), (6, 6)],
                     fill=rgba("#171B20"), outline=rgba(p["hole"]))
        if lit:
            draw.polygon([(6, 8), (10, 8), (11, 11), (10, 12), (6, 12), (5, 11)],
                         fill=rgba("#9B78B0"))
            draw.line((6, 8, 10, 8), fill=rgba("#C79BDF"))
            draw.point((7, 9), fill=rgba("#E7D2EF"))
            draw.point((9, 10), fill=rgba("#D8B9E8"))
            glow([(4, 6), (11, 6), (7, 3), (8, 3)], "#6A4E80")
        else:
            draw.line((6, 10, 10, 10), fill=rgba("#3A424A"))
    else:  # compressor
        # Ram press: head raised when idle, slammed down with sparks when lit.
        draw.line((8, 4, 8, 8), fill=rgba("#3E454C"), width=2)
        if lit:
            draw.line((5, 9, 11, 9), fill=rgba("#C4CFD4"), width=2)
            draw.line((5, 10, 11, 10), fill=rgba("#7E8A91"))
            draw.line((4, 12, 12, 12), fill=rgba("#4E585F"), width=2)
            glow([(5, 7), (11, 7), (6, 11), (10, 11)], p["glow_warm"])
            draw.point((5, 8), fill=rgba(p["glow_hot"]))
            draw.point((11, 8), fill=rgba(p["glow_hot"]))
        else:
            draw.line((5, 5, 11, 5), fill=rgba("#4A545D"), width=2)
            draw.line((5, 6, 11, 6), fill=rgba("#333A41"))
            draw.line((4, 12, 12, 12), fill=rgba("#3A434B"), width=2)
    # Status lamp: bright green when active, oxidized steel when idle.
    draw.rectangle((12, 2, 13, 3), fill=rgba(p["steel_deep"]))
    if lit:
        draw.point((12, 2), fill=rgba(p["ind_on_hi"]))
        draw.point((13, 2), fill=rgba(p["ind_on"]))
        draw.point((12, 3), fill=rgba(p["ind_on"]))
        draw.point((13, 3), fill=rgba("#2F7A50"))
        glow([(11, 2), (12, 1)], "#3F8F61")
    else:
        draw.point((12, 2), fill=rgba(p["ind_off"]))
        draw.point((13, 3), fill=rgba("#242A30"))
    for y in (5, 7, 9):
        draw.line((2, y, 3, y), fill=rgba("#68737B"))
    return image


def make_block_textures() -> None:
    p = PALETTE
    # --- Ores: neutral stone bases with shaded tin nuggets (top-left light).
    for name, base, outline in (("tin_ore", "#7A7A7A", "#5E5E5E"),
                                ("deepslate_tin_ore", "#54545D", "#3B3B43")):
        image = noise(base, 10 + len(name), 12)
        draw = ImageDraw.Draw(image)
        rng = random.Random(name)
        ore, hi = "#A9C2C0", "#DCEAE7"
        for _ in range(6):
            x, y = rng.randint(1, 11), rng.randint(1, 11)
            w, h = rng.randint(2, 3), rng.randint(2, 3)
            draw.rectangle((x, y, min(15, x + w), min(15, y + h)), fill=rgba(outline))
            draw.rectangle((x, y, min(14, x + w - 1), min(14, y + h - 1)), fill=rgba(ore))
            draw.line((x, y, min(14, x + w - 1), y), fill=rgba(hi))
            draw.point((x, y + 1), fill=rgba(hi))
            draw.point((min(14, x + w - 1), min(14, y + h - 1)), fill=rgba(shade(ore, 0.6)))
        save(image, "block", name)
    # --- Dense material blocks: cast face with bevels and material streaks.
    for name, color, streak in (("tin_block", p["tin"], "#8E9C9C"),
                                ("bronze_block", p["bronze"], "#8E5B30"),
                                ("coal_block", "#2E2E33", "#45454C")):
        image = noise(color, 50 + len(name), 8)
        draw = ImageDraw.Draw(image)
        draw.rectangle((0, 0, 15, 15), outline=rgba("#14181D"))
        draw.line((1, 1, 14, 1), fill=rgba(shade(color, 1.3)))
        draw.line((1, 1, 1, 14), fill=rgba(shade(color, 1.12)))
        draw.line((2, 14, 14, 14), fill=rgba(shade(color, 0.55)))
        draw.line((14, 2, 14, 14), fill=rgba(shade(color, 0.7)))
        for i in range(4, 13, 3):
            draw.line((i, 4, i, 11), fill=rgba(streak))
            draw.point((i, 4), fill=rgba(shade(color, 1.25)))
        if name == "coal_block":
            rng = random.Random(5)
            for _ in range(6):
                x, y = rng.randint(2, 13), rng.randint(2, 13)
                draw.point((x, y), fill=rgba("#6A6A74"))
        for x, y in ((2, 2), (13, 13)):
            draw.rectangle((x, y, x + 1, y + 1), fill=rgba("#9AA5AC"))
            draw.point((x, y), fill=rgba(p["rivet_hi"]))
        save(image, "block", name)
    # --- Gelwood: warm bark with knots and a ringed cross-section.
    image = noise("#6B4A31", 71, 10)
    draw = ImageDraw.Draw(image)
    for x in (1, 4, 8, 12, 14):
        draw.line((x, 0, x, 15), fill=rgba("#3E2C1E"))
        if x < 15:
            draw.line((x + 1, 0, x + 1, 15), fill=rgba("#9A7148"))
            draw.point((x + 1, 3), fill=rgba("#B08A5C"))
    draw.ellipse((5, 6, 8, 9), fill=rgba("#4E3722"), outline=rgba("#2E2116"))
    draw.point((6, 7), fill=rgba("#8A6440"))
    save(image, "block", "gelwood_log")
    image = noise("#98734D", 72, 7)
    draw = ImageDraw.Draw(image)
    for radius in (2, 5, 7):
        draw.ellipse((8 - radius, 8 - radius, 8 + radius, 8 + radius), outline=rgba("#513A2A"))
    draw.ellipse((7, 7, 9, 9), fill=rgba("#B18A5B"))
    draw.line((1, 1, 14, 1), fill=rgba("#C29A6C"))
    save(image, "block", "gelwood_log_top")
    image = noise("#2E553A", 73, 14)
    draw = ImageDraw.Draw(image)
    rng = random.Random(73)
    for _ in range(34):
        x, y = rng.randrange(16), rng.randrange(16)
        color = rng.choice(["#4E7D49", "#1E432E", "#6B9455", "#36643D", "#173626"])
        draw.rectangle((x, y, min(15, x + 1), min(15, y + 1)), fill=rgba(color))
        if x < 14 and y < 14:
            draw.point((x, y), fill=rgba(shade(color, 1.25)))
    save(image, "block", "gelwood_leaves")
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.line((8, 15, 8, 6), fill=rgba("#4E3722"), width=2)
    draw.line((8, 15, 8, 7), fill=rgba("#8A6440"))
    for points in ([(8, 8), (3, 4), (5, 2), (8, 5)], [(8, 7), (13, 3), (14, 6), (9, 9)],
                   [(8, 11), (3, 8), (4, 12)]):
        draw.polygon(points, fill=rgba("#4F8A4B"), outline=rgba("#234C32"))
    for points in ([(8, 7), (5, 4), (7, 4)], [(9, 6), (12, 4), (12, 6)], [(7, 10), (5, 9)]):
        draw.polygon(points, fill=rgba("#6FAF5E"))
    save(image, "block", "gelwood_sapling")
    # --- Cables: dark sheath around a conductor / full rubber insulation.
    image = noise("#1A1E22", 91, 5)
    draw = ImageDraw.Draw(image)
    draw.line((0, 4, 15, 4), fill=rgba("#0E1114"))
    draw.line((0, 5, 15, 5), fill=rgba(p["copper_lo"]))
    draw.line((0, 6, 15, 6), fill=rgba(p["copper_hi"]))
    draw.line((0, 7, 15, 7), fill=rgba(p["copper"]))
    draw.line((0, 8, 15, 8), fill=rgba(p["copper"]))
    draw.line((0, 9, 15, 9), fill=rgba(p["copper_lo"]))
    draw.line((0, 10, 15, 10), fill=rgba("#0E1114"))
    for x in (3, 11):
        draw.line((x, 5, x, 9), fill=rgba("#A05530"))
        draw.point((x, 6), fill=rgba("#F6C79B"))
    save(image, "block", "copper_cable")
    image = noise(p["rubber"], 92, 5)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 4, 15, 11), fill=rgba(p["rubber"]))
    draw.line((0, 4, 15, 4), fill=rgba("#0E1114"))
    draw.line((0, 5, 15, 5), fill=rgba("#3E464E"))
    draw.line((0, 6, 15, 6), fill=rgba("#2E353C"))
    for x in range(1, 16, 3):
        draw.line((x, 7, x, 10), fill=rgba("#191D22"))
        draw.point((x + 1, 7), fill=rgba("#333A41"))
    draw.line((0, 11, 15, 11), fill=rgba("#0E1114"))
    save(image, "block", "insulated_cable")
    # --- Basic machine casing: vent grille, bolts and a test-label stripe.
    image, draw = metal_base(101, "#D19A45")
    draw.rectangle((4, 4, 11, 11), fill=rgba("#3A4148"), outline=rgba(p["steel_deep"]))
    for y in (5, 7, 9):
        draw.line((5, y, 10, y), fill=rgba(p["steel_deep"]))
        draw.point((5, y - 1), fill=rgba("#5C666E"))
        draw.point((10, y - 1), fill=rgba("#4A545D"))
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        draw.point((x, y), fill=rgba(p["rivet_hi"]))
    draw.line((5, 11, 10, 11), fill=rgba("#D19A45"))
    save(image, "block", "basic_machine_casing")
    # --- Shared machine faces: uniform chassis on all five non-output sides.
    for name in ("machine_side", "machine_top", "machine_bottom"):
        image, draw = metal_base(110 + len(name), "#6E9EAA")
        if name == "machine_top":
            for x in (5, 8, 11):
                draw.line((x, 4, x, 11), fill=rgba(p["steel_deep"]), width=2)
                draw.point((x - 1, 4), fill=rgba("#68737B"))
                draw.line((x + 1, 5, x + 1, 11), fill=rgba("#4E5861"))
        if name == "machine_side":
            # Input-side styling shared by every machine; the BatBox front alone
            # carries the LV output port.
            draw.rectangle((7, 5, 11, 10), fill=rgba(p["steel_deep"]), outline=rgba(p["hole"]))
            for y in (6, 8, 10):
                draw.line((8, y, 10, y), fill=rgba("#5C666E"))
                draw.point((8, y - 1) if y > 6 else (8, y), fill=rgba("#7E8891"))
            draw.point((11, 5), fill=rgba("#4E5861"))
        if name == "machine_bottom":
            draw.rectangle((4, 4, 11, 11), fill=rgba("#22272D"))
            draw.line((5, 5, 10, 5), fill=rgba("#3A434B"))
            for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
                draw.rectangle((x, y, min(12, x + 1), min(12, y + 1)), fill=rgba("#171B20"))
                draw.point((x, y), fill=rgba("#4E5861"))
        save(image, "block", name)
    for kind in ("solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor"):
        for state in ("off", "on"):
            save(machine_front(kind, state == "on"), "block", f"{kind}_front_{state}")


def item_image(kind: str, color: str, seed: int) -> Image.Image:
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    c = rgba(color)
    dark = rgba("#14191E")
    light = rgba(shade(color, 1.3))
    deep = rgba(shade(color, 0.55))
    if kind == "ingot":
        # Two-face ingot: lit top plane, shaded front plane, hard outline.
        draw.polygon([(2, 9), (13, 9), (14, 13), (1, 13)], fill=c, outline=dark)
        draw.polygon([(3, 6), (12, 6), (13, 9), (2, 9)], fill=light, outline=dark)
        draw.line((4, 7, 11, 7), fill=rgba(shade(color, 1.5)))
        draw.line((2, 12, 13, 12), fill=deep)
        draw.point((1, 13), fill=dark)
    elif kind == "raw":
        draw.polygon([(2, 10), (4, 4), (9, 2), (14, 6), (12, 13), (5, 14)], fill=c, outline=dark)
        draw.polygon([(4, 4), (9, 2), (11, 6), (6, 7)], fill=light)
        draw.line((6, 7, 11, 6), fill=rgba(shade(color, 1.55)))
        draw.polygon([(11, 6), (14, 6), (12, 13), (9, 12)], fill=deep)
        draw.point((6, 11), fill=rgba(shade(color, 0.75)))
    elif kind == "dust":
        for x, y, r in ((5, 10, 3), (9, 9, 4), (11, 12, 2), (4, 13, 2)):
            draw.ellipse((x - r, y - r, x + r, y + r), fill=c, outline=dark)
        draw.line((7, 7, 10, 8), fill=rgba(shade(color, 1.45)))
        draw.point((8, 6), fill=rgba("#F4F4E8"))
        draw.ellipse((8, 11, 10, 13), fill=deep)
    elif kind == "plate":
        draw.rounded_rectangle((2, 4, 13, 12), radius=2, fill=c, outline=dark)
        draw.line((3, 5, 12, 5), fill=rgba(shade(color, 1.5)))
        draw.point((3, 6), fill=rgba(shade(color, 1.35)))
        draw.line((3, 11, 12, 11), fill=deep)
        draw.line((12, 6, 12, 11), fill=deep)
        for x, y in ((4, 7), (11, 7), (4, 10), (11, 10)):
            draw.point((x, y), fill=rgba("#1B2229"))
            draw.point((x - 1, y - 1), fill=rgba(shade(color, 1.45)))
    elif kind == "rubber":
        draw.rounded_rectangle((2, 4, 13, 12), radius=3, fill=c, outline=dark)
        draw.line((4, 6, 11, 6), fill=rgba("#454E56"))
        draw.point((4, 7), fill=rgba("#3A424A"))
        draw.line((4, 10, 11, 10), fill=rgba("#101418"))
        draw.point((8, 8), fill=rgba("#2C3238"))
    elif kind == "resin":
        draw.polygon([(8, 1), (12, 6), (13, 11), (10, 14), (5, 14), (3, 10), (4, 6)],
                     fill=c, outline=dark)
        draw.polygon([(8, 3), (11, 7), (11, 11), (9, 13), (6, 13), (5, 10), (6, 7)],
                     fill=rgba(shade(color, 1.18)))
        draw.ellipse((5, 6, 8, 10), fill=rgba("#FFE9A8"))
        draw.point((6, 7), fill=rgba("#FFF6D8"))
        draw.line((5, 13, 10, 13), fill=deep)
    elif kind == "circuit":
        draw.rectangle((2, 3, 13, 12), fill=rgba("#28634C"), outline=dark)
        draw.line((3, 4, 12, 4), fill=rgba("#3E8A69"))
        for y in (5, 8, 11):
            draw.line((4, y, 11, y), fill=rgba("#79C78D"))
        draw.line((4, 5, 4, 11), fill=rgba("#C9A24B"))
        draw.line((11, 5, 11, 11), fill=rgba("#C9A24B"))
        for x, y in ((4, 5), (11, 5), (4, 11), (11, 11)):
            draw.rectangle((x - 1, y - 1, x + 1, y + 1), fill=rgba("#D6B45A"))
            draw.point((x - 1, y - 1), fill=rgba("#F2DD96"))
        draw.rectangle((6, 6, 9, 9), fill=rgba("#1E2429"), outline=rgba("#D85B4A"))
        draw.point((7, 7), fill=rgba("#F08A7A"))
        draw.line((6, 11, 9, 11), fill=rgba("#C9A24B"))
    elif kind == "battery":
        draw.rounded_rectangle((3, 3, 12, 14), radius=2, fill=rgba("#3E454C"), outline=dark)
        draw.line((4, 4, 11, 4), fill=rgba("#68737B"))
        draw.rectangle((5, 1, 10, 3), fill=rgba("#9AA5AC"), outline=dark)
        draw.point((5, 2), fill=rgba("#D3DADF"))
        draw.rectangle((5, 6, 10, 12), fill=rgba("#1B2126"), outline=rgba(color))
        draw.polygon([(8, 6), (6, 10), (8, 10), (7, 12), (11, 8), (9, 8)], fill=rgba(color))
        draw.point((8, 7), fill=rgba(shade(color, 1.5)))
        draw.line((4, 13, 11, 13), fill=rgba("#22272D"))
    elif kind == "wrench":
        draw.line((4, 13, 12, 4), fill=dark, width=4)
        draw.line((4, 12, 11, 4), fill=c, width=2)
        draw.line((5, 12, 11, 5), fill=rgba(shade(color, 1.35)))
        draw.arc((9, 1, 15, 7), 30, 300, fill=c, width=2)
        draw.arc((9, 1, 15, 7), 40, 160, fill=rgba(shade(color, 1.3)))
        draw.arc((1, 10, 7, 16), 180, 450, fill=c, width=2)
        draw.point((3, 14), fill=dark)
    elif kind == "tap":
        draw.line((3, 12, 11, 4), fill=dark, width=4)
        draw.line((3, 11, 10, 4), fill=c, width=2)
        draw.line((4, 11, 10, 5), fill=rgba(shade(color, 1.3)))
        draw.rectangle((9, 2, 14, 5), fill=c, outline=dark)
        draw.line((10, 3, 13, 3), fill=rgba(shade(color, 1.35)))
        draw.rectangle((12, 5, 14, 7), fill=rgba("#7E8A91"), outline=dark)
        draw.point((13, 8), fill=rgba("#D99A35"))
        draw.point((13, 9), fill=rgba("#B7811F"))
        draw.line((4, 13, 7, 13), fill=rgba("#B78ADE"), width=2)
    return image


def make_item_textures() -> None:
    specs = {
        "raw_tin": ("raw", "#A9C7C9"), "tin_ingot": ("ingot", "#B9D4D2"),
        "bronze_ingot": ("ingot", "#C98550"), "rubber": ("rubber", "#252D33"),
        "sticky_resin": ("resin", "#D99A35"), "copper_dust": ("dust", "#D47B45"),
        "tin_dust": ("dust", "#B9D4D2"), "iron_dust": ("dust", "#C4C9C7"),
        "gold_dust": ("dust", "#E5C84B"), "bronze_dust": ("dust", "#C98550"),
        "coal_dust": ("dust", "#4A5156"), "iron_plate": ("plate", "#C4C9C7"),
        "copper_plate": ("plate", "#D47B45"), "tin_plate": ("plate", "#B9D4D2"),
        "bronze_plate": ("plate", "#C98550"), "electronic_circuit": ("circuit", "#79C78D"),
        "re_battery": ("battery", "#55C77A"), "wrench": ("wrench", "#B8C4C8"),
        "tree_tap": ("tap", "#B8C4C8"),
    }
    for name, (kind, color) in specs.items():
        save(item_image(kind, color, len(name)), "item", name)


def make_gui(name: str, accent: str, slots: list[tuple[int, int]], arrow: bool) -> None:
    """256x256 GUI sheet: a 176x166 industrial panel plus sprite regions.

    Slot coordinates must stay in sync with MachineMenu; the empty progress
    trough at (52,35) matches MachineScreen's blit of the filled sprite that
    lives at (176,0).
    """
    image = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    # Panel: dark steel plate with a hard border and a top-left light.
    draw.rectangle((0, 0, 175, 165), fill=rgba("#262E35"))
    for y in range(3, 165, 4):
        draw.line((3, y, 172, y), fill=rgba("#242B32"))
    draw.rectangle((0, 0, 175, 165), outline=rgba("#0B0F13"))
    draw.rectangle((1, 1, 174, 164), outline=rgba("#39434B"))
    draw.line((2, 2, 173, 2), fill=rgba("#556069"))
    draw.line((2, 2, 2, 163), fill=rgba("#48525A"))
    draw.line((3, 163, 172, 163), fill=rgba("#14191E"))
    draw.line((173, 3, 173, 162), fill=rgba("#1A1F25"))
    # Title strip with a physical accent rule underneath.
    draw.rectangle((4, 4, 171, 15), fill=rgba("#20272E"))
    draw.line((5, 16, 170, 16), fill=rgba(accent))
    draw.line((5, 17, 170, 17), fill=rgba(shade(accent, 0.55)))
    # Recessed VU meter trough (MachineScreen paints the fill over it).
    draw.rectangle((10, 52, 165, 59), fill=rgba("#0E141A"), outline=rgba("#0B0F13"))
    draw.line((11, 53, 164, 53), fill=rgba("#070A0D"))
    draw.line((11, 58, 164, 58), fill=rgba("#3A444C"))
    for x in range(15, 165, 15):
        draw.line((x, 56, x, 58), fill=rgba("#2E3941"))
        draw.point((x, 55), fill=rgba("#39434B"))

    def slot(x: int, y: int) -> None:
        # Drop shadow, inset hole, then a lit lower/right lip.
        draw.rectangle((x - 1, y - 1, x + 17, y + 17), fill=rgba("#141A1F"), outline=rgba("#0B0F13"))
        draw.rectangle((x, y, x + 16, y + 16), fill=rgba("#171E24"))
        draw.line((x, y, x + 16, y), fill=rgba("#0A0E12"))
        draw.line((x, y, x, y + 16), fill=rgba("#0A0E12"))
        draw.line((x + 1, y + 16, x + 16, y + 16), fill=rgba("#55636C"))
        draw.line((x + 16, y + 1, x + 16, y + 16), fill=rgba("#48555E"))
        draw.point((x + 16, y), fill=rgba("#39434B"))

    for x, y in slots:
        slot(x, y)
    for row in range(3):
        for col in range(9):
            slot(8 + col * 18, 84 + row * 18)
    for col in range(9):
        slot(8 + col * 18, 142)
    if arrow:
        # Empty progress trough exactly where MachineScreen overlays the fill.
        draw.rectangle((52, 35, 75, 42), fill=rgba("#141A1F"), outline=rgba("#0B0F13"))
        draw.polygon([(53, 38), (67, 38), (67, 36), (74, 39), (67, 42), (67, 40), (53, 40)],
                     fill=rgba("#2E3941"))
        draw.line((54, 39, 66, 39), fill=rgba("#3A444C"))
    # Filled progress arrow sprite lives outside the visible 176x166 panel.
    draw.rectangle((176, 0, 199, 7), fill=rgba("#141A1F"))
    draw.polygon([(176, 2), (190, 2), (190, 0), (198, 4), (190, 8), (190, 6), (176, 6)],
                 fill=rgba(accent))
    draw.line((178, 3, 189, 3), fill=rgba(shade(accent, 1.3)))
    draw.point((177, 5), fill=rgba(shade(accent, 0.7)))
    save(image, "gui", name)
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(icon)
    if name == "generator_gui":
        d.rectangle((4, 2, 11, 14), fill=rgba("#242B32"), outline=rgba("#14191E"))
        d.polygon([(8, 4), (10, 7), (10, 11), (6, 11), (5, 8)], fill=rgba(accent))
        d.polygon([(8, 7), (9, 8), (8, 10), (7, 8)], fill=rgba("#FFD97A"))
        d.point((13, 3), fill=rgba(PALETTE["ind_on"]))
    elif name == "machine_gui":
        d.polygon([(9, 1), (3, 9), (7, 9), (5, 15), (13, 6), (9, 6)], fill=rgba(accent),
                  outline=rgba("#101820"))
        d.point((8, 5), fill=rgba("#D5E4DF"))
    else:
        d.rectangle((3, 3, 12, 13), fill=rgba("#24333B"), outline=rgba(accent), width=2)
        d.line((5, 6, 10, 6), fill=rgba(accent), width=2)
        d.line((5, 9, 10, 9), fill=rgba(accent), width=2)
        pixel_text(d, "LV", 5, 5, "#C4E2CA")
    save(icon, "gui", f"icon_{name.split('_')[0]}")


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


def make_models_and_states() -> None:
    simple = ["tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block", "basic_machine_casing", "gelwood_leaves", "copper_cable", "insulated_cable"]
    machines = ["solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor"]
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
    for name in ["raw_tin", "tin_ingot", "bronze_ingot", "rubber", "sticky_resin", "copper_dust", "tin_dust", "iron_dust", "gold_dust", "bronze_dust", "coal_dust", "iron_plate", "copper_plate", "tin_plate", "bronze_plate", "electronic_circuit", "re_battery", "wrench", "tree_tap"]:
        dump(f"assets/voltworks/models/item/{name}.json", model("minecraft:item/generated", {"layer0": f"voltworks:item/{name}"}))


EN = {
    "tin_ore": "Tin Ore", "deepslate_tin_ore": "Deepslate Tin Ore", "tin_block": "Block of Tin", "bronze_block": "Block of Bronze", "coal_block": "Block of Coal",
    "basic_machine_casing": "Basic Machine Casing", "gelwood_sapling": "Gelwood Sapling", "gelwood_log": "Gelwood Log", "gelwood_leaves": "Gelwood Leaves",
    "copper_cable": "Copper Cable (Uninsulated)", "insulated_cable": "Insulated Copper Cable", "solid_fuel_generator": "Solid Fuel Generator", "batbox": "LV BatBox",
    "electric_furnace": "Electric Furnace", "macerator": "Macerator", "extractor": "Extractor", "compressor": "Compressor", "raw_tin": "Raw Tin", "tin_ingot": "Tin Ingot",
    "bronze_ingot": "Bronze Ingot", "rubber": "Rubber", "sticky_resin": "Sticky Resin", "copper_dust": "Copper Dust", "tin_dust": "Tin Dust", "iron_dust": "Iron Dust",
    "gold_dust": "Gold Dust", "bronze_dust": "Bronze Dust", "coal_dust": "Coal Dust", "iron_plate": "Iron Plate", "copper_plate": "Copper Plate", "tin_plate": "Tin Plate",
    "bronze_plate": "Bronze Plate", "electronic_circuit": "Electronic Circuit", "re_battery": "RE-Battery", "wrench": "Wrench", "tree_tap": "Tree Tap",
}
RU = {
    "tin_ore": "Оловянная руда", "deepslate_tin_ore": "Глубокосланцевая оловянная руда", "tin_block": "Блок олова", "bronze_block": "Блок бронзы", "coal_block": "Блок угля",
    "basic_machine_casing": "Базовый корпус механизма", "gelwood_sapling": "Саженец гевеи", "gelwood_log": "Древесина гевеи", "gelwood_leaves": "Листва гевеи",
    "copper_cable": "Медный кабель (неизолированный)", "insulated_cable": "Изолированный медный кабель", "solid_fuel_generator": "Генератор на твёрдом топливе", "batbox": "LV BatBox",
    "electric_furnace": "Электропечь", "macerator": "Дробитель", "extractor": "Экстрактор", "compressor": "Компрессор", "raw_tin": "Сырое олово", "tin_ingot": "Оловянный слиток",
    "bronze_ingot": "Бронзовый слиток", "rubber": "Резина", "sticky_resin": "Липкая смола", "copper_dust": "Медная пыль", "tin_dust": "Оловянная пыль", "iron_dust": "Железная пыль",
    "gold_dust": "Золотая пыль", "bronze_dust": "Бронзовая пыль", "coal_dust": "Угольная пыль", "iron_plate": "Железная пластина", "copper_plate": "Медная пластина", "tin_plate": "Оловянная пластина",
    "bronze_plate": "Бронзовая пластина", "electronic_circuit": "Электросхема", "re_battery": "RE-Battery", "wrench": "Гаечный ключ", "tree_tap": "Краник",
}


def make_lang() -> None:
    for locale, names in (("en_us", EN), ("ru_ru", RU)):
        values = {}
        for name, text in names.items():
            values[f"block.voltworks.{name}"] = text
            values[f"item.voltworks.{name}"] = text
        values.update({
            "tooltip.voltworks.vu": "Stored: %s / %s VU" if locale == "en_us" else "Заряд: %s / %s VU",
            "tooltip.voltworks.tier": "%s (%s VU/t)" if locale == "en_us" else "%s (%s VU/t)",
            "tooltip.voltworks.capacity": "Capacity: %s VU" if locale == "en_us" else "Ёмкость: %s VU",
            "itemGroup.voltworks": "Voltworks" if locale == "en_us" else "Voltworks",
        })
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


def machine_recipe(kind: str, name: str, source: str, result: str, count: int = 1, input_count: int = 1, energy: int = 8, time: int = 200) -> None:
    name = name.replace(":", "_").replace("/", "_")
    dump(f"data/voltworks/recipes/{kind}/{name}.json", {
        "type": f"voltworks:{kind}", "input": item(source), "input_count": input_count,
        "result": item(result) | ({"count": count} if count != 1 else {}), "energy": energy, "time": time})


def make_recipes() -> None:
    dump("data/voltworks/recipes/bronze_ingot.json", shapeless("bronze_ingot", ["minecraft:copper_ingot", "voltworks:tin_ingot"], 2))
    dump("data/voltworks/recipes/copper_cable.json", shaped("copper_cable", ["CCC"], {"C": "minecraft:copper_ingot"}, 6))
    dump("data/voltworks/recipes/insulated_cable.json", shapeless("insulated_cable", ["voltworks:copper_cable", "voltworks:rubber"], 2))
    dump("data/voltworks/recipes/basic_machine_casing.json", shaped("basic_machine_casing", ["PPP", "P P", "PPP"], {"P": "voltworks:iron_plate"}))
    dump("data/voltworks/recipes/electronic_circuit.json", shaped("electronic_circuit", [" C ", "RPR", " C "], {"C": "voltworks:copper_cable", "R": "minecraft:redstone", "P": "voltworks:iron_plate"}))
    dump("data/voltworks/recipes/re_battery.json", shaped("re_battery", ["PCP", "R R", "PPP"], {"P": "voltworks:iron_plate", "C": "voltworks:copper_cable", "R": "voltworks:rubber"}))
    dump("data/voltworks/recipes/wrench.json", shaped("wrench", ["II ", " S ", " S "], {"I": "minecraft:iron_ingot", "S": "minecraft:stick"}))
    dump("data/voltworks/recipes/tree_tap.json", shaped("tree_tap", ["I ", "SR", " S"], {"I": "minecraft:iron_ingot", "S": "minecraft:stick", "R": "voltworks:rubber"}))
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
    for plate, ingot in (("iron_plate", "minecraft:iron_ingot"), ("copper_plate", "minecraft:copper_ingot"), ("tin_plate", "voltworks:tin_ingot"), ("bronze_plate", "voltworks:bronze_ingot")):
        machine_recipe("compressor", f"{ingot.replace(':', '_')}_to_{plate}", ingot, plate, 1, 1, 8, 120)
    for dust, block in (("copper_dust", "minecraft:copper_block"), ("iron_dust", "minecraft:iron_block"), ("gold_dust", "minecraft:gold_block"), ("tin_dust", "tin_block"), ("bronze_dust", "bronze_block"), ("coal_dust", "coal_block")):
        machine_recipe("compressor", f"four_{dust}_to_{block}", f"voltworks:{dust}", block, 1, 4, 12, 160)


def loot(name: str, drop: str | None = None) -> None:
    dump(f"data/voltworks/loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1.0, "entries": [{"type": "minecraft:item", "name": drop or f"voltworks:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def make_loot_and_tags() -> None:
    blocks = ["tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block", "basic_machine_casing", "gelwood_sapling", "gelwood_log", "gelwood_leaves", "copper_cable", "insulated_cable", "solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor"]
    for name in blocks:
        drop = "voltworks:raw_tin" if name in ("tin_ore", "deepslate_tin_ore") else "voltworks:basic_machine_casing" if name in ("solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor") else None
        loot(name, drop)
    dump("data/forge/tags/blocks/ores/tin.json", {"replace": False, "values": ["voltworks:tin_ore", "voltworks:deepslate_tin_ore"]})
    for kind, values in {
        "ingots/tin": ["voltworks:tin_ingot"], "ingots/bronze": ["voltworks:bronze_ingot"],
        "ores/tin": ["voltworks:tin_ore", "voltworks:deepslate_tin_ore"],
        "plates/iron": ["voltworks:iron_plate"], "plates/copper": ["voltworks:copper_plate"], "plates/tin": ["voltworks:tin_plate"], "plates/bronze": ["voltworks:bronze_plate"],
        "dusts/copper": ["voltworks:copper_dust"], "dusts/tin": ["voltworks:tin_dust"], "dusts/iron": ["voltworks:iron_dust"], "dusts/gold": ["voltworks:gold_dust"], "dusts/bronze": ["voltworks:bronze_dust"], "dusts/coal": ["voltworks:coal_dust"],
        "raw_materials/tin": ["voltworks:raw_tin"], "rubber": ["voltworks:rubber"], "cables": ["voltworks:copper_cable", "voltworks:insulated_cable"],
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
    dump("data/voltworks/worldgen/configured_feature/gelwood_tree.json", {"type": "voltworks:gelwood_tree", "config": {}})
    dump("data/voltworks/worldgen/placed_feature/gelwood_tree.json", {"feature": "voltworks:gelwood_tree", "placement": [
        {"type": "minecraft:count", "count": 2}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"},
        {"type": "minecraft:biome"}]})
    for feature in ("tin_ore", "gelwood_tree"):
        dump(f"data/forge/worldgen/biome_modifiers/add_{feature}.json", {"type": "forge:add_features", "biomes": "#forge:is_overworld", "features": f"voltworks:{feature}", "step": "underground_ores" if feature == "tin_ore" else "vegetal_decoration"})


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
    """Write an original 3x3x3 air structure for Forge 47 GameTests."""
    blocks = []
    for z in range(3):
        for y in range(3):
            for x in range(3):
                blocks.append(_nbt_int_list("pos", [x, y, z]) +
                              _nbt_tag(3, "state", struct.pack(">i", 0)) + b"\0")
    palette = _nbt_tag(8, "Name", _nbt_name("minecraft:air")) + b"\0"
    root = _nbt_tag(10, "", _nbt_int_list("size", [3, 3, 3]) +
                    _nbt_compound_list("entities", []) +
                    _nbt_compound_list("blocks", blocks) +
                    _nbt_compound_list("palette", [palette]) +
                    _nbt_tag(3, "DataVersion", struct.pack(">i", 3120)) + b"\0")
    destination = MAIN / "data/voltworks/structures/empty3x3x3.nbt"
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(gzip.compress(root, compresslevel=9, mtime=0))


def main() -> None:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True, exist_ok=True)
    make_block_textures()
    make_item_textures()
    make_gui("machine_gui", "#6E9EAA", [(26, 35), (116, 35), (71, 62)], arrow=True)
    make_gui("generator_gui", "#D88435", [(26, 35), (116, 35)], arrow=False)
    make_gui("batbox_gui", "#62B982", [(26, 35), (26, 62)], arrow=False)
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
