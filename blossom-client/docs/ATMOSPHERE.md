# Atmosphere (вкладка Visuals)

Окрашивает мир в активную тему клиента или в свой цвет. Код: `visuals/module/AtmosphereModule.java` (модуль),
`visuals/module/AtmosphereColors.java` (чистая цветовая математика), `client/gui/module/setting/ColorSetting.java` (HEX/RGB).

## Настройки
| Настройка | Что делает |
|---|---|
| Mode: Theme / Custom | Theme каждый кадр читает палитру активной темы (смена темы перекрашивает мир сама). Custom берёт Custom Color |
| Custom Color | Клик по значку/коду, ввод `#RRGGBB`, `RRGGBB`, `0xRRGGBB`, `#RGB` или `255, 126, 182`; Enter применяет, Esc отменяет, неверный текст ничего не меняет |
| Intensity 0-100 % | Сила всех эффектов |
| Saturation 0-200 % / Brightness 0-200 % | Правятся цвета (HSV) до применения; 100 % без изменений |
| Smooth Transition | Цвета плавно доезжают при смене темы/цвета, модуль плавно проявляется и гаснет |
| Sky | Цвет ванильного неба и облаков |
| Lighting and tone | Полупрозрачная заливка тоном поверх 3D-сцены (под HUD) |
| Distant objects and horizon | Цвет тумана: дальняя местность и горизонт. Дальность тумана ванильная (меняется модулем Custom Fog) |
| Overall atmosphere | Цветная виньетка по краям экрана |

Небо, облака и туман учитывают время суток: тёмный (ночной) цвет берёт мало тона, ночь остаётся тёмной.
Если включён Custom Fog, он красит туман первым, Atmosphere добавляет свой тон сверху.

## Не проверено (код не собирался и не запускался)
Хуки необязательные (`require = 0`), `/blossomvisuals hooks` показывает, какие сработали:
1. `atmo_sky`: `ClientWorld.getSkyColor(Vec3d, float) -> int`. Имя и дескриптор по памяти, для 1.21.11 не подтверждены.
2. `atmo_clouds`: `ClientWorld.getCloudsColor(float) -> int`. Так же.
3. `atmo_overlay`: `InGameHud.render(DrawContext, RenderTickCounter)`, вставка в начало.
4. Туман (`fog`) идёт через уже существующий хук `FogRenderer.applyFog`.
Если `atmo_sky`/`atmo_clouds` остаются `[--]` при включённой настройке Sky, найдите, откуда 1.21.11 берёт цвет неба
(поиск по ссылкам на `SkyRendering`/`FogRenderer` и по `EnvironmentAttributes`), и поправьте строку в `ClientWorldSkyMixin`.
Лёгкая проверка без игры: `gradlew atmosphereSelfTest` (парсер цвета и цветовая математика; прошёл здесь через javac + java).
