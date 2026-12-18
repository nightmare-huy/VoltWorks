#!/usr/bin/env python3
"""Deterministic, original pixel art and starting data for Voltworks.

No third-party art is used. Run with: .venv/bin/python scripts/generate_assets.py
"""
from __future__ import annotations

import json
import math
import random
import shutil
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "src/main/resources"
GEN = ROOT / "src/generated/resources"
TEX = MAIN / "assets/voltworks/textures"
OUT = GEN


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    value = hex_color.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def noise(base: str, seed: int, amount: int = 18, size: int = 16) -> Image.Image:
    rng = random.Random(seed)
    color = rgba(base)
    image = Image.new("RGBA", (size, size), color)
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            delta = rng.randint(-amount, amount)
            pixels[x, y] = tuple(max(0, min(255, c + delta)) for c in color[:3]) + (255,)
    return image


def save(image: Image.Image, group: str, name: str) -> None:
    path = TEX / group / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def outline(draw: ImageDraw.ImageDraw, points, color="#101820", width=1) -> None:
    draw.line(points + [points[0]], fill=rgba(color), width=width, joint="curve")


def metal_base(seed: int, accent: str = "#42B7C7") -> tuple[Image.Image, ImageDraw.ImageDraw]:
    image = noise("#38434D", seed, 13)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 15, 15), outline=rgba("#151D25"), width=1)
    draw.line((1, 1, 14, 1), fill=rgba("#65727B"))
    draw.line((1, 14, 14, 14), fill=rgba("#202A32"))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        draw.rectangle((x, y, x + 1, y + 1), fill=rgba("#A0ABB0"))
        draw.point((x, y), fill=rgba("#E1E7E5"))
    draw.rectangle((4, 4, 11, 11), outline=rgba("#202B34"))
    draw.line((5, 12, 10, 12), fill=rgba(accent))
    return image, draw


def machine_front(kind: str, lit: bool) -> Image.Image:
    accents = {
        "solid_fuel_generator": "#F29A38", "batbox": "#55C77A",
        "electric_furnace": "#E46F45", "macerator": "#78B7D0",
        "extractor": "#B78ADE", "compressor": "#8FA7B5",
    }
    image, draw = metal_base(sum(ord(c) for c in kind) + (100 if lit else 0), accents[kind])
    accent = accents[kind] if lit else "#53616A"
    # Recessed front panel and a unique industrial pictogram.
    draw.rectangle((3, 3, 12, 12), fill=rgba("#26333C"), outline=rgba("#111920"))
    if kind == "solid_fuel_generator":
        draw.polygon([(7, 3), (10, 7), (9, 11), (5, 11), (4, 8)], fill=rgba(accent))
        draw.polygon([(7, 6), (8, 8), (7, 10), (6, 8)], fill=rgba("#FFE09A" if lit else "#75848A"))
    elif kind == "batbox":
        draw.rectangle((5, 5, 10, 11), outline=rgba(accent), width=1)
        draw.rectangle((6, 4, 9, 4), fill=rgba(accent))
        draw.line((6, 7, 9, 7), fill=rgba(accent))
        draw.line((6, 9, 9, 9), fill=rgba(accent))
        # Output port arrow, rotated with the block facing.
        draw.polygon([(12, 7), (15, 7), (15, 5), (15, 9)], fill=rgba(accent))
    elif kind == "electric_furnace":
        draw.rectangle((5, 5, 10, 11), outline=rgba(accent))
        draw.line((6, 7, 9, 7), fill=rgba(accent))
        draw.polygon([(7, 8), (9, 10), (7, 11), (6, 9)], fill=rgba("#FFD37A" if lit else accent))
    elif kind == "macerator":
        for angle in (0, 90, 180, 270):
            rad = math.radians(angle)
            x = 8 + int(round(math.cos(rad) * 4))
            y = 8 + int(round(math.sin(rad) * 4))
            draw.line((8, 8, x, y), fill=rgba(accent), width=2)
        draw.ellipse((6, 6, 9, 9), fill=rgba("#D5E2E5" if lit else accent))
    elif kind == "extractor":
        draw.polygon([(8, 3), (11, 8), (10, 11), (6, 11), (5, 8)], fill=rgba(accent))
        draw.ellipse((6, 7, 9, 10), fill=rgba("#E4C7FF" if lit else "#65747C"))
    else:
        draw.line((5, 5, 11, 5), fill=rgba(accent), width=2)
        draw.line((8, 5, 8, 11), fill=rgba(accent), width=2)
        draw.polygon([(5, 10), (11, 10), (8, 13)], fill=rgba(accent))
    # Status lamp and ventilation slots.
    draw.rectangle((12, 2, 13, 3), fill=rgba("#69F0A0" if lit else "#35434A"))
    for y in (5, 7, 9):
        draw.line((2, y, 3, y), fill=rgba("#82909A"))
    return image


def make_block_textures() -> None:
    for name, base, ore in (("tin_ore", "#777D80", "#B9D4D2"), ("deepslate_tin_ore", "#3E464D", "#A9C7C9")):
        image = noise(base, 10 + len(name), 22)
        draw = ImageDraw.Draw(image)
        rng = random.Random(name)
        for _ in range(8):
            x, y = rng.randint(1, 12), rng.randint(1, 12)
            draw.rectangle((x, y, min(14, x + 2), min(14, y + 2)), fill=rgba(ore))
            draw.point((x, y), fill=rgba("#E5F2ED"))
        save(image, "block", name)
    for name, color in (("tin_block", "#A9C7C9"), ("bronze_block", "#B87845"), ("coal_block", "#343A40")):
        image, draw = metal_base(50 + len(name), color)
        draw.rectangle((3, 3, 12, 12), fill=rgba(color), outline=rgba("#202830"))
        for i in range(3, 13, 3):
            draw.line((i, 4, i, 11), fill=rgba("#D5E0DD", 100))
        save(image, "block", name)
    image = noise("#6B4930", 71, 20)
    draw = ImageDraw.Draw(image)
    for x in (2, 5, 9, 13):
        draw.line((x, 0, x + 1, 15), fill=rgba("#3E2B22"))
        draw.line((x + 1, 1, x + 1, 14), fill=rgba("#A37345"))
    save(image, "block", "gelwood_log")
    image = noise("#A47A4C", 72, 12)
    draw = ImageDraw.Draw(image)
    for radius in (2, 5, 7):
        draw.ellipse((8 - radius, 8 - radius, 8 + radius, 8 + radius), outline=rgba("#5C3D29"))
    save(image, "block", "gelwood_log_top")
    image = noise("#315F3B", 73, 28)
    draw = ImageDraw.Draw(image)
    rng = random.Random(73)
    for _ in range(35):
        x, y = rng.randrange(16), rng.randrange(16)
        draw.point((x, y), fill=rgba(rng.choice(["#5C8B4D", "#214C32", "#79A85B"])))
    save(image, "block", "gelwood_leaves")
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.line((8, 15, 8, 6), fill=rgba("#6B4930"), width=2)
    for points in ([(8, 8), (3, 4), (5, 2), (8, 5)], [(8, 7), (13, 3), (14, 6), (9, 9)], [(8, 11), (3, 8), (4, 12)]):
        draw.polygon(points, fill=rgba("#4F8A4B"), outline=rgba("#234C32"))
    save(image, "block", "gelwood_sapling")
    for name, accent in (("copper_cable", "#D47B45"), ("insulated_cable", "#34454F")):
        image = noise("#27333B", 90 + len(name), 8)
        draw = ImageDraw.Draw(image)
        draw.rectangle((0, 5, 15, 10), fill=rgba("#161E24"), outline=rgba("#101519"))
        draw.line((0, 7, 15, 7), fill=rgba(accent), width=2)
        draw.line((0, 9, 15, 9), fill=rgba("#E2A15E" if name == "copper_cable" else "#52717B"))
        save(image, "block", name)
    image, draw = metal_base(101, "#D19A45")
    draw.rectangle((4, 4, 11, 11), fill=rgba("#53616A"), outline=rgba("#202A32"))
    for x in range(4, 12, 2):
        draw.line((x, 5, x + 2, 10), fill=rgba("#D19A45"))
    save(image, "block", "basic_machine_casing")
    for name in ("machine_side", "machine_top", "machine_bottom"):
        image, draw = metal_base(110 + len(name), "#42B7C7")
        if name == "machine_top":
            for x in (5, 8, 11):
                draw.line((x, 4, x, 11), fill=rgba("#1E2A32"), width=2)
        if name == "machine_bottom":
            draw.rectangle((4, 4, 11, 11), fill=rgba("#27333B"))
        save(image, "block", name)
    for kind in ("solid_fuel_generator", "batbox", "electric_furnace", "macerator", "extractor", "compressor"):
        for state in ("off", "on"):
            save(machine_front(kind, state == "on"), "block", f"{kind}_front_{state}")


def item_image(kind: str, color: str, seed: int) -> Image.Image:
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    c = rgba(color)
    dark = rgba("#18232B")
    if kind == "ingot":
        points = [(3, 5), (12, 5), (14, 11), (1, 11)]
        draw.polygon(points, fill=c, outline=dark)
        draw.line((4, 6, 11, 6), fill=rgba("#F0D6A0", 180), width=1)
        draw.line((3, 10, 12, 10), fill=rgba("#5B3828", 150))
    elif kind == "raw":
        draw.polygon([(2, 10), (4, 4), (9, 2), (14, 6), (12, 13), (5, 14)], fill=c, outline=dark)
        draw.line((5, 5, 9, 4, 11, 7), fill=rgba("#E1EFEA"))
        draw.point((6, 10), fill=rgba("#6D8588"))
    elif kind == "dust":
        for x, y, r in ((5, 10, 3), (9, 9, 4), (11, 12, 2), (4, 13, 2)):
            draw.ellipse((x - r, y - r, x + r, y + r), fill=c, outline=dark)
        draw.point((8, 6), fill=rgba("#F0F0E0"))
    elif kind == "plate":
        draw.rounded_rectangle((2, 4, 13, 12), radius=2, fill=c, outline=dark)
        draw.line((4, 5, 11, 5), fill=rgba("#E7E4D5"))
        for x, y in ((4, 7), (11, 7), (4, 10), (11, 10)):
            draw.point((x, y), fill=dark)
    elif kind == "rubber":
        draw.rounded_rectangle((2, 4, 13, 12), radius=3, fill=c, outline=dark)
        draw.line((4, 6, 11, 6), fill=rgba("#61717A"))
        draw.line((4, 10, 11, 10), fill=rgba("#101820"))
    elif kind == "resin":
        draw.polygon([(8, 1), (12, 7), (13, 11), (10, 14), (5, 14), (3, 10), (4, 6)], fill=c, outline=dark)
        draw.ellipse((6, 6, 9, 10), fill=rgba("#FFE080"))
    elif kind == "circuit":
        draw.rectangle((2, 3, 13, 12), fill=rgba("#28634C"), outline=dark)
        for y in (5, 8, 11):
            draw.line((4, y, 11, y), fill=rgba("#79C78D"))
        for x, y in ((4, 5), (11, 5), (7, 8), (4, 11), (11, 11)):
            draw.rectangle((x - 1, y - 1, x + 1, y + 1), fill=rgba("#D85B4A" if x == 7 else "#D6B45A"))
    elif kind == "battery":
        draw.rounded_rectangle((3, 2, 12, 14), radius=2, fill=rgba("#3B4750"), outline=dark)
        draw.rectangle((5, 1, 10, 3), fill=rgba("#AAB7B8"), outline=dark)
        draw.rectangle((5, 5, 10, 12), fill=rgba("#263038"), outline=rgba(color))
        draw.polygon([(8, 5), (6, 9), (8, 9), (7, 12), (11, 7), (9, 7)], fill=rgba(color))
    elif kind == "wrench":
        draw.line((4, 13, 12, 4), fill=dark, width=4)
        draw.line((4, 12, 11, 4), fill=c, width=2)
        draw.arc((9, 1, 15, 7), 30, 300, fill=c, width=2)
        draw.arc((1, 10, 7, 16), 180, 450, fill=c, width=2)
    elif kind == "tap":
        draw.line((3, 12, 11, 4), fill=dark, width=4)
        draw.line((3, 11, 10, 4), fill=c, width=2)
        draw.rectangle((9, 2, 14, 5), fill=c, outline=dark)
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


def make_gui(name: str, accent: str) -> None:
    image = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, 175, 165), radius=3, fill=rgba("#26333C"), outline=rgba("#101820"), width=2)
    draw.rectangle((3, 3, 172, 162), outline=rgba("#53636D"))
    draw.line((5, 16, 170, 16), fill=rgba(accent))
    draw.rectangle((10, 52, 165, 59), fill=rgba("#111A20"), outline=rgba("#71818A"))
    for x, y in ((26, 35), (116, 35), (71, 62)):
        draw.rectangle((x - 1, y - 1, x + 17, y + 17), fill=rgba("#17232B"), outline=rgba("#71818A"))
        draw.line((x, y, x + 16, y), fill=rgba("#101820"))
    for row in range(3):
        for col in range(9):
            x, y = 8 + col * 18, 84 + row * 18
            draw.rectangle((x - 1, y - 1, x + 17, y + 17), fill=rgba("#17232B"), outline=rgba("#53636D"))
    for col in range(9):
        x, y = 8 + col * 18, 142
        draw.rectangle((x - 1, y - 1, x + 17, y + 17), fill=rgba("#17232B"), outline=rgba("#53636D"))
    # Progress arrow sprite lives outside the visible 176x166 panel.
    draw.polygon([(176, 2), (190, 2), (190, 0), (198, 4), (190, 8), (190, 6), (176, 6)], fill=rgba(accent))
    save(image, "gui", name)
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(icon)
    if name == "machine_gui":
        d.polygon([(9, 1), (3, 9), (7, 9), (5, 15), (13, 6), (9, 6)], fill=rgba(accent), outline=rgba("#101820"))
    else:
        d.rectangle((3, 3, 12, 13), outline=rgba(accent), width=2)
        d.line((5, 6, 10, 6), fill=rgba(accent), width=2)
        d.line((5, 9, 10, 9), fill=rgba(accent), width=2)
    save(icon, "gui", f"icon_{name.split('_')[0]}")


def make_icon() -> None:
    image = Image.new("RGBA", (256, 256), rgba("#17232B"))
    draw = ImageDraw.Draw(image)
    for i in range(0, 256, 16):
        draw.line((i, 0, i, 255), fill=rgba("#22333D"))
        draw.line((0, i, 255, i), fill=rgba("#22333D"))
    draw.rounded_rectangle((28, 28, 228, 228), radius=24, fill=rgba("#38434D"), outline=rgba("#42B7C7"), width=8)
    draw.polygon([(145, 42), (70, 142), (122, 142), (90, 214), (190, 102), (137, 102)], fill=rgba("#55C77A"), outline=rgba("#101820"))
    draw.line((55, 55, 85, 55), fill=rgba("#D19A45"), width=8)
    draw.line((171, 201, 201, 201), fill=rgba("#D19A45"), width=8)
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
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "max_inclusive": {"above_bottom": 72}, "min_inclusive": {"above_bottom": 0}}},
        {"type": "minecraft:biome"}]})
    dump("data/voltworks/worldgen/configured_feature/gelwood_tree.json", {"type": "voltworks:gelwood_tree", "config": {}})
    dump("data/voltworks/worldgen/placed_feature/gelwood_tree.json", {"feature": "voltworks:gelwood_tree", "placement": [
        {"type": "minecraft:count", "count": 2}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "max_inclusive": {"above_bottom": 80}, "min_inclusive": {"above_bottom": 40}}},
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


def main() -> None:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True, exist_ok=True)
    make_block_textures()
    make_item_textures()
    make_gui("machine_gui", "#42B7C7")
    make_gui("batbox_gui", "#55C77A")
    make_icon()
    make_models_and_states()
    make_lang()
    make_recipes()
    make_loot_and_tags()
    make_worldgen()
    write_manifest()
    print(f"Generated Voltworks assets in {MAIN} and starting data in {OUT}")


if __name__ == "__main__":
    main()
