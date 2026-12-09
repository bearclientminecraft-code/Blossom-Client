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
