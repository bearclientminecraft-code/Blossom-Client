# Changes in this fix
- textures/gui/hud: 7 icons regenerated at 128x128 from the reference sheet (IoU 0.989-0.998 against it). **Delete `cloud.png`** from the project: it was a wrong asset (cloud with a gap, no gauge) and is not used any more.
- HudPainter: texture side constant 64 -> 128 (`ICON_TEX`).
- WatermarkElement: icons follow the sheet order; BPS has no icon in the sheet, so it is text only (second row).
- Notifications: module ON/OFF pills (HudNotifications.moduleToggled, HudModuleToggles watcher wired in HudManager.tick and HudState.resetWorldData).
