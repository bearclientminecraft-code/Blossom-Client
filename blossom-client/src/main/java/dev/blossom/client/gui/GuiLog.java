package dev.blossom.client.gui;

import java.util.function.Consumer;

/**
 * Minimal logging seam for the pure GUI classes (no slf4j dependency, so they run in the self-test).
 * The Minecraft entrypoint installs the real logger with {@link #sink(Consumer)}.
 */
public final class GuiLog {
    private static volatile Consumer<String> sink = s -> System.err.println("[BlossomGui] " + s);

    private GuiLog() {}

    public static void sink(Consumer<String> warnSink) { if (warnSink != null) sink = warnSink; }

    public static void warn(String message) { sink.accept(message); }
}
