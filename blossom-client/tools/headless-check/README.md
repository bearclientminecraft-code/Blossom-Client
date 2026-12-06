# Headless GUI check (no Minecraft)

Runs the real menu code (MenuView, all pages, themes, search, config, key bind) against small stand-ins for the
Minecraft/Fabric/LWJGL classes and a recording Render2D. It catches logic errors, bad geometry (NaN), unbalanced
clip/alpha stacks and wrong click handling. It does NOT prove anything about real rendering, shaders, or the
real Minecraft 1.21.11 API names - those still need a run in game.

From the project root with a JDK 21 (Linux/macOS shell):

    SRC=src/main/java/dev/blossom
    mkdir -p /tmp/hc && javac -encoding UTF-8 -d /tmp/hc \
      $(find tools/headless-check/stubs -name '*.java') $(find $SRC/render/core -name '*.java') \
      $SRC/render/mc/text/FontStyle.java $(find $SRC/client -name '*.java') \
      src/test/java/dev/blossom/client/gui/GuiSelfTest.java tools/headless-check/Harness.java
    cp -r src/main/resources/* /tmp/hc/ && java -cp /tmp/hc dev.blossom.client.gui.Harness

