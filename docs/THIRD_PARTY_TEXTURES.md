# Third-party texture attribution

Voltworks no longer draws its textures procedurally. Every PNG under
`src/main/resources/assets/voltworks/textures/` is assembled by
`scripts/generate_assets.py` from vendored source art that lives in
`scripts/texture_sources/`. The exact output → source mapping is recorded in
`scripts/texture_sources/SOURCES.json`.

## Sources

| Source | Upstream | License | Used for |
| --- | --- | --- | --- |
| Minecraft: Java Edition 1.20.1 textures | Mojang AB (mirrors: `CuckooWebClient/CuckooWebClient.github.io` for blocks/items, `JamDoggie/sticks-and-stones` for `gui/furnace.png`) | © Mojang. All rights reserved; used here as game assets inside a Minecraft mod, not redistributed as a standalone pack | GUI chrome (`gui/furnace.png`), coal lump, slime ball, furnace fronts, iron block, dark oak/oak wood, coal block |
| Mekanism 26.4 | `mekanism/Mekanism` on GitHub (branch `26.4`) | MIT | Ores, metal blocks, steel casing, machine fronts (`crusher`, `energized_smelter`, `enrichment_chamber`, `osmium_compressor`, `bin`), multipart cables/tubes, dusts/ingots/raw metals, energy tablet, control circuit, `gui/bar_base.png` |
| Create (mc1.16/dev) | `simibubi/Create` on GitHub (branch `mc1.16/dev`) | MIT | Metal sheets (plates), wrench, `spout` (Tree Tap) |

## Allowed transforms

The pipeline only performs lossless or explicitly reversible operations on the
vendored sources:

- `first_frame_or_16` — crop the first frame of an animated strip, or box-reduce a 32×32 detail texture to 16×16;
- `duotone(dark,light)` — remap source luminance onto a two-color ramp while keeping the alpha channel (gelwood wood/leaves/sapling, tin plate, rubber, sticky resin, cable sheaths);
- `recolor_green(...)` — extinguish green indicator pixels (BatBox off state);
- `gui_assemble` — crop/composite pieces of `furnace.png` and `bar_base.png` onto the 256×256 menu sheet at the slot coordinates used by `MachineMenu`;
- band compositing — rotate a Mekanism cable strip and alpha-composite it onto a duotoned vanilla panel (copper/insulated cable).

No AI-generated or hand-painted art is introduced by this repository.

## Deliberately excluded

- **IndustrialCraft 2** — no license grant found; not used in any form.
- Applied Energistics 2, Immersive Engineering, Botania — license field
  `NOASSERTION` upstream; not used.
- Textures from LGPL sources (e.g. GT: Classic) — not used, to keep the
  asset layer strictly vanilla/MIT.

## Regeneration

```bash
python3 scripts/generate_assets.py   # reassembles textures from texture_sources/
python3 scripts/visual_report.py     # rebuilds docs/screenshots previews
python3 scripts/validate_assets.py   # dimensions, references, JSON, previews
```

The vendored sources are committed; regeneration requires no network access.
