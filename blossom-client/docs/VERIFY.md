# Статус проверки против вашего клиентского jar 1.21.11

Что сделано: структурная сверка (javap) с загруженным `1_21_11_Fabric.jar`. Это ванильный клиент 1.21.11 с обфусцированными именами (`net.minecraft.*` вида `gqe`, `gpq`). Имена пакета `com.mojang.blaze3d.*` в основном читаемы. Чего НЕТ: yarn-маппингов и Fabric API, поэтому yarn-имена классов и методов подтверждены только формой (параметры, типы, порядок), а не названием. Код всё ещё не компилировался.

Чистое ядро `core`: скомпилировано JDK 21, `CoreSelfTest` проходит.

## Подтверждено по jar (и исправлено в коде)

| Что | Результат |
|---|---|
| Интерфейс элемента GUI | `setupVertices(VertexConsumer)` БЕЗ параметра depth. Исправлено, z = 0 |
| Остальные методы интерфейса | pipeline(), textureSetup(), scissorArea(), bounds() присутствуют |
| `GuiRenderState.addSimpleElement` | есть, public. Поле `DrawContext.state` пакетное, access widener нужен |
| Формат вершин в GuiRenderer | рендерер ведёт буферы по `VertexFormat` (Map), кастомный формат допустим |
| `VertexConsumer` | порядок: vertex, color(int), texture, overlay -> UV1, light -> UV2, normal. Совпадает с шейдерами |
| `RenderPass.bindSampler` | НЕТ. Есть `bindTexture(String, GpuTextureView, Sampler)`. Исправлено |
| Сэмплеры | `GpuDevice.createSampler(...)`, фильтрация задаётся сэмплером. У `Framebuffer` нет `setFilter`. Исправлено |
| `TextureSetup` | фабрика `of(view, sampler)` занимает слот Sampler0. Исправлено |
| `RenderPipelines.register` | приватный. Регистрация убрана, пайплайны компилируются при первом использовании |
| Сниппеты RenderPipelines | приватные. Uniform'ы DynamicTransforms и Projection объявлены явно, как в ванильном GUI |
| GUI-пайплайн | ваниль: TRANSLUCENT, QUADS, NO_DEPTH_TEST. Повторено |
| `RenderLayer` | в 1.21.11 `RenderLayer.of(String, RenderSetup)`. `WorldLayers` переписан |
| Шейдеры | `include/dynamictransforms.glsl`, `projection.glsl` и блоки DynamicTransforms/Projection совпадают с ванилью |
| `NativeImageBackedTexture` | конструктор (Supplier, NativeImage) и upload есть |
| `AbstractTexture` | есть view и sampler |

## Всё ещё не подтверждено

1. Yarn-имена: `GpuSampler`, `RenderSetup`, `getSampler()`, `getGlTextureView()`, `getColorAttachmentView()`, `DrawContext.state`, `GuiRenderState.addSimpleElement`, `NativeImage.setColorArgb`. Если Loom не найдёт имя, правка будет в `GpuCompat`, `GlyphAtlas`, `WorldLayers`, `accesswidener`.
2. Fabric API: `WorldRenderEvents.AFTER_TRANSLUCENT`, `ctx.matrices()`, `ctx.consumers()`, `ctx.camera().getCameraPos()` (`WorldHook`). Fabric API в jar нет.
3. Версии в `gradle.properties` написаны по памяти.
4. Поведение в игре: стекло видит мир до GUI, масштаб GUI, кириллица, артефакты, производительность. Не запускалось.
5. `RenderSetup.builder(pipeline).build()`: форму подтвердил, имя метода `build()` предположено.

## Ограничения по дизайну

- Скруглённая обрезка вложенного содержимого не реализована (есть точный прямоугольный `pushClip`; скруглены сами фигуры и текстуры).
- Стекло размывает только сцену до GUI (мир, панорама), не другие GUI-элементы.
- MSDF только оценён. Шрифтов в проекте нет: без `default-*.ttf` берётся `SansSerif` JVM.
- Радиус блюра и тени (smoothstep) не калиброваны под Гаусс.
- Поза DrawContext с поворотом не поддерживается для текста и текстур.

## Part 2: what to verify in game (not verified here)
1. Build compiles (see "unverified API names" below), `gradlew runClient`, join a world, press Right Shift.
2. Visual Theme: switch Dark -> Light -> Liquid Glass; the whole menu restyles smoothly; Liquid Glass shows the blurred world
   through the window, readable text over bright scenes (tint strength is a guess: `VisualTheme.LIQUID_GLASS` glassTint).
3. Open Menu: bind another key, it works at once; holding the key does not flicker the menu; Esc cancels the binding.
4. Search while typing, right click expand, slider dragging, scroll in long lists, Themes with a 5th theme registered.
5. Config: create, change something, load, restart the game, delete; put a garbage file into config/blossom/configs.

### Unverified API names (written from memory, one-line fixes if the compiler disagrees)
`Screen.removed()`, `Screen.close()`, `Click`/`KeyInput`/`CharInput` accessors (`BlossomMenuScreen`),
`Window.getHandle()` (`RawInput`, `TextInput` paste), `MinecraftClient.getSession().getUsername()` (`MinecraftPlayerInfo`),
`ClientTickEvents.END_CLIENT_TICK`, `ClientLifecycleEvents.CLIENT_STOPPING`.
