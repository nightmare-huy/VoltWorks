# Voltworks

Voltworks — технологический мод для **Minecraft 1.20.1 / Forge 47.4.0 / Java 17**, использующий Official Mojang Mappings. Текущий MVP ограничен тиром **LV**: собственная энергия **VU (Volt Units)** без Forge Energy.

## Что реализовано

- `VoltageTier`, `IVUStorage`, `VUStorage` и отдельная Forge capability `VUCapability`.
- Ограничение LV-пакета `32 VU/t`, проверка тира, симуляция передачи, защита от отрицательных значений и переполнения.
- Pure-Java BFS-граф и transfer-алгоритм кабельной сети с защитой от циклов; сеть обновляется при изменении соседей, а не полным сканированием каждый тик.
- Олова руда/deepslate руда, raw tin, tin/bronze слитки, пыли и пластины.
- Гевея: саженец, лог, листва, рост и worldgen; Tree Tap даёт `Sticky Resin`.
- Неизолированный/изолированный медный кабель; неизолированный кабель наносит урон при передаче энергии.
- Wrench (поворот и безопасное снятие), RE-Battery с NBT-зарядом, полосой и capability.
- Solid Fuel Generator (4 000 VU, 10 VU/t), BatBox (40 000 VU, выход только с лицевой стороны) и четыре LV-механизма.
- Electric Furnace на vanilla smelting recipes; Macerator, Extractor и Compressor на собственных `RecipeType`/`RecipeSerializer`.
- `AbstractContainerMenu` + `AbstractContainerScreen`, high/low 16-bit синхронизация VU и прогресса.
- Процедурные оригинальные текстуры 16×16, `on/off` фасады, GUI 256×256 и иконка. Сторонние ассеты не копировались.
- DataGen manifest provider для blockstates, моделей, рецептов, loot tables, тегов, `en_us`/`ru_ru` и worldgen.
- JUnit 5 tests для VU, GUI codec и сети; CI с тестами, DataGen, сборкой JAR и dedicated-server smoke test.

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
python3 scripts/validate_assets.py
./gradlew runData
```

`scripts/generate_assets.py` создаёт оригинальный пиксель-арт и JSON. `src/main/resources/voltworks/datagen_manifest.json` является детерминированным manifest для Java `DataProvider`; `GatherDataEvent` записывает его через `CachedOutput` в `src/generated/resources`.

## Запуск клиентской игры и настоящие скриншоты

GitHub Actions может собирать мод и запускать headless dedicated server, но **не может показать клиентский рендер Minecraft или сделать настоящие скриншоты игры**. Сгенерированные PNG в репозитории — это текстуры/GUI/иконка, а не скриншоты gameplay.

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

`.github/workflows/build.yml` запускается на `push`, `pull_request` и `workflow_dispatch`: Java 17 Temurin, Gradle cache, asset validation, `test runData`, `build`, dedicated-server smoke test и artifact `build/libs/*.jar`.
