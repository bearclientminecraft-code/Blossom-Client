# Nursultan client.jar: отчёт анализа (Aura / Rotation / Target ESP)

JAR: `client.jar`, 27 320 919 байт, 18 821 запись; из них 7 624 класса в `game/runtime` и `client/*` (остальное: ASM, optifine, jna, Minecraft, ресурсы). Ничего в Blossom не менялось.

## 1. Главное

- Все 7 режимов ротации и все 3 ESP-рендерера **есть в JAR**. Ранее «пропали» три файла потому, что имена отличаются только регистром (`pB`/`pb`, `pG`/`pg`, `pV`/`pv`) и затёрлись при копировании на регистронезависимой ФС.
- **Логика не спрятана в native.** Все 6 702 native-метода в JAR имеют только 3 сигнатуры: `()V` (5 527), `(J)J` (685), `(String)String` (489) плюс один `([String)V`. Ни один из них не содержит алгоритма Aura, ротации или ESP.
- **Числовые константы читаются статически.** Они лежат литералами в обычном Java-методе `ntfClinit` каждого класса (проверено на `pV`: `f_static[0]=30.0d`, `f_super[0]=54`). Моё предыдущее утверждение, что их заполняет нативный код, было ошибочным.
- Нужно для переноса: имена вида `uy`, `ORn`, `OOjo`, `cg`, `yY` обфусцированы; их роль выводится из использования, а не известна из исходников.

## 2. Режимы ротации: соответствие классам

Базовый класс: `game/runtime/pj.class` (abstract; методы `m_super(uy,ORn,boolean,float)` -> `cg` и `m_while(uy,ORn,float)` -> `OOjo`). Enum выбора: `game/runtime/ar.class` (конструктор `ar(String,int,String,pj)`). Все 7 наследников `pj` в JAR: pB, pb, pG, pg, pK, pV, pv (поиск по `super_class`).

| Режим | id | Класс (путь в JAR) | ordinal | Основание |
|---|---|---|---|---|
| GRIM | grimVulcan | `game/runtime/pB.class` | 0 | по порядку создания в ar.<clinit> |
| HOLYWORLD | holyworld | `game/runtime/pb.class` | 1 | по порядку |
| MATRIX | matrixVulcan | `game/runtime/pK.class` | 2 | по порядку |
| LEGIT | legit | `game/runtime/pG.class` | 3 | по порядку; читает AttackAura/SliderSetting/BooleanSetting |
| SPOOKY | spooky | `game/runtime/pg.class` | 4 | по порядку И по содержимому: 12457 B, 7 нейро-зависимостей (W*), единственный крупный |
| LEGIT_SNAP | legitSnap | `game/runtime/pV.class` | 5 | по порядку |
| FUNTIME_SNAP | funtimeSnap | `game/runtime/pv.class` | 6 | по порядку; читает AttackAura |

Уверенность: SPOOKY подтверждён содержимым. Остальные шесть выведены из порядка `new pX()` и порядка констант в `ar`; они согласуются (LEGIT и FUNTIME_SNAP читают настройки AttackAura, SNAP-классы короткие), но прямого доказательства ordinal->строка нет, потому что индексы строк лежат в таблице `ntfClinit` класса `ar` (разбирается тем же резолвером). Проверка: сверить таблицу `ar.stringsc7942d...` с ordinal.

Размеры логики (байт кода без ntfClinit) и native-заглушки:

| Класс | байт файла | методов | native | байт логики | примечание |
|---|---|---|---|---|---|
| `game/runtime/pB.class` | 1840 | 13 | 5 | 255 | GRIM |
| `game/runtime/pb.class` | 2064 | 14 | 6 | 394 | HOLYWORLD |
| `game/runtime/pK.class` | 2243 | 14 | 5 | 346 | MATRIX |
| `game/runtime/pG.class` | 2661 | 12 | 4 | 415 | LEGIT |
| `game/runtime/pg.class` | 12457 | 24 | 7 | 3123 | SPOOKY |
| `game/runtime/pV.class` | 1663 | 11 | 4 | 177 | LEGIT_SNAP |
| `game/runtime/pv.class` | 3408 | 15 | 6 | 622 | FUNTIME_SNAP |
| `game/runtime/pj.class` | 1304 | 15 | 4 | 64 | база |
| `game/runtime/ar.class` | 3791 | 18 | 6 | 415 | enum режимов |
| `game/runtime/cg.class` | 5593 | 37 | 6 | 1393 | результат ротации (yaw/pitch/флаги) |

## 3. Target ESP

Enum режимов: `game/runtime/aX.class`, конструктор `aX(String, pC)`. Базовый рендерер: `game/runtime/pC.class` (262 B, 3 метода). Наследники `pC`:

| Режим | id | Рендерер |
|---|---|---|
| CIRCLE | ring | `game/runtime/pm.class` (по порядку в aX.<clinit>) |
| SPIRITS | ghosts | `game/runtime/pY.class` |
| SQUARE | rhombus | `game/runtime/pT.class` |
| NONE | none | рендерера нет (проверить в aX.<clinit>) |

Вызов: `game/runtime/az.class` (обработчик событий, конструктор `az(AttackAura)`) берёт `AttackAura.targetESP`, вызывает `aX.m_while()` -> `pC.m_super(gB, ORn, ORn, jl)`. В `az` же рисуется FOV-круг (`showFov`: `Math.tan`, `toRadians`, `glLineWidth`).
`pY` и `pT` используют реестр текстур `game/runtime/st.class` (11 текстур `icons/world_render/*.png`: arrow, target, heart, snowflake, dollar, star, pumpkin, glow, jump, map, circle). Какая текстура у какого режима, ещё не определено. `pm` текстур не использует.
Шейдеры рядом: `assets/nursultan-client/shaders/glow_esp.glsl`, `outline_esp.glsl`, `outline_glow_esp.glsl` (связь с pm/pY/pT не проверена).

| Класс | байт | методов | native | байт логики |
|---|---|---|---|---|
| `game/runtime/pC.class` | 262 | 3 | 0 | 5 |
| `game/runtime/pm.class` | 4476 | 13 | 7 | 980 |
| `game/runtime/pY.class` | 5041 | 15 | 8 | 1235 |
| `game/runtime/pT.class` | 4438 | 13 | 7 | 963 |
| `game/runtime/aX.class` | 3084 | 18 | 6 | 340 |
| `game/runtime/az.class` | 5346 | 18 | 6 | 1086 |
| `game/runtime/st.class` | 3815 | 10 | 5 | 69 |

## 4. Aura и сопутствующие классы

| Путь | Роль (вывод из кода) |
|---|---|
| `client/modules/combat/AttackAura.class` | модуль Aura; 27 настроек (targets, priorityBy, aimType, movementCorrection, showTarget, sprint, dontAttackIf, attackRadius, detectionRadius, yawSpeed, yawSpeedClamp, randomStrength, rotatePitch, pitchSpeed, pitchSpeedClamp, normalizeInput, snapOnHit, showFov, renderColor, attackOnlyWithWeapon, attackCritsOnly, onlyWhileSpaceHolding, increaseCritAccuracy, attackThroughWalls, bypassThroughWalls, autoBreakEnemyShield, targetESP); 77 прямых внутренних зависимостей |
| `game/runtime/az.class` | рендер-обработчик Aura: FOV-круг + вызов Target ESP |
| `game/runtime/ar.class` | enum 7 режимов ротации |
| `game/runtime/pj.class` | база режима ротации |
| `game/runtime/aX.class` | enum режимов Target ESP |
| `game/runtime/pC.class` | база рендерера ESP |
| `game/runtime/cg.class` | значение ротации (float,float + 3 boolean + cp) |
| `game/runtime/Wy.class` | использует ar и pj (вероятно контроллер ротации; 22 метода, nanoTime) |
| `game/runtime/pP.class` | использует ar и pj (предикат/хелпер; 12 методов) |
| `client/managers/RotationManager.class` | менеджер ротаций (25 accessor-ов на подсистемы) |
| `client/managers/TargetManager.class` | нейрозапись/обучение VQ-VAE для Spooky (min 800 сэмплов, K=16), 807 записей в таблицах |
| `game/runtime/vQ.class, Wl.class, jq.class` | пользователи TargetManager (команда neurorot, Training stand, поток обучения) |
| `game/runtime/cW.class, sx.class, su.class, fW.class, OOCI.class, OOCJ.class, OOjo.class` | математика/утилиты ротации и видимости (hypot, round, nextInt, векторы) |
| `game/runtime/uy.class, ORn.class, OWw.class, OOY.class, yY.class` | обёртки Minecraft-сущностей/рендера (99 КБ, 93 КБ, ...): роли выведены, не доказаны |
| `client/settings/{BooleanSetting,ModeSetting,SliderSetting,Setting,KeyBind,BindSetting}.class` | система настроек Nursultan |
| `client/modules/combat/NoVelocity.class` | использует enum game/runtime/Rd.class (это режимы NoVelocity, а не movementCorrection Aura) |

## 5. Native: что реально закрыто

Всего 1 378 классов содержат native-методы, 6 702 метода. Сигнатуры: `()V` 5 527 (заглушки/регистрация), `(J)J` 685 (микс ключей), `(String)String` 489 (расшифровка строк), `([String)V` 1.
- Вызовов расшифровки строк в AttackAura, az, 7 режимах, pC-рендерерах, cg, RotationManager, TargetManager: **0**. Строки (имена настроек, режимов) лежат открыто.
- Логика лежит в обычном байткоде. Её затрудняют: доступ к полям через `Object[] f_while` + индекс из `short[] f_super` (`getstatic f_super; ldc N; nop; nop; saload`), вставки `nop`, обфусцированные имена. Резолвер таблиц (`ntfClinit` -> значения) проверен на `pV` и даёт 4-807 записей на класс (AttackAura: 8 таблиц, 498 записей, 475 мест использования; pg/Spooky: 129 записей).
- Не закрыто и не восстановится из JAR: файл модели VQ-VAE (в JAR нет ни одного ресурса neuro/vqvae; без него Spooky работает по «legacy policy», как сказано в строке TargetManager).

## 6. Файлы

**Найдено в JAR (точные пути):**

- `client/modules/combat/AttackAura.class`
- `client/managers/RotationManager.class`
- `client/managers/TargetManager.class`
- `game/runtime/ar.class`
- `game/runtime/pj.class`
- `game/runtime/pB.class`
- `game/runtime/pb.class`
- `game/runtime/pK.class`
- `game/runtime/pG.class`
- `game/runtime/pg.class`
- `game/runtime/pV.class`
- `game/runtime/pv.class`
- `game/runtime/aX.class`
- `game/runtime/pC.class`
- `game/runtime/pm.class`
- `game/runtime/pY.class`
- `game/runtime/pT.class`
- `game/runtime/az.class`
- `game/runtime/cg.class`
- `game/runtime/Wy.class`
- `game/runtime/pP.class`
- `game/runtime/vQ.class`
- `game/runtime/Wl.class`
- `game/runtime/jq.class`
- `game/runtime/st.class`
- `game/runtime/cW.class`
- `game/runtime/sx.class`
- `game/runtime/su.class`
- `game/runtime/fW.class`
- `game/runtime/OOCI.class`
- `game/runtime/OOCJ.class`
- `game/runtime/OOjo.class`
- `game/runtime/uy.class`
- `game/runtime/ORn.class`
- `game/runtime/OWw.class`
- `game/runtime/OOY.class`
- `game/runtime/yY.class`
- `game/runtime/Rd.class`
- `client/settings/BooleanSetting.class`, `ModeSetting.class`, `SliderSetting.class`, `Setting.class`, `KeyBind.class`, `BindSetting.class`
- `assets/nursultan-client/icons/world_render/*.png` (11 текстур), `assets/nursultan-client/shaders/*esp*.glsl`

**Недостающее:**
- Классы внутри `client/*` и `game/runtime/*`: ссылок на отсутствующие внутренние классы нет (0 из 7 624).
- Файл модели VQ-VAE для Spooky (не в JAR).
- Исходные имена обфусцированных классов (`uy`, `ORn`, `OOjo`, `yY` и т.д.): нужны только как догадки по использованию.
- Внешние зависимости (Minecraft, LWJGL, Mojang blaze3d, ViaFabric): в JAR как классы, но версии/маппинги Blossom могут отличаться.

## 7. Практическое предупреждение

В `game/runtime` 2 024 групп имён отличаются только регистром (7 412 классов). Распаковывать нужно только на регистрозависимой ФС (Linux, либо папка Windows с `fsutil file setCaseSensitiveInfo <dir> enable`), иначе файлы перезаписывают друг друга.
