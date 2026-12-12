# Nursultan Aura + Target ESP port

Source of truth: `client.jar` bytecode (javap + a constant-table resolver), not the report text.

## Ported
- Rotation modes (ordinal order verified against `ar.<clinit>`): Grim (pB), HolyWorld (pb), Matrix (pK), Legit (pG),
  Legit Snap (pV), Funtime Snap (pv). Core: `dev.blossom.aura.nursultan` (pure Java, `NursultanSelfTest`).
- Aim point grid (`su`), GCD snap (`sV`), rotation math (`OOCJ`, `cW`).
- Target ESP: Circle (pm), Spirits (pY), Square (pT) with `glow.png` / `target.png`.
- 26 AttackAura settings with original names, defaults, bounds.

## Ported since the first drop (read from ah / at / pO / pU / pP / Rf / AttackAura)
- Target selection exactly as pU/pP: candidate box = player box + (attackRadius + 2); filter rules (aim point inside attackRadius,
  wall rule, villagers / mobs / players, naked, invisible-and-naked), order (aim point out of reach, non-player, priority key).
- Priority keys: DISTANCE, HEALTH, FOV (squared angle from the sent rotation to the target's feet), ARMOR (-armor), SMART
  (distance/3 + health/20; the original's third term is the same for every target).
- Attack flow of AttackAura.x()/m_try: rotation with flag off, gates (dontAttackIf, aim ray, 10-tick delay + cooldown(0.5) > 0.9,
  sprint skip, crit check), rotation with flag on, attack only if the ray along it hits the target. After the attack the delay
  counter resets; Funtime sprint stops sprinting right before a crit attack; sprint FAST drops sprint one tick early.

## Not ported
- Spooky (pg): 73-class pipeline, model file absent from client.jar. Selectable, never rotates.
- LEGIT sprint branch (AttackAura.e() / sr trace), PacketCriticals, ElytraTarget, TickRateSync, friends list (not in Blossom).
- FOV circle (showFov, renderColor), movementCorrection (no movement-input hook), increaseCritAccuracy (needs the delayed-packet
  queue), detectionRadius (no consumer in the analysed classes).
- No effect in the original too: onlyWhileSpaceHolding (both branches rejoin), autoBreakEnemyShield (calls a health lookup and
  discards the result).

## Assumed (verify in game)
- `ORn.mt()` = entity flag 7 = gliding; `yY.f_double[39]` = `Entity.age`; `yY.m_volatile(F)` = `getAttackCooldownProgress`;
  `wf.m_class()` = ticks since last attack; jl animation easing = linear; Circle clock = `player.age`.
- `su.m_static(uy)` = canCrit, `PC()` = onGround, `Pi()` = invisible flag (5, from the table), MOBS = every MobEntity except villagers (ORI/OSM read as MobEntity/VillagerEntity).
- `sY.m_while(int,float)` (theme darkening) = RGB scale.

## Unverified 1.21.11 API names (compile errors here are name drift)
See the UNVERIFIED notes in `AuraModule`, `NMcContext`, `BlossomPipelines`, `WorldLayers`, `NursultanTargetEsp`.
