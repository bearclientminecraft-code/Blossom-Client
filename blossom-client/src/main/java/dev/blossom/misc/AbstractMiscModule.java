package dev.blossom.misc;

abstract class AbstractMiscModule implements MiscModule {
    private static final long NOTICE_DEDUPE_MS = 1000;

    protected final GameAdapter game;
    protected final Notifier notifier;
    /** Last clock value the module saw; modules set it at the start of onTick/onFrame. */
    protected long clockMs;
    private final String name;
    private String lastNotice = "";
    private long lastNoticeAt = Long.MIN_VALUE / 2;
    private boolean enabled;
    private String status = "idle";

    protected AbstractMiscModule(String name, GameAdapter game, Notifier notifier) {
        this.name = name;
        this.game = game;
        this.notifier = notifier;
    }

    @Override public String name() { return name; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public void setEnabled(boolean enabled) {
        if (this.enabled && !enabled) {
            onDisabled();
        }
        this.enabled = enabled;
    }
    @Override public String status() { return status; }

    /** Status text only, for the UI. Use for intermediate steps. */
    protected void info(String s) { status = s; }

    /** Status text plus a client notification. Use for outcomes the player should notice. Repeats within 1 s are dropped. */
    protected void notice(Notifier.Level level, String message) {
        status = message;
        String key = level + ":" + message;
        if (key.equals(lastNotice) && clockMs - lastNoticeAt < NOTICE_DEDUPE_MS) {
            return;
        }
        lastNotice = key;
        lastNoticeAt = clockMs;
        notifier.notify(level, name, message);
    }

    /** Hook for cleanup when the module is switched off mid-action. */
    protected void onDisabled() {
    }

    static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** configured 1..9 = that exact slot (must hold kind), 0 = first hotbar slot holding kind. Returns 0..8 or -1. */
    static int findSlot(GameAdapter game, GameAdapter.ItemKind kind, int configured) {
        if (configured >= 1 && configured <= 9) {
            int i = configured - 1;
            return game.hotbarItem(i) == kind ? i : -1;
        }
        for (int i = 0; i < 9; i++) {
            if (game.hotbarItem(i) == kind) {
                return i;
            }
        }
        return -1;
    }
}
