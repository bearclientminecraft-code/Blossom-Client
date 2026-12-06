# Part 2: navigation, modules, settings, theming

Built on Part 1 (Render Engine and GUI skeleton); nothing was replaced, the architecture was extended.

## What exists
- Sidebar, strictly in order: Combat, Movement, Visual, Player, Misc | Settings, Themes, Config. Own vector icon per tab
  (`ui/Icons`), accent-colored active state, gliding selection pill, animated page switch (fade + slide).
- Module pages: one module per full-width row, collapsed at start, left click = enable/disable, right click = expand
  settings (only modules that really have settings), A-Z sort kept by `ModuleRegistry`, live search across all categories
  with a "nothing found" message and a clear button.
- Player card (sidebar, bottom-left): initials avatar, account name, "Fabric <version>".
- Settings: Open Menu bind (default Right Shift, applied at once, Esc cancels), Visual Theme (Dark / Light / Liquid Glass),
  Language (Russian / English / German).
- Themes: (Phase 3: now two columns x two rows) card grid, exactly 4 cards per viewport (inner scroll beyond), 5 swatches per card, selected marker,
  hover animation. Blossom Theme is the default and the only theme. Registering another `AccentTheme` adds a card.
- Config: create / save (overwrite) / load / delete (two-step) with a list; damaged files are flagged and never break anything.

## Architecture
- `theme/VisualThemeManager` + `VisualTheme`/`VisualSurface`: surfaces, text, borders, glass amount. Colors of Dark/Light/Liquid
  live only there.
- `theme/AccentThemeManager` + `AccentTheme`: palettes and registry. Blossom hex values live only in `BlossomTheme`.
- `theme/ThemeEngine.resolve()` -> `Theme` snapshot per frame. Components read colors from `Theme`; text colors come from the
  Visual Theme, accent colors are checked with `Contrast` (accent text is darkened/lightened until 4.5:1 on the surface).
- `ui/Panels`: the only code that paints windows/cards/fields/buttons per Visual Theme. Liquid Glass = real blurred glass
  (`Render2D.glass`) + smoked tint + light falloff + specular streaks + gradient border + rim; fades in during a switch.
- `i18n/LocalizationManager` + `assets/blossom_render/lang/{en,ru,de}.properties`; the active language is read every frame.
- `GuiContext`: all services and persistence.

## Registering the client's modules
```java
GuiContext gui = BlossomClientGui.context();
gui.registerModule(new Module("sprint", "Sprint", "module.sprint.desc", ModuleCategory.MOVEMENT,
    List.of(new BooleanSetting("toggle", "module.sprint.toggle", true)), enabled -> { /* your logic */ }));
```
Or implement `api.ModuleDescriptor` on your own module class. `description`/setting names may be lang keys or plain text.
After changing a value from your own code call `gui.modulesChanged()` so it is saved.
**Demo modules** (`DemoModules`, no game logic) are registered only in a Gradle dev run or with `-Dblossom.gui.demo=true`
(`=false` turns them off).

## Files written
- `config/blossom-gui.properties`: language, visualTheme, accentTheme, menuKey, lastTab (saved at once).
- `config/blossom/modules.properties`: module enabled flags and settings (saved ~0.6 s after the last change, on close, on exit).
- `config/blossom/configs/NAME.properties`: named configs (everything above). Loading a config does not switch the open tab;
  its lastTab applies on the next open.

## Checks
- `gradle guiSelfTest` (pure logic, 336 checks) and `tools/headless-check` (full menu against stand-ins, 52 checks).
