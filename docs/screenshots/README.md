# Voltworks visual report

These PNG files are **generated asset previews**, not genuine Minecraft client screenshots.
They render the committed vanilla/Mekanism/Create-sourced textures (attribution in
docs/THIRD_PARTY_TEXTURES.md) and 256×256 GUI assets with Pillow;
all enlargement uses Nearest Neighbor. They are committed so the LV design can be reviewed
without a graphics runtime. Real client captures, when available, belong in a separate CI artifact.

- `blocks-isometric.png`: blocks, cables, ore, machines in off/on states, and gelwood tree.
- `items-grid.png`: item icons, plates, dusts, battery, wrench, and Tree Tap.
- `machine-gui.png`: full machine GUI with filled VU bar and progress arrow.
- `batbox-gui.png`: full BatBox GUI with top/bottom battery slots and LV charge scale.
- `generator-gui.png`: full generator GUI with fuel and RE-Battery charge slots.

Regenerate with `python3 scripts/generate_assets.py && python3 scripts/visual_report.py`.
