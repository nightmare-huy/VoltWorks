# Как получить настоящие скриншоты Voltworks

Этот проект не подменяет игровые скриншоты сгенерированными изображениями. GitHub Actions собирает JAR и проверяет dedicated server, но клиентский Minecraft требует графического клиентского рантайма.

## Локальный клиент

```bash
chmod +x gradlew
./gradlew runClient
```

В запущенной игре:

```text
/give @s voltworks:solid_fuel_generator
/give @s voltworks:batbox
/give @s voltworks:insulated_cable
/give @s voltworks:electric_furnace
/give @s voltworks:macerator
/give @s voltworks:extractor
/give @s voltworks:compressor
/give @s voltworks:re_battery
```

Поставьте генератор и BatBox рядом с изолированным кабелем и механизмом. Откройте GUI каждого механизма, включите генератор furnace fuel и проверьте:

- числовой индикатор `VU / maxVU`;
- полосу заряда RE-Battery;
- прогресс и `LIT` текстуру механизма;
- выход BatBox только с маркированной лицевой стороны;
- оловянную руду, гевею, кабели и все предметные текстуры.

Нажатие **F2** создаёт настоящий скриншот в папке `.minecraft/screenshots`.

## CI artifact

JAR доступен как artifact `voltworks-<commit-sha>` в последнем зелёном запуске `.github/workflows/build.yml`. Его можно установить в локальный `.minecraft/mods` вместе с Minecraft 1.20.1 и Forge 47.4.0, после чего повторить шаги выше.
