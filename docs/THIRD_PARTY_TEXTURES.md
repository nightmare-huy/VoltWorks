# Third-party texture attribution

Most Voltworks textures are assembled by `scripts/generate_assets.py` from
vendored source art that lives in `scripts/texture_sources/`. A growing set
of outputs (ingots, the tree tap, all electric tools, the manual, the
BatPack, the scanner, upgrade cards, the mod icon) is **original pixel art
drawn procedurally inside the generator** and uses no third-party pixels.
The exact output → source mapping for vendored outputs is recorded in
`scripts/texture_sources/SOURCES.json`; original outputs are listed under
`original_art` in the same file.

## Sources

| Source | Upstream | License | Used for |
| --- | --- | --- | --- |
| IndustrialCraft 2 (community edition sources) | `SISE-Team/IndustrialCraft2-CE` on GitHub (branch `main`) | No license grant upstream (all rights reserved by the IC2 team); used here at the direction of the project owner for in-game mod assets | Machine fronts with active variants (Electric Furnace, Macerator, Extractor, Compressor, Generator), BatBox face, machine hull side/top/bottom, copper cable (bare + white-insulated) |
| GregTech: Community Edition | `GregTechCEu/GregTech` on GitHub (branch `master`) | LGPL-3.0 | Wrench item |
| Minecraft: Java Edition 1.20.1 textures | Mojang AB (mirrors: `CuckooWebClient/CuckooWebClient.github.io` for blocks/items, `JamDoggie/sticks-and-stones` for `gui/furnace.png`) | © Mojang. All rights reserved; used here as game assets inside a Minecraft mod, not redistributed as a standalone pack | GUI chrome (`gui/furnace.png`), coal lump, slime ball, iron block (duotone base), dark oak/oak wood, coal block |
| Mekanism 26.4 | `mekanism/Mekanism` on GitHub (branch `26.4`) | MIT | Ores, metal blocks, dusts (with the `add_volume` depth pass), raw tin, energy tablet, control circuit, `gui/bar_base.png` |
| Create (mc1.16/dev) | `simibubi/Create` on GitHub (branch `mc1.16/dev`) | MIT | Metal sheets (plates, with the `add_volume` depth pass) |

IC2 carries no open-source license; this repository records that fact rather
than implying permission. If the IC2 team requests it, those outputs can be
swapped back to the Mekanism/vanilla pipeline in one place
(`scripts/generate_assets.py`).

## Allowed transforms

Vendored sources only receive lossless or explicitly reversible operations:

- `first_frame_or_16` — crop the first frame of an animated strip, or box-reduce a 32×32 detail texture to 16×16;
- `duotone(dark,light)` — remap source luminance onto a two-color ramp while keeping the alpha channel (gelwood wood/leaves/sapling, tin plate, rubber, sticky resin);
- `add_volume` — deterministic top-light gradient, coordinate-hash speckle and a darker bottom edge applied to dusts and plates (silhouette unchanged, byte-stable across runs);
- `gui_assemble` — crop/composite pieces of `furnace.png` and `bar_base.png` onto the 256×256 menu sheet at the slot coordinates used by `MachineMenu`.

## Original procedural outputs

Drawn from scratch in `scripts/generate_assets.py` (palette informed by
Mekanism/GregTech/IC2/Classic-industrial aesthetics, no copied pixels):

- `tin_ingot`, `bronze_ingot` — JAPPA-style three-face ingots with bevels and top highlight;
- `tree_tap` — wooden saddle spout;
- `mining_drill`, `diamond_drill`, `chainsaw`, `wire_cutters`, `soft_mallet`, `multi_tool`, `batpack`, `ore_scanner`, `voltworks_manual`, `overclocker_upgrade`, `energy_upgrade`;
- ores and metal blocks — `aluminum_ore`, `deepslate_nickel_ore`, `nickel_ore`, `aluminum_block`, `steel_block`, `cupronickel_heating_coil`, `mv_machine_casing`;
- machine faces — `transformer_front/_side/_top`, `mfe_front_off/_on`, `geothermal_front`, `solar_top`, `bronze_boiler_front_off/_on`, the `*_front_off/_on` pairs for the MV lineup, boilers, multiblock parts and `multiblock_hatch`, plus `gold_cable` and `insulated_gold_cable`;
- fluids — `steam`, `oxygen`, `hydrogen`, `liquid_rubber` still/flow pairs;
- materials — steel/nickel/invar/aluminum/titanium dusts, ingots and plates, `raw_nickel`, `raw_aluminum`, metal rods and wires, `carbon_fiber`, `carbon_mesh`, `carbon_plate`, `advanced_circuit`, `steel_turbine_rotor`, `titanium_carbon_turbine_rotor`, `liquid_rubber_bucket`;
- phase-five gear — `mining_laser`, `jetpack`, `lappack` and the four `nano_*` armour pieces;
- the mod icon (`icon.png`, `voltworks.png`).

Notes on individual outputs:

- IC2 ships no active variant for the BatBox face, so `batbox_front_off`
  and `batbox_front_on` are the same source texture.
- The insulated cable uses IC2's default insulation color (`white`, per the
  IC2 `insulated_copper_cable` blockstate).

## Deliberately excluded

- Applied Energistics 2, Immersive Engineering, Botania — license field
  `NOASSERTION` upstream; not used.

## Regeneration

```bash
python3 scripts/generate_assets.py   # reassembles textures from texture_sources/
python3 scripts/visual_report.py     # rebuilds docs/screenshots previews
python3 scripts/validate_assets.py   # dimensions, references, JSON, previews
```

The vendored sources are committed; regeneration requires no network access.
