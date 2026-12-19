# Voltworks

Voltworks — технологический мод для **Minecraft 1.20.1 / Forge 47.4.0 / Java 17**, использующий Official Mojang Mappings. Собственная энергия **VU (Volt Units)** без Forge Energy; тиры **LV и MV**.

## Что реализовано

- `VoltageTier`, `IVUStorage`, `VUStorage` и отдельная Forge capability `VUCapability`.
- Ограничение LV-пакета `32 VU/t`, проверка тира, симуляция передачи, защита от отрицательных значений и переполнения.
- Pure-Java BFS-граф и transfer-алгоритм кабельной сети с защитой от циклов; сеть обновляется при изменении соседей, а не полным сканированием каждый тик.
- Олова руда/deepslate руда, raw tin, tin/bronze слитки, пыли и пластины.
- Гевея: саженец, лог, листва, рост и worldgen; Tree Tap даёт `Sticky Resin`.
- Неизолированный/изолированный медный кабель; неизолированный кабель наносит урон при передаче энергии.
- Wrench (поворот и безопасное снятие), RE-Battery с NBT-зарядом, полосой и capability.
- Solid Fuel Generator (4 000 VU, 10 VU/t), BatBox (40 000 VU, выход только с лицевой стороны) и четыре LV-механизма.
- Тир MV: MFE (400 000 VU, 128 VU/t), трансформатор step-down/step-up с первичной гранью FACING, MV-механизмы с четырьмя апгрейдами; перегрузка LV-сети MV-источником сжигает кабели и взрывает механизмы.
- Мультиблоки: Ore Grinder, Industrial Blast Furnace, Large Steam Turbine и сам измеряющийся Steel Tank; sneak+ПКМ проецирует голограмму оболочки на10 секунд. Дробилка утраивает руду в пыль, котлы гонят пар через хэтчи в турбину.
- Электроснаряжение: Mining Laser (мгленная добыча за VU), Electric Jetpack (500 VU за рывок), Lappack (300 000 VU) и Nano Suit (поглощение урона за заряд).
- Руководство VoltWorks Manual (EN/RU) с главами по энергии, материалам, сетям, MV, мультиблокам и экипировке.
- Electric Furnace на vanilla smelting recipes; Macerator, Extractor и Compressor на собственных `RecipeType`/`RecipeSerializer`.
- `AbstractContainerMenu` + `AbstractContainerScreen`, high/low 16-bit синхронизация VU и прогресса.
- Текстуры 16×16 собраны из вендорных источников: ваниль, Mekanism (MIT), Create (MIT), GregTech CEu (LGPL-3.0), IC2 (без лицензии — по решению владельца проекта), `on/off` фасады, GUI 256×256 и иконка; атрибуция в `docs/THIRD_PARTY_TEXTURES.md`, маппинг источников в `scripts/texture_sources/SOURCES.json`.
- DataGen manifest provider для blockstates, моделей, рецептов, loot tables, тегов, `en_us`/`ru_ru` и worldgen.
- JUnit 5 tests для VU, high/low `ContainerData`, сети, трансформатора и апгрейдов; Forge GameTests проверяют реальные тики генератора, кабелей, BatBox, механизмов, recipes, wrench, трансформатора, перегрузки, мультиблоков, джетпака, Нано-брони и голограммы.
- CI отдельно запускает `test`, `runData`, `build`, `runGameTestServer` и dedicated-server smoke test, проверяет логи на missing assets/broken recipes.

## Сборка

```bash
chmod +x gradlew
./gradlew test
./gradlew build
```

Готовый JAR появится в `build/libs/`.

## DataGen и ассеты

JSON и текстуры можно полностью перегенерировать:

```bash
python3 -m venv .venv
.venv/bin/pip install Pillow
.venv/bin/python scripts/generate_assets.py
.venv/bin/python scripts/visual_report.py
python3 scripts/validate_assets.py
./gradlew runData
```

`scripts/generate_assets.py` собирает текстуры из вендорных источников в `scripts/texture_sources/` (перекраска/кроп/композит, без сети), JSON и NBT-шаблон GameTests. `scripts/visual_report.py` создаёт изометрические превью блоков, сетку предметов и полноразмерные GUI с заполненными шкалами; все увеличения используют Nearest Neighbor. Готовые изображения лежат в `docs/screenshots/` и являются **генерированными превью, а не скриншотами gameplay**. `src/main/resources/voltworks/datagen_manifest.json` является детерминированным manifest для Java `DataProvider`; `GatherDataEvent` записывает его через `CachedOutput` в `src/generated/resources`.

## Запуск клиентской игры и настоящие скриншоты

GitHub Actions может собирать мод и запускать headless dedicated server. Сгенерированные PNG в `docs/screenshots/` — это явно подписанные asset-превью, а не скриншоты gameplay. Для настоящих скриншотов нужен клиентский рендер; локальный checklist остаётся ниже.

Для настоящих скриншотов запустите клиент локально:

```bash
./gradlew runClient
```

Затем:

1. Дайте себе блоки и компоненты, например `/give @s voltworks:solid_fuel_generator`, `/give @s voltworks:batbox`, `/give @s voltworks:insulated_cable` и `/give @s voltworks:macerator`.
2. Поставьте генератор, BatBox, кабель и механизм; откройте GUI механизмов.
3. Нажмите **F2** — vanilla сохранит настоящий скриншот в `.minecraft/screenshots`.
4. Для повторного получения GUI можно использовать `/give @s voltworks:re_battery` и зарядить его через слоты генератора/BatBox.

Подробный checklist находится в `docs/SCREENSHOTS.md`.

## CI

`.github/workflows/build.yml` запускается на `push`, `pull_request` и `workflow_dispatch`: Java 17 Temurin, Gradle cache, regeneration/asset validation, отдельные `test`, `runData`, `build`, Forge GameTests, dedicated-server smoke test, log verification и artifacts JAR/logs/visual previews.
