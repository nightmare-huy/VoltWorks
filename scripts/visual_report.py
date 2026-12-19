#!/usr/bin/env python3
"""Create honest, high-resolution Voltworks visual previews from the mod PNGs.

These are generated asset previews, not Minecraft client screenshots.  Keep the
label in the image and in docs/screenshots/README.md so the distinction survives
copying a file into a pull request.
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance, ImageFont

from generate_assets import MAIN, ROOT, TEX, rgba, shade

OUT = ROOT / "docs/screenshots"
BACKGROUND = "#101920"
PANEL = "#1D2A33"
TEXT = "#D4E0DE"
MUTED = "#8EA2A8"
ACCENT = "#6E9EAA"
GREEN = "#62B982"


def font(size: int) -> ImageFont.ImageFont:
    # Do not use host fonts: CI and developer machines must produce identical PNGs.
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def texture(group: str, name: str) -> Image.Image:
    return Image.open(TEX / group / f"{name}.png").convert("RGBA")


def canvas(width: int, height: int, title: str, subtitle: str) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    image = Image.new("RGBA", (width, height), rgba(BACKGROUND))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        factor = 0.75 + 0.25 * y / max(1, height)
        draw.line((0, y, width, y), fill=rgba(shade(BACKGROUND, factor)))
    draw.rectangle((0, 0, width - 1, 63), fill=rgba("#17242C"))
    draw.line((0, 63, width, 63), fill=rgba(ACCENT), width=2)
    draw.text((24, 15), title, font=font(25), fill=rgba(TEXT))
    draw.text((24, 45), subtitle, font=font(12), fill=rgba(MUTED))
    draw.text((24, height - 27), "GENERATED ASSET PREVIEW  •  NOT AN IN-GAME SCREENSHOT",
              font=font(12), fill=rgba("#C59A62"))
    return image, draw


def save(image: Image.Image, name: str) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    image.save(OUT / name, optimize=True)
    print(f"Wrote {OUT / name}")


def face(image: Image.Image, source: Image.Image, quad: list[tuple[float, float]], brightness: float) -> None:
    """Map a square texture onto a parallelogram with nearest-neighbor sampling."""
    left = math.floor(min(p[0] for p in quad)) - 1
    top = math.floor(min(p[1] for p in quad)) - 1
    right = math.ceil(max(p[0] for p in quad)) + 1
    bottom = math.ceil(max(p[1] for p in quad)) + 1
    width, height = max(1, right - left), max(1, bottom - top)
    p0, p1, _p2, p3 = quad
    ax, ay = (p1[0] - p0[0]) / 16.0, (p1[1] - p0[1]) / 16.0
    bx, by = (p3[0] - p0[0]) / 16.0, (p3[1] - p0[1]) / 16.0
    determinant = ax * by - ay * bx
    if abs(determinant) < 0.0001:
        return
    ia, ib = by / determinant, -bx / determinant
    id_, ie = -ay / determinant, ax / determinant
    ic = -(ia * p0[0] + ib * p0[1])
    iff = -(id_ * p0[0] + ie * p0[1])
    # Pillow expects output-local coordinates, hence subtract the bbox origin.
    ic += ia * left + ib * top
    iff += id_ * left + ie * top
    transformed = source.transform((width, height), Image.Transform.AFFINE,
                                   (ia, ib, ic, id_, ie, iff), resample=Image.Resampling.NEAREST)
    transformed = ImageEnhance.Brightness(transformed).enhance(brightness)
    mask = Image.new("L", (width, height), 0)
    ImageDraw.Draw(mask).polygon([(x - left, y - top) for x, y in quad], fill=255)
    image.paste(transformed, (left, top), mask)


def cube(image: Image.Image, cx: int, top: int, width: int, depth: int,
         top_texture: Image.Image, left_texture: Image.Image, right_texture: Image.Image) -> None:
    half = width / 2
    diamond = width / 4
    draw = ImageDraw.Draw(image)
    draw.ellipse((cx - half * 0.85, top + diamond + depth - 8,
                  cx + half * 0.85, top + diamond + depth + 18), fill=rgba("#0A1116", 150))
    top_quad = [(cx, top), (cx + half, top + diamond),
                (cx, top + 2 * diamond), (cx - half, top + diamond)]
    left_quad = [(cx - half, top + diamond), (cx, top + 2 * diamond),
                 (cx, top + 2 * diamond + depth), (cx - half, top + diamond + depth)]
    right_quad = [(cx, top + 2 * diamond), (cx + half, top + diamond),
                  (cx + half, top + diamond + depth), (cx, top + 2 * diamond + depth)]
    face(image, top_texture, top_quad, 1.12)
    face(image, left_texture, left_quad, 0.88)
    face(image, right_texture, right_quad, 0.66)
    draw.line(top_quad + [top_quad[0]], fill=rgba("#0C151B"), width=2)
    draw.line(left_quad + [left_quad[0]], fill=rgba("#0C151B"), width=2)
    draw.line(right_quad + [right_quad[0]], fill=rgba("#0C151B"), width=2)
    draw.line((cx - half + 3, top + diamond + 2, cx - 3, top + 2 * diamond - 2),
              fill=rgba("#B3C0C0", 110), width=2)


def label(draw: ImageDraw.ImageDraw, x: int, y: int, text: str, width: int) -> None:
    draw.text((x, y), text, font=font(14), fill=rgba(TEXT), anchor="ma")
    if width <= 0:
        return


def render_blocks() -> None:
    columns, cell_w, cell_h = 4, 360, 310
    names = [
        "tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block",
        "basic_machine_casing", "gelwood_log", "gelwood_leaves", "copper_cable", "insulated_cable",
    ]
    machines = ["solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor"]
    entries = [(name, "block", name, name) for name in names]
    for machine in machines:
        entries.append((machine + " off", "machine", machine, "off"))
        entries.append((machine + " on", "machine", machine, "on"))
    rows = math.ceil((len(entries) + 1) / columns)
    image, draw = canvas(columns * cell_w, rows * cell_h + 90,
                         "Voltworks — LV industrial blocks",
                         "Original 16×16 textures • top-left lighting • LIT off/on • nearest-neighbor preview")
    for index, (title, kind, name, state) in enumerate(entries):
        col, row = index % columns, index // columns
        x, y = col * cell_w, 78 + row * cell_h
        draw.rounded_rectangle((x + 8, y, x + cell_w - 8, y + cell_h - 12), radius=8,
                               fill=rgba(PANEL), outline=rgba("#354852"))
        if kind == "machine":
            cube(image, x + cell_w // 2, y + 34, 150, 112,
                 texture("block", "machine_top"), texture("block", f"{name}_front_{state}"),
                 texture("block", "machine_side"))
        else:
            cube(image, x + cell_w // 2, y + 40, 150, 105 if "cable" not in name else 35,
                 texture("block", name), texture("block", name), texture("block", name))
        label(draw, x + cell_w // 2, y + 260, title, cell_w)
    # A small original gelwood tree completes the worldgen preview.
    index = len(entries)
    col, row = index % columns, index // columns
    x, y = col * cell_w, 78 + row * cell_h
    draw.rounded_rectangle((x + 8, y, x + cell_w - 8, y + cell_h - 12), radius=8,
                           fill=rgba(PANEL), outline=rgba("#354852"))
    cube(image, x + 180, y + 126, 62, 65, texture("block", "gelwood_log_top"),
         texture("block", "gelwood_log"), texture("block", "gelwood_log"))
    cube(image, x + 180, y + 62, 62, 65, texture("block", "gelwood_log_top"),
         texture("block", "gelwood_log"), texture("block", "gelwood_log"))
    for dx, dy in ((-62, 28), (0, 0), (62, 28)):
        cube(image, x + 180 + dx, y + 12 + dy, 72, 48,
             texture("block", "gelwood_leaves"), texture("block", "gelwood_leaves"),
             texture("block", "gelwood_leaves"))
    label(draw, x + cell_w // 2, y + 260, "gelwood tree", cell_w)
    save(image, "blocks-isometric.png")


def render_items() -> None:
    names = sorted(path.stem for path in (TEX / "item").glob("*.png"))
    block_items = ["tin_ore", "deepslate_tin_ore", "tin_block", "bronze_block", "coal_block",
                   "basic_machine_casing", "gelwood_sapling", "gelwood_log", "gelwood_leaves",
                   "copper_cable", "insulated_cable", "solid_fuel_generator", "batbox",
                   "electric_furnace", "macerator", "extractor", "compressor"]
    entries = [(name, "item") for name in names] + [(name, "block") for name in block_items]
    columns, cell_w, cell_h = 5, 220, 205
    rows = math.ceil(len(entries) / columns)
    image, draw = canvas(columns * cell_w, rows * cell_h + 90, "Voltworks — items and tools",
                         "All registered item icons • 16×16 source art enlarged with Nearest Neighbor")
    for index, (name, group) in enumerate(entries):
        col, row = index % columns, index // columns
        x, y = col * cell_w, 78 + row * cell_h
        draw.rounded_rectangle((x + 7, y, x + cell_w - 7, y + cell_h - 10), radius=7,
                               fill=rgba(PANEL), outline=rgba("#354852"))
        if group == "block" and name.endswith(("generator", "batbox", "furnace", "macerator", "extractor", "compressor")):
            source = texture("block", name + "_front_off")
        else:
            source = texture(group, name)
        enlarged = source.resize((96, 96), Image.Resampling.NEAREST)
        image.alpha_composite(enlarged, (x + (cell_w - 96) // 2, y + 20))
        label(draw, x + cell_w // 2, y + 139, name.replace("_", " "), cell_w)
        draw.text((x + cell_w // 2, y + 163), f"{group} • 16×16", font=font(11),
                  fill=rgba(MUTED), anchor="ma")
    save(image, "items-grid.png")


def paste_item(image: Image.Image, group: str, name: str, x: int, y: int) -> None:
    path = TEX / group / f"{name}.png"
    icon = Image.open(path if path.exists() else TEX / "block" / f"{name}.png").convert("RGBA")
    image.alpha_composite(icon, (x, y))


def render_gui(name: str, stored: int, maximum: int, progress: int, max_progress: int) -> None:
    base = texture("gui", name)
    source = Image.new("RGBA", (256, 256), rgba("#111A21"))
    source.alpha_composite(base)
    draw = ImageDraw.Draw(source)
    accent = GREEN if name == "batbox_gui" else ACCENT
    width = max(0, min(154, stored * 154 // maximum))
    draw.rectangle((11, 53, 11 + width, 58), fill=rgba(accent))
    for tick in range(15, 154, 15):
        draw.line((11 + tick, 57, 12 + tick, 58), fill=rgba("#33464F"))
    arrow = base.crop((176, 0, 200, 8))
    progress_width = max(0, min(24, progress * 24 // max_progress)) if max_progress > 0 else 0
    if progress_width:
        source.alpha_composite(arrow.crop((0, 0, progress_width, 8)), (52, 35))
    if name == "machine_gui":
        paste_item(source, "item", "tin_ore", 26, 35)
        paste_item(source, "item", "tin_dust", 116, 35)
        paste_item(source, "item", "re_battery", 71, 62)
        title = "Electric Furnace / Macerator"
    elif name == "generator_gui":
        paste_item(source, "item", "re_battery", 116, 35)
        # Original coal lump drawn for the fuel slot (the mod has no coal item art).
        coal = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        cd = ImageDraw.Draw(coal)
        cd.polygon([(3, 7), (6, 3), (11, 3), (14, 7), (12, 13), (5, 13)],
                   fill=rgba("#2A2A2E"), outline=rgba("#141417"))
        cd.polygon([(6, 4), (10, 4), (11, 6), (7, 7)], fill=rgba("#45454C"))
        cd.point((7, 5), fill=rgba("#6A6A74"))
        source.alpha_composite(coal, (26, 35))
        title = "Solid Fuel Generator"
    else:
        paste_item(source, "item", "re_battery", 26, 35)
        paste_item(source, "item", "re_battery", 26, 62)
        title = "LV BatBox"
    # Enlarge the complete 256×256 GUI, including its sprite region.
    enlarged = source.resize((768, 768), Image.Resampling.NEAREST)
    image = Image.new("RGBA", (800, 850), rgba(BACKGROUND))
    image.alpha_composite(enlarged, (16, 48))
    d = ImageDraw.Draw(image)
    # Draw report text after scaling, rather than blurring tiny font glyphs.
    d.text((16 + 8 * 3, 48 + 7 * 3), title, font=font(18), fill=rgba(TEXT))
    d.text((16 + 8 * 3, 48 + 20 * 3), f"{stored:,} / {maximum:,} VU", font=font(18), fill=rgba("#B9D6DF"))
    d.text((16 + 150 * 3, 48 + 20 * 3), "LV", font=font(16), fill=rgba(accent))
    d.text((16 + 116 * 3, 48 + 24 * 3), f"{progress}/{max_progress} ticks", font=font(14), fill=rgba(MUTED))
    d.text((16, 14), f"{title} — filled VU/progress preview", font=font(20), fill=rgba(TEXT))
    d.text((16, 824), "GENERATED GUI PREVIEW  •  NOT AN IN-GAME SCREENSHOT", font=font(12), fill=rgba("#C59A62"))
    save(image, f"{name.replace('_gui', '')}-gui.png")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    render_blocks()
    render_items()
    render_gui("machine_gui", 32_000, 40_000, 96, 160)
    render_gui("batbox_gui", 32_000, 40_000, 0, 0)
    render_gui("generator_gui", 3_200, 4_000, 0, 0)
    (OUT / "README.md").write_text(
        "# Voltworks visual report\n\n"
        "These PNG files are **generated asset previews**, not genuine Minecraft client screenshots.\n"
        "They are rendered from the original 16×16 textures and 256×256 GUI assets with Pillow;\n"
        "all enlargement uses Nearest Neighbor. They are committed so the LV design can be reviewed\n"
        "without a graphics runtime. Real client captures, when available, belong in a separate CI artifact.\n\n"
        "- `blocks-isometric.png`: blocks, cables, ore, machines in off/on states, and gelwood tree.\n"
        "- `items-grid.png`: item icons, plates, dusts, battery, wrench, and Tree Tap.\n"
        "- `machine-gui.png`: full machine GUI with filled VU bar and progress arrow.\n"
        "- `batbox-gui.png`: full BatBox GUI with top/bottom battery slots and LV charge scale.\n"
        "- `generator-gui.png`: full generator GUI with fuel and RE-Battery charge slots.\n\n"
        "Regenerate with `python3 scripts/generate_assets.py && python3 scripts/visual_report.py`.\n",
        encoding="utf-8")


if __name__ == "__main__":
    main()
