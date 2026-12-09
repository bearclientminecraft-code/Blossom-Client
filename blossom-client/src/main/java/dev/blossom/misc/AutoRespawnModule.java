package dev.blossom.misc;

public final class AutoRespawnModule extends AbstractMiscModule {
    private static final long RETRY_MS = 1000;
    private long nextAllowed;

    public AutoRespawnModule(GameAdapter game, Notifier notifier) {
        super("Auto Respawn", game, notifier);
    }

    @Override
    public void onTick(long nowMs) {
        clockMs = nowMs;
        if (!isEnabled()) {
            return;
        }
        if (!game.isDead()) {
            nextAllowed = 0;
            return;
        }
        if (nowMs >= nextAllowed) {
            game.respawn();
            nextAllowed = nowMs + RETRY_MS;
            info("respawn sent");
        }
    }
}
