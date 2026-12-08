# HUD (Visuals): watermark, hot-keys, notifications, target HUD, potion list

Статус: **не собиралось и не запускалось** (в чате нет ни компилятора, ни игры). Чистая математика (`hud/core`) покрыта `selftest/HudSelfTest.java`, но и он тут не запускался (нет JDK).

## Установка
Всё уже интегрировано в этот репозиторий: `Visuals.java`, `VisualsEntrypoint.java`, `TargetEspModule.java`, `HookStatus.java`, `.properties`, `blossom_hud.mixins.json` (подключён в `fabric.mod.json`) и иконки (128x128, `assets/blossom_render/textures/gui/hud/*.png`). Ничего копировать вручную не нужно.

Модуль **HUD** появляется во вкладке Visuals. Открыть чат: элементы получают рамки, тянутся ЛКМ (магнит к центру экрана), справа сверху панель: вкл/выкл, размер 0.6–1.6, сброс. Настройки в `config/blossom_hud.json`.

## Что где
| Элемент | Источник данных |
|---|---|
| Watermark | ник, `getCurrentFps()`, пинг из `PlayerListEntry.getLatency()`, TPS из интервала `WorldTimeUpdateS2CPacket` (миксин), BPS из горизонтального шага игрока за тик |
| Босс бар | `BossBarHud` читается по типу поля (`Map<?, ClientBossBar>`), ватермарка плавно уезжает под него и возвращается |
| Target HUD | та же цель, что у Target Esp (`combatTarget()` или `TargetPicker`); обычное хп акцентом темы, поглощение (золотые сердца) жёлтым |
| Potion List | `player.getStatusEffects()`, полоска = остаток / максимум с момента появления или продления |
| Notifications | `HudNotifications.push(text, stack)` откуда угодно; встроено «ник использовал еду/питьё» для игроков в 48 блоках (эвристика) |
| Hot-keys | **пусто, пока не подключен источник** (см. ниже) |

## Недостающие входные данные (в архиве этих классов нет)
1. **Hot-keys**: нужен список модулей с биндами. Присвоить `HudHotkeys.SOURCE` (`Supplier<List<Entry>>`): имя модуля и текст клавиши, например `InputUtil.fromKeyCode(bind, 0).getLocalizedText().getString()`. Где искать: класс `Module` (поле бинда) и `GuiContext` (то, что парное к `registerModule`).
2. **Visual-стиль** (Dark/Light/Liquid Glass): присвоить `HudTheme.VISUAL_STYLE_SOURCE`. Пока стоит настройка модуля «Panel style» (по умолчанию Sync, что без источника даёт Dark).
3. **Ширина текста** вашего `TextRenderer`: присвоить `HudText.WIDTH_SOURCE`. Пока оценка по ванильному шрифту, ширина панелей будет чуть неточной.
4. Пакеты и типы рендера: `HudPainter` импортирует `dev.blossom.render.core.CornerRadii`, `dev.blossom.render.mc.Render2D/RenderCore` (местоположение `CornerRadii` предположено). Если параметры `Render2D` у вас `int`, а не `float`, правится только `HudPainter`.

## Проверить в первую очередь (имена 1.21.11 из памяти, не сверены с jar)
`DrawContext.drawTexture(pipeline, id, x, y, u, v, w, h, regionW, regionH, texW, texH, color)`, `DrawContext.drawGuiTexture(pipeline, id, x, y, w, h)`, `DrawContext.getMatrices()` как `Matrix3x2fStack` (`pushMatrix/translate/scale/popMatrix`), `PlayerListEntry.getSkinTextures()`, `PlayerSkinDrawer.draw(ctx, skin, x, y, size)`, `HudRenderCallback`, `Window.getHandle()`, `GameOptions.language`, `StatusEffectInstance.isInfinite()`, `LivingEntity.getItemUseTimeLeft()`, `ItemStack.getUseAction()`, `InGameHud.getBossBarHud()`, `ClientPlayNetworkHandler.onWorldTimeUpdate`. Выше по цепочке: `/blossomvisuals hooks` покажет `hud`, `hud_editor`, `hud_tps`.

## Проверить в игре
- Иконки и предметы видны поверх панелей (рисуются после `Render2D.end()`; если пропали, порядок отрисовки надо менять в `HudPainter.end`).
- Босс бар: вызвать босса или `/bossbar add` с `/bossbar set ... players @s`, `visible true`; вместе с ним проверить 2–3 бара. Формула высоты (старт y=12, шаг 19, бар 5 px) взята из памяти о ванильном `BossBarHud`.
- TPS: значение `--` значит, что миксин не сработал или сервер шлёт обновление времени не раз в 20 тиков.
- Notifications: «использовал» срабатывает по эвристике окончания еды/питья.

## Самопроверка чистой части
```
gradle hudSelfTest
```
(также запускается в GitHub Actions)

## История правок
- Иконки перегенерированы в 128x128 по референс-листу (`HudPainter.ICON_TEX = 128`); `cloud.png` удалён.
- Водяной знак: иконки идут в порядке листа; для BPS иконки нет, только текст (вторая строка).
- Уведомления: плашки ON/OFF модулей (`HudNotifications.moduleToggled`, `HudModuleToggles`, подключено в `HudManager.tick` и `HudState.resetWorldData`).

## Правки spearfix (HUD и Block Overlay)
- Block Overlay: из шейдера `world_fx.fsh` убраны жёсткие розовый и голубой оттенки; при Theme Sync «белый», «розовый» и «ледяной» берутся из палитры темы, поэтому зеленоватый налёт и переливы ушли.
- HUD: ручной выбор стиля панелей убран, цвета и стиль (Dark / Light / Liquid Glass) всегда берутся из клиента (`HudTheme.resolve()`).
- Ватермарка по референсу: скруглённая панель, векторные иконки (user, logo, fps, ping-облако, tps-столбики, bps-спидометр). Строка 1: ник, логотип, FPS, ping; строка 2: TPS, BPS.
- Редактор HUD и редактор руки больше не конфликтуют: `HudManager.capturesMouse` блокирует старт перетаскивания руки над элементом HUD, панелью HUD и во время перетаскивания.
- Список зелий в правой половине экрана плавно зеркалируется (иконка, текст и заполнение полосы меняются сторонами), с зоной нечувствительности 6 px у центра.
- Не собиралось и не запускалось: проверьте `gradle build` и в игре.
