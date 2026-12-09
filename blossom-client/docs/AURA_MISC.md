# Aura rotation и Misc-модули

Перенесено из `aura-modules.zip`. Пакеты переименованы: `client.aura.rotation` -> `dev.blossom.aura.rotation`, `client.misc` -> `dev.blossom.misc`. Логика классов не менялась.

## Что добавлено

- `dev.blossom.aura.rotation` (чистая Java): GrimAC Snap и GrimAC Focus, джиттер точки прицела в хитбоксе, FOV-фильтр, шаг сетки чувствительности (gcd), Rotation Correction как чистая функция `RotationMath.correctMovement`.
- `dev.blossom.aura.AuraRotationBridge`: передаёт `RotationResult` в `RotationManager.planSilent` (тот же миксин `sendMovementPackets`, что и у Auto Mace).
- `dev.blossom.misc` (вкладка Misc): Key Pearl, PearlCatch, Auto Respawn. Настройки в GUI и конфигах: id `key_pearl`, `pearl_catch`, `auto_respawn`.
- Слой Minecraft: `MinecraftGameAdapter` (реализация `GameAdapter`), `HudNotifier` (уведомления в HUD), `MiscModules` (модули Blossom, опрос Activate Key через GLFW), `MiscEntrypoint` (тик в `END_CLIENT_TICK`, кадр в `WorldRenderEvents.END_MAIN`).
- Activate Key по умолчанию не назначен (`none`), клавиш за вас никто не выбирал.

## Чего здесь нет

- Самого модуля Aura (выбор цели, проверка досягаемости, удар) в `aura-modules.zip` не было. Контроллер ротации подключён к `RotationManager`, но из GUI не достижим, пока нет модуля, который его вызывает: `AuraRotationController.aimRotation` + `tick`, затем `AuraRotationBridge.applySilent`.
- Rotation Correction (`correctMovement`) в игре не работает: в проекте нет хука на ввод движения.

## Проверка

Чистая часть: `gradle auraSelfTest miscSelfTest` (в песочнице обе прошли без ошибок через javac). `MiscSelfTest` использует те же формулы движения, что и `PearlPhysics`, поэтому он проверяет тайминг и наведение, но не сами константы.

Слой Minecraft не собирался. Имена yarn помечены UNVERIFIED в шапках `MinecraftGameAdapter` и `AuraRotationBridge`.

В игре проверить:
1. Все три модуля видны во вкладке Misc, настройки сохраняются.
2. Константы `PearlPhysics`: `PEARL_GRAVITY` 0.03, `PEARL_DRAG` 0.99, `CHARGE_SPEED` 1.5, `CHARGE_GRAVITY` 0, `CHARGE_SPAWN_Y_OFFSET` 0, все UNVERIFIED для 1.21.11. Бросьте жемчуг и заряд ветра на плоский пол и сравните траекторию.
3. PearlCatch: камера плавно доворачивается, заряд летит к жемчугу, слот и взгляд возвращаются.
4. Key Pearl: слот выбирается, бросок идёт на прицел даже при взгляде на сундук.
5. Auto Respawn: респавн отправляется один раз в секунду, пока вы мертвы.
