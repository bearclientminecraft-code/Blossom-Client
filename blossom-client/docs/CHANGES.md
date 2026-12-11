# Changes: all seven Nursultan rotations in Auto Mace / Auto Stun Slam
- The Rotation row of Auto Mace and Auto Stun Slam got the seven Nursultan modes (Grim Vulcan, HolyWorld, Matrix,
  Legit, Spooky, Legit Snap, Funtime Snap) on top of the three original options (GrimAC Snap, Snap Legit, Basic —
  untouched). The combat modules feed the same unmodified providers as Aura through the new `NursRotationAdapter`
  (fresh `NursCtx` per tick, per-module previous-rotation chaining, GCD quantization), the rotation goes out
  silently through the same `RotationManager` plan as GrimAC Snap, and the attack fires only when that rotation
  ray-reaches the plan's target box and the movement packet really carried it (same `rotationReady` gate).
- Controller: the Nursultan modes track every armed tick (needed for Legit/Spooky/Funtime convergence), so
  `busy()` now also covers a planned tracking rotation — Aura keeps leaving ticks the combat rotation owns.
  `NursGlue.ticksSinceAttack` is reset after a real combat attack (Grim abort gate / Spooky short window read it).
- Mode-internal settings (yaw/pitch speed, random strength, rotate pitch, snap on hit, through walls) are fixed
  at the ported Nursultan defaults (`AuraSettings`); only Radius feeds attackRadius. `attacking` keeps the original
  call-site meaning, so Spooky still returns null on attack ticks (original `pg` behavior) — documented in
  COMBAT.md, not worked around.
- Not compiled / not run in game (no MC 1.21.11 toolchain in this sandbox): needs the usual
  `gradle build` + in-game pass.

# Changes: Aura / Target ESP wiring pass (targeted, no algorithm rewrites)
- Aura settings that did nothing are now wired or visibly inert:
  - `targets` was a stub (every category passed the filter): players → only players, mobs → only MobEntity,
    villagers → AbstractVillagerEntity, invisibles → only invisible, naked → unarmored players (original was a
    multi-select; each option filters to its category).
  - `showTarget` (Aura's Target ESP row) now actually drives the effect: while Aura is enabled its value is the
    render mode; with Aura off the Target Esp module's own Mode row applies. The FOV circle follows the same rule
    (module draws it while active with Show FOV, White/Theme color; otherwise Aura draws it with renderColor) —
    no double circle. The Target Esp module's `show_fov` was dead before: it now gates the module circle.
  - `movementCorrection`, `increaseCritAccuracy` and `bypassThroughWalls` are marked "(no hook, inert)" in the GUI
    (they need a movement-input / outgoing-packet hook that Blossom does not have).
  - `dontAttackIf: usingFood` dropped a meaningless leftover condition; the food check is the FOOD component test.
- Spooky: the pipeline was rebuilt every tick (ensure compared NursCtx identity, the module hands out a fresh ctx
  per tick), so all planner/pipeline state was lost. Now built once, the per-tick snapshot goes through
  `SpookyContext.bind`, and `RotationModes.resetSpooky()` runs on Aura toggle-off / death / fault (the old
  resetState loop was dead code).
- Target Esp module: rendering is now gated on the module toggle (it drew while disabled); the documented fallback
  chain (entity hit last within the hold window → nearest living entity) is actually implemented; the mode list got
  "soul" back (the Blossom renderer) with Speed / Thickness / Size / Color (White/Theme) settings re-bound to
  SoulTargetEsp (the lang keys and the renderer existed, the settings were dropped in the port).
- Real textures in the ESP: the world renderer has a textured-quad path (`WorldRenderer.texturedQuad`/
  `texturedBillboard`, pipelines `WORLD_TEX_*` on vanilla `core/position_tex_color`, one RenderLayer per texture in
  `WorldLayers.textured`). Spirits (ghosts) draws glow.png, Square (rhombus) draws target.png with the original
  4 rainbow corner tints plus a soft glow.png halo, Soul sparks draw glow.png. UNVERIFIED on 1.21.11: the shader id,
  `POSITION_TEXTURE_COLOR` and `RenderSetup.withTexture` (one-line fixes if the names differ).

# Changes: Blossom fixes (combat, menu, Target Esp)
- Auto Mace / Auto Stun Slam attack by themselves while armed (key held or Always); your own click is only swallowed in the tick of a planned attack. `onAttackClick` no longer starts attacks.
- GrimAC Snap is shown on your own model in third person (F5) for ~0.2 s, then fades; first person is unchanged. New mixin `LivingEntityRendererSnapMixin` (UNVERIFIED target, require = 0), status in `/blossomcombat hooks`.
- Spear Swap: attacks with the spear between the swaps (new settings Lunges, Wait Cooldown).
- Fov circle: one anti-aliased ring (Render2D.ring) instead of single-pixel squares.
- Menu: right click on a mode setting opens a list to pick an option, left click still cycles. Arrow keys / Page Up/Down / Home/End scroll Themes, Config and Settings.
- Theme cards use a fixed neutral surface (`ThemeEngine.neutral()`), so selecting an accent theme no longer recolors them; the selected card is marked with its own accent.
- Target Esp: new renderer `render/mc/esp/SoulTargetEsp` (your file, plus Color option and reset()), settings Speed, Thickness, Size, Color (White/Theme), Tint On Hit. `visuals/render/SoulTargetRenderer` removed.

# Changes in this fix
- textures/gui/hud: 7 icons regenerated at 128x128 from the reference sheet (IoU 0.989-0.998 against it). **Delete `cloud.png`** from the project: it was a wrong asset (cloud with a gap, no gauge) and is not used any more.
- HudPainter: texture side constant 64 -> 128 (`ICON_TEX`).
- WatermarkElement: icons follow the sheet order; BPS has no icon in the sheet, so it is text only (second row).
- Notifications: module ON/OFF pills (HudNotifications.moduleToggled, HudModuleToggles watcher wired in HudManager.tick and HudState.resetWorldData).

# Key binds (Activate Key)
- New setting kind `KeySetting` (GLFW key code or `none`; stored as the number, legacy letters A-Z still load). New window `ui/KeyBindPopup` (4:3, slides out under the pill) used by `ModuleListPage`: click the Activate Key row, click the key, press any keyboard key. Esc cancels the capture, "Unbind" clears, click-away closes.
- Auto Mace, Auto Stun Slam and Spear Swap use it (`CombatSettings.key`, `pressed`). Strings `bind.*` in en/ru/de.
- Checked only with the headless harness (tools/headless-check) and GuiSelfTest; the combat classes and the real rendering were not compiled or run.
- Follow-up: the bind window is centered in the menu window and opens from its center line; Spear Swap's "Item Slot" is now "Hand Slot" (same id `item_slot`) and every cycle ends on it.

# Aura rotation and Misc modules
- Added `dev.blossom.aura.rotation` (GrimAC Snap/Focus, jitter, FOV filter) and `dev.blossom.misc` (Key Pearl, PearlCatch, Auto Respawn) from aura-modules.zip; new entry point `MiscEntrypoint`, gradle tasks `auraSelfTest`, `miscSelfTest`. The Minecraft layer is UNVERIFIED and not compiled here; see docs/AURA_MISC.md.
