# Third-party texture attribution

Voltworks does not draw its textures procedurally. Every PNG under
`src/main/resources/assets/voltworks/textures/` is assembled by
`scripts/generate_assets.py` from vendored source art that lives in
`scripts/texture_sources/`. The exact output → source mapping is recorded in
`scripts/texture_sources/SOURCES.json`.

## Sources

| Source | Upstream | License | Used for |
| --- | --- | --- | --- |
| IndustrialCraft 2 (community edition sources) | `SISE-Team/IndustrialCraft2-CE` on GitHub (branch `main`) | No license grant upstream (all rights reserved by the IC2 team); used here at the direction of the project owner for in-game mod assets | Machine fronts with active variants (Electric Furnace, Macerator, Extractor, Compressor, Generator), BatBox face, machine hull side/top/bottom, copper cable (bare + white-insulated) |
| GregTech: Community Edition | `GregTechCEu/GregTech` on GitHub (branch `master`) | LGPL-3.0 | Wrench item |
| Minecraft: Java Edition 1.20.1 textures | Mojang AB (mirrors: `CuckooWebClient/CuckooWebClient.github.io` for blocks/items, `JamDoggie/sticks-and-stones` for `gui/furnace.png`) | © Mojang. All rights reserved; used here as game assets inside a Minecraft mod, not redistributed as a standalone pack | GUI chrome (`gui/furnace.png`), coal lump, slime ball, iron block (duotone base), dark oak/oak wood, coal block |
| Mekanism 26.4 | `mekanism/Mekanism` on GitHub (branch `26.4`) | MIT | Ores, metal blocks, dusts/ingots/raw metals, energy tablet, control circuit, `gui/bar_base.png` |
| Create (mc1.16/dev) | `simibubi/Create` on GitHub (branch `mc1.16/dev`) | MIT | Metal sheets (plates), Tree Tap (`spout`) |

IC2 carries no open-source license; this repository records that fact rather
than implying permission. If the IC2 team requests it, those outputs can be
swapped back to the Mekanism/vanilla pipeline in one place
(`scripts/generate_assets.py`).

## Allowed transforms

The pipeline only performs lossless or explicitly reversible operations on the
vendored sources:

- `first_frame_or_16` — crop the first frame of an animated strip, or box-reduce a 32×32 detail texture to 16×16;
- `duotone(dark,light)` — remap source luminance onto a two-color ramp while keeping the alpha channel (gelwood wood/leaves/sapling, tin plate, rubber, sticky resin);
- `gui_assemble` — crop/composite pieces of `furnace.png` and `bar_base.png` onto the 256×256 menu sheet at the slot coordinates used by `MachineMenu`.

Notes on individual outputs:

- IC2 ships no active variant for the BatBox face, so `batbox_front_off`
  and `batbox_front_on` are the same source texture.
- The insulated cable uses IC2's default insulation color (`white`, per the
  IC2 `insulated_copper_cable` blockstate).

No AI-generated or hand-painted art is introduced by this repository.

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
