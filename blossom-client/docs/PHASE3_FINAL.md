# Phase 3: final pass (status as of 2026-12-06)

NOT done here: `gradle selfTest`, `gradle guiSelfTest`, `gradle build`, running Minecraft. The project has no Gradle wrapper
(`gradlew`, `gradle/wrapper/*`) and the sandbox had no Gradle and no network. Build on your machine with a system Gradle
(`gradle wrapper --gradle-version <the one Loom 1.14 needs>` once, then `./gradlew build`) and run the checks below.

## Changed
- `render/core/VertexCodec.java`, `ShapeSpec.java`, `render/mc/ShapeRenderer.java`, `Render2D.java`, `shaders/core/glass.fsh`,
  `gui/ui/UiCanvas.java`: glass now fades with the global alpha. Before, while the menu opened (alpha < 1) the window glass was
  replaced by a flat tinted fill and jumped to real glass at the end of the 220 ms animation. The fade rides in the softness
  byte of the glass quad (unused for glass; 0 = opaque, so old callers are unchanged). No new blur pass, no new resource.
- `gui/layout/ThemeGridLayout.java`: two columns, two visible rows (= four cards), cell geometry as pure functions.
- `gui/page/ThemesPage.java`, `gui/page/ConfigPage.java`: two-column grids. One theme / one config is one cell, never full width.
  Config buttons Load | Save | Delete share the bottom row of the cell; hidden (scrolled-out) buttons no longer receive clicks.
- Tests: `GuiSelfTest` (grid geometry), `CoreSelfTest` (glass fade codec mirrors the shader), `tools/headless-check`
  (open-animation glass, grid clicks, 7 configs + 7 themes at 4 screen sizes x 3 Visual Themes x 3 languages with scrolling).

## Checked headless (stubs, no GPU): 371 + 19098 + 1042 checks, 0 failures
Visual and Accent theme are separate managers; ThemeEngine composes them per frame; panels take every color from `Theme`.

## Verify in game (not verified)
1. `glass.fsh` change compiles and the open animation fades the glass without a jump (shader never compiled here).
2. Themes/Config cells look right at GUI Scale 1..4 and Auto; Russian and German labels in the three Config buttons.
3. Liquid Glass look (tint, rim, readability on bright scenes) is still uncalibrated.
4. The unverified Yarn / Fabric API names listed in `docs/VERIFY.md` still apply.
