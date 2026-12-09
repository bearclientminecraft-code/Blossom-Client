# Blossom Render

Рендер-основа для Blossom Client (Minecraft 1.21.11, Fabric, Java 21, yarn-маппинги).
**Статус: слой Minecraft сверен структурно с jar 1.21.11, но не собирался и не запускался. Читайте `docs/VERIFY.md` до первой сборки.**

## Архитектура

- `core` (чистая Java, без Minecraft): цвета, easing, анимации, радиусы, кодек вершинных данных, градиенты, упаковщик атласа, раскладка текста, план блюра, настройки качества. Проверяется `gradle selfTest`.
- `mc`: `RenderCore` (владелец), `Render2D` (фасад), `ShapeRenderer`, `GradientRenderer`, `ShadowRenderer`, `TextureRenderer`, `TextRenderer` + `GlyphAtlas`, `BlurRenderer`, `WorldRenderer`, `RenderResourceManager`, `BlossomPipelines`, `GpuCompat`.
- Анимации: `core.AnimationRenderer` (ключевое хранилище, чистит устаревшие записи).
- GUI рисуется через `GuiRenderState` (извлечение, затем отложенное рисование), мир через `VertexConsumerProvider` и свои `RenderLayer`.
- Фигуры считаются SDF в фрагментном шейдере, сглаживание через `fwidth`, градиенты через цвета углов. Сырого OpenGL и миксинов нет, нужен один access widener.

## Использование

```java
RenderCore core = RenderCore.get();
Render2D r = core.render2d();
r.begin(context);                       // один раз на экран/HUD за кадр
r.shadow(x, y, w, h, CornerRadii.of(8), 12, 0, 4, 0x66000000);
r.roundRect(x, y, w, h, CornerRadii.of(8), 0xFF202436);
r.glass(x, y, w, h, CornerRadii.of(10), 0x30FFFFFF);
core.text().draw(r, "Привет", x + 8, y + 8, 9f, 0xFFFFFFFF);
r.end();
```

Тестовый экран: команда `/blossomrender test` (лучше в мире, чтобы было что размывать).

## Сборка

`gradle selfTest` (только ядро), затем `gradle build`. В GitHub Actions: `.github/workflows/build.yml`. Gradle wrapper в архив не входит (нет сети): выполните `gradle wrapper` локально и закоммитьте.
Пакет `dev.blossom.render` выбран как предположение: ваш реальный пакет клиента мне неизвестен.

## GUI (часть 1/3)
Меню Blossom Client: пакет `dev.blossom.client.gui`, открывается командой `/blossom`. Состояние и проверки: `docs/PART1.md`. Самопроверка чистой части: `gradle guiSelfTest`.

## Этап 2/3: поиск и логотип
Круглая кнопка поиска, раскрывающаяся в поле, стили Dark/Light/Liquid Glass из Theme, исправленный логотип: `docs/PHASE2_SEARCH_LOGO.md`. Проверки: `gradle selfTest guiSelfTest` и `tools/headless-check` (запускаются и в GitHub Actions).

## Этап 2: правки меню
Скорость 0–2x с шагом 0,01, ввод числа, анимация закрытия, `.uid`, 17 тем: `docs/STAGE2_FIXES.md`.

## Этап 1: визуальные настройки
Appearance в Settings (скорость анимаций, прозрачность панелей, скругление), меню в тёмном акценте темы, без значков в сайдбаре: `docs/STAGE1_APPEARANCE.md`.

## Этап 3: вкладка Visuals
Пять модулей: Ambience (время и шейдерное небо), Block Overlay, Custom Fog, Animations, Custom Hand. Описание, настройки и список непроверенных имён: `docs/STAGE3_VISUALS.md`. Проверка хуков в игре: `/blossomvisuals hooks`.

## Combat
Spear Swap, Auto Mace, Auto Stun Slam с ротацией GrimAC Snap / Snap Legit / Basic: Mace и Stun Slam срабатывают только на твой левый клик, сами не кликают. Soul Target Esp теперь модуль Target Esp (Mode: Soul) во вкладке Visuals. Проверка хука ротации в игре: `/blossomcombat hooks`. Математика проверяется `gradle combatSelfTest`.

HUD (Watermark, Hot-keys, Notifications, Target HUD, Potion List) как модуль во вкладке Visuals: `docs/HUD.md`. Математика проверяется `gradle hudSelfTest`.

## Aura rotation и Misc
GrimAC Snap/Focus (чистая логика), Key Pearl, PearlCatch, Auto Respawn во вкладке Misc: `docs/AURA_MISC.md`. Проверки: `gradle auraSelfTest miscSelfTest`.
