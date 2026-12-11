# Nursultan Aura / Target ESP port (1:1 from client.jar bytecode)

Источник: `client.jar` (27 320 919 байт) + отчёт `nursultan_jar_report.md`. Все классы декомпилированы CFR 0.152
на регистрозависимой ФС (Linux), константные таблицы `ntfClinit` разрешены в литералы; полные спецификации
алгоритмов — `/home/z/my-project/work/specs/*.md` (рабочие артефакты порта, вне репозитория).

## Что где

| Порт | Пакет | Оригинал (путь в JAR) |
|---|---|---|
| RotValue, RotPair, NursVec3, BoxD, NursMath (incl. sV GCD), NursRng (Wj/Wq/sx), NursPlayer/NursTarget, GameAccess | `dev.blossom.aura.nursultan.core` | cg, OOjq, OOjo, OOCI, OOCJ+sV, Wj/Wq/sx, uy/yY/wf/ORn/pW |
| NursCtx, RotUtil, RotationModes, 6 режимов | `dev.blossom.aura.nursultan.rotation` | cW, Wo, su, ar, pj, pB, pb, pK, pG, pV, pv |
| Spooky-подсистема (41 файл) | `dev.blossom.aura.nursultan.spooky` | pg, pa, pR(+pS pE px pk pc pe pn pZ pi), pN(+pH ph WP WU pz WY WF WC), WZ(We), Wv(+Wp Ws WB WV WK WG Wg WS Wd pl WR pF+We Wk WI pA Wa Wn WE), pd, pp, pI, pJ, pM, pD, pr, Wc, Wx |
| Módulo Aura, 27 настроек | `dev.blossom.aura` (AuraConfig/AuraModule) | client/modules/combat/AttackAura + client/settings/* |
| ESP-рендеры + контроллер + анимация + цвета | `dev.blossom.render.mc.esp.nursultan` | pC, pm, pY, pT, az, jQ/jl, sY |
| Target Esp модуль (визуальная вкладка) | `dev.blossom.visuals.module.TargetEspModule` | aX-режимы: ring/ghosts/rhombus/none + Blossom-режим soul |
| Glue (Minecraft 1.21.11 Yarn) | `dev.blossom.aura.nursultan.NursGlue` | su/fW/OLm/OUJ-вызовы |

Текстуры из JAR: `glow.png`, `target.png` → `assets/blossom_render/textures/world_render/`. Рисуются
настоящими текстурами: у `WorldRenderer` есть текстурный путь (`texturedQuad`/`texturedBillboard`,
пайплайны `WORLD_TEX_*`, ванильный шейдер `core/position_tex_color`, слой на текстуру в `WorldLayers.textured`).
UNVERIFIED на 1.21.11: id шейдера `core/position_tex_color`, `VertexFormats.POSITION_TEXTURE_COLOR` и способ
привязки текстуры `RenderSetup.builder(...).withTexture("Sampler0", id)` — при расхождении имён правка
однострочная в `BlossomPipelines.worldTex`/`WorldLayers.textured`.

## Режимы ротации (ar enum, порядок и id оригинала)

GRIM→`grimVulcan` (pB: полный снап при атаке + GCD, дрейф yaw+10°/pitch±10° вне атаки) ·
HOLYWORLD→`holyworld` (pb: счётчик 2 тика, векторный шаг до 360°/тик) ·
MATRIX→`matrixVulcan` (pK: шаг ≤45°, затухание 1−pow(speedNorm, U(3..6)), atan2-декомпозиция) ·
LEGIT→`legit` (pG: yawSpeed/pitchSpeed/clamp/randomStrength-гаусс, snapOnHit) ·
SPOOKY→`spooky` (pg: pa→pR→pN→WZ→Wv, см. ниже) ·
LEGIT_SNAP→`legitSnap` (pV: порог 30°, луч до цели, GCD) ·
FUNTIME_SNAP→`funtimeSnap` (pv: счётчик 9, осцилляции ×17/×4, clamp U(30..50), expand 0.2).

## Spooky

Полный детерминированный конвейер (то, что реально лежит в байткоде; VQ-VAE-модели в JAR нет —
TargetManager/нейрочасть не входит в ротационный пайплайн, только в команду `neurorot`):
контекст (pa) → планировщик (pR + 9 подсистем) → формирователь шага (pN + 7 подсистем) →
однотиковый оценщик (WZ) → финальный конвейер (Wv + 12 стадий + pF с pJ/pM/pD/pr) →
WE(rotation, speedYaw, speedPitch). Гейт вовлечённости (pp: падение-крит, 2-тиковая симуляция).

## Замены/допущения (все помечены в коде javadoc `SUBSTITUTION`/`ASSUMPTION`/`UNRECOVERABLE`)

1. `yY.m_volatile(f)` — в байткоде недоступна (метод родителя вне распаковки): интерпретирована как
   нормированная скорость `clamp(|v|/0.28, 0..1)`. Влияет на pK-затухание и «движется»-гейты.
2. `Wo.m_super()` (динамический фактор) — та же формула `1.2·(0.6·x+0.2)³` на speedNorm вместо uF.f_super.
3. ESP-текстуры: УСТРАНЕНО. Мировой рендер получил текстурный путь; Spirits (ghosts) рисует glow.png,
   Square (rhombus) — target.png с 4 радужными цветами вершин + ореол glow.png, искры Soul — glow.png.
   Радиус-геометрия, альфы и порядок слоёв остались оригинальными.
4. `fW.m_super(uy, OOCI)` (фрустум) заменён блочным рейкастом камера→центр (объект фрустума не экспортируется
   так же на этой сборке Yarn).
5. `movementCorrection` (FREE/FOLLOW/FOCUSED) — хранится, не работает: нужен хук движения
   (в Blossom его нет — как и у прежнего Rotation Correction). Помечен inert в GUI.
6. `increaseCritAccuracy` — хранится, не работает: оригинальный fake-lag (очередь aH, 80 мс) требует хука
   на исходящие пакеты. Помечен inert в GUI. Аналогично `bypassThroughWalls` (NONE/FUNTIME/REALLYWORLD) —
   пакетные режимы удара сквозь стены; сам `attackThroughWalls` работает (он только снимает клиентскую
   проверку видимости).
7. Приоритеты `Rf`: health/armor берутся из снапшота цели (health+absorption, armor); `all`=SMART
   аппроксимирован `dist + health·0.5` (точная формула SMART в байткоде не восстановлена).
8. Target selection: точная цепочка компараторов pU (категории ORC, тиммейты) упрощена до фильтров
   Blossom-селектора + дистанция/угол по Rf; маркеры «naked»/NPC наследуются от прежнего кода Aura.
9. Sprint (aQ) — режимы хранятся; реализован сброс спринта перед атакой (setSprinting(false)) для
   не-legit режимов; полная STOP_SPRINTING-пакетная схема оригинала требует packet-хука.
10. Категория цели `targets` была заглушкой (все категории проходили); теперь каждая опция фильтрует по
   категории: players — только игроки, mobs — только MobEntity, villagers — AbstractVillagerEntity,
   invisibles — только невидимые, naked — игроки без брони (оригинал был мульти-селектом; SUBSTITUTION).
11. Режим Target ESP теперь один источник: пока Aura включена, режим задаёт её настройка Target ESP (aX);
    при выключенной Aura действует строка Mode модуля Target Esp (Visual-вкладка). Show FOV/цвет круга —
    тоже: круг рисует модуль (White/Theme), иначе — Aura со своим renderColor, двойного круга нет.

## Статус

- Чистая логика (`core`, `rotation`, `spooky`) — компилируется javac 21 (проверено в песочнице).
  Исправлено: Spooky-конвейер больше не пересоздаётся каждый тик (ensure сравнивал идентичность NursCtx,
  а модуль выдаёт новый контекст на каждый тик); bind(ctx) обновляет снапшот игрока, reset() вызывается
  при выключении Aura (`RotationModes.resetSpooky()`).
- Minecraft-слой (NursGlue, AuraModule/AuraConfig, ESP-контроллер, TargetEspModule, AuraEntrypoint)
  НЕ собирался: в песочнице нет Gradle/зависимостей Loom. Часть имён Yarn 1.21.11 помечена как
  непроверенная (см. стиль проекта: `ClientPlayerEntity.isJumping`, `getWindow().getScaledWidth()`,
  `getRenderTickCounter().getTickProgress(false)`, `world.getOtherEntities`, `getBlockCollisions`,
  а также текстурный путь выше и `AbstractVillagerEntity`/`MobEntity` в фильтре целей).
- В игре проверить: 1) план молчаливой ротации реально уходит в movement packet (`/blossomcombat hooks`);
  2) на GrimAC-прокси/HolyWorld/Matrix серверах — поведение каждого режима; 3) FOV-круг и режимы ESP
  (ring/ghosts/rhombus/soul) визуально, включая настоящие glow.png/target.png и Spooky после переключения
  модуля; 4) `showFov`/`renderColor` — HUD-слой рисуется поверх, двойного FOV-круга нет; 5) Target ESP
  работает при выключенной Aura (фолбэк: последний удар → ближайшая живая цель).
- Быстрая подстройка: все «магические» числа унаследованы 1:1 (комментарий `// was:` ведёт к исходному классу).
