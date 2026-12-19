#!/usr/bin/env python3
"""Deterministic Voltworks textures and starting data.

Textures are ASSEMBLED from vendored source art instead of being drawn from
scratch: vanilla Minecraft textures (Mojang, mirrored on GitHub), Mekanism
(MIT) and Create (MIT) pieces live in ``scripts/texture_sources/`` together
with the provenance note in ``docs/THIRD_PARTY_TEXTURES.md``.  Transforms are
limited to lossless operations: cropping first animation frames, luminance
duotone ramps, indicator recolors and compositing bands onto panels.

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


def recolor_green(image: Image.Image, to: tuple[int, int, int]) -> Image.Image:
    """Extinguish green indicator pixels (BatBox off state)."""
    source = image.load()
    output = image.copy()
    target = output.load()
    for y in range(image.height):
        for x in range(image.width):
            red, green, blue, alpha = source[x, y]
            if alpha and green > red + 18 and green > blue + 18:
                target[x, y] = (*to, alpha)
    return output


def make_block_textures() -> None:
    direct = {
        "tin_ore": "mekanism/block/tin_ore.png",
        "deepslate_tin_ore": "mekanism/block/deepslate_tin_ore.png",
        "tin_block": "mekanism/block/block_tin.png",
        "bronze_block": "mekanism/block/block_bronze.png",
        "coal_block": "vanilla/blocks/coal_block.png",
        "basic_machine_casing": "mekanism/block/steel_casing.png",
        "machine_side": "mekanism/block/steel_casing.png",
        "machine_top": "mekanism/block/steel_casing.png",
        "machine_bottom": "mekanism/block/steel_casing.png",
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
    # Cables: a Mekanism conductor band rotated onto a dark sheath derived
    # from the vanilla iron block.
    for name, band, band_dark, band_light, bg_dark, bg_light in (
        ("copper_cable", "mekanism/block/basic_universal_cable.png",
         "#7A3E1E", "#F6C79B", "#12151A", "#2A3037"),
        ("insulated_cable", "mekanism/block/basic_pressurized_tube.png",
         "#20262B", "#5A646D", "#15181B", "#333A41"),
    ):
        canvas = duotone(load_src("vanilla/blocks/iron_block.png"), bg_dark, bg_light)
        strip = frame16(load_src(band)).rotate(90, expand=False)
        canvas.alpha_composite(duotone(strip, band_dark, band_light))
        save(canvas, "block", name)
    # Machine fronts: Mekanism machine faces (animated frames flattened to the
    # first frame). The solid-fuel generator keeps the vanilla furnace face,
    # which also provides the lit variant.
    fronts = {
        "electric_furnace": ("mekanism/block/energized_smelter/front.png",
                             "mekanism/block/energized_smelter/front_active.png"),
        "macerator": ("mekanism/block/crusher/front.png",
                      "mekanism/block/crusher/front_active.png"),
        "extractor": ("mekanism/block/enrichment_chamber/front.png",
                      "mekanism/block/enrichment_chamber/front_active.png"),
        "compressor": ("mekanism/block/osmium_compressor/front.png",
                       "mekanism/block/osmium_compressor/front_active.png"),
        "solid_fuel_generator": ("vanilla/blocks/furnace_front.png",
                                 "vanilla/blocks/furnace_front_on.png"),
    }
    for kind, (off, on) in fronts.items():
        save(frame16(load_src(off)), "block", f"{kind}_front_off")
        save(frame16(load_src(on)), "block", f"{kind}_front_on")
    # BatBox: Mekanism bin face; the off state extinguishes its green LEDs.
    bin_face = frame16(load_src("mekanism/block/bin_front.png"))
    save(recolor_green(bin_face, (46, 52, 58)), "block", "batbox_front_off")
    save(bin_face, "block", "batbox_front_on")


def make_item_textures() -> None:
    direct = {
        "raw_tin": "mekanism/item/raw_tin.png",
        "tin_ingot": "mekanism/item/ingot_tin.png",
        "bronze_ingot": "mekanism/item/ingot_bronze.png",
        "tin_dust": "mekanism/item/dust_tin.png",
        "bronze_dust": "mekanism/item/dust_bronze.png",
        "copper_dust": "mekanism/item/dust_copper.png",
        "iron_dust": "mekanism/item/dust_iron.png",
        "gold_dust": "mekanism/item/dust_gold.png",
        "coal_dust": "mekanism/item/dust_coal.png",
        "electronic_circuit": "mekanism/item/basic_control_circuit.png",
        "re_battery": "mekanism/item/energy_tablet.png",
        "wrench": "create/item/wrench.png",
        "tree_tap": "create/block/spout.png",
        "iron_plate": "create/item/iron_sheet.png",
        "copper_plate": "create/item/copper_sheet.png",
        "bronze_plate": "create/item/brass_sheet.png",
    }
    for name, source in direct.items():
        save(frame16(load_src(source)), "item", name)
    # Tin plate: the Create iron sheet pushed onto the Voltworks tin ramp.
    save(duotone(frame16(load_src("create/item/iron_sheet.png")),
                 "#7E8C8C", "#DCEAE7"), "item", "tin_plate")
    # Rubber and resin share the vanilla slime silhouette on two ramps.
    slime = frame16(load_src("vanilla/items/slime_ball.png"))
    save(duotone(slime, "#0E1114", "#40474E"), "item", "rubber")
    save(duotone(slime, "#8A5518", "#FFDF9A"), "item", "sticky_resin")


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
    # Inventory icons assembled from the matching block textures.
    icon_sources = {
        "machine": "mekanism/block/steel_casing.png",
        "generator": "vanilla/blocks/furnace_front.png",
        "batbox": "mekanism/block/bin_front.png",
    }
    key = name.split("_")[0]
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
    make_gui("machine_gui", [(26, 35), (116, 35), (71, 62)], arrow=True)
    make_gui("generator_gui", [(26, 35), (116, 35)], arrow=False)
    make_gui("batbox_gui", [(26, 35), (26, 62)], arrow=False)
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
