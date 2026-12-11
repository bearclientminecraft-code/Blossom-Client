package dev.blossom.misc;

import dev.blossom.misc.GameAdapter.ItemKind;
import dev.blossom.util.Humanize;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/** Key pearl: on the activate key, select the pearl, throw it, then switch to the hand slot (or back). */
public final class KeyPearlModule extends AbstractMiscModule {
    public static final class Settings {
        public int activateKey = -1;       // -1 = unset
        public int pearlKey = 0;           // hotbar number 1..9 holding the pearl, 0 = find automatically
        public int handSlot = 0;           // hotbar number 1..9 to end on, 0 = stay on the pearl slot
        public int delayMs = 50;           // wait between select, throw and switch
        public int humanizeMs = 0;         // Humanize Delay: the wait above varies by plus or minus this many ms, 0 = off
        public boolean returnToPrevious = true; // end on the slot that was selected before; wins over handSlot

        void sanitize() {
            pearlKey = clampInt(pearlKey, 0, 9);
            handSlot = clampInt(handSlot, 0, 9);
            delayMs = clampInt(delayMs, 0, 1000);
            humanizeMs = clampInt(humanizeMs, 0, Humanize.MAX_JITTER_MS);
        }
    }

    private enum State { IDLE, PEARL_SELECTED, THROWN }

    public final Settings settings = new Settings();
    /** Source of the Humanize Delay jitter; tests replace it. */
    public RandomGenerator random = ThreadLocalRandom.current();
    private State state = State.IDLE;
    private boolean keyDown;
    private boolean pendingTrigger;
    private int pearlSlot = -1;
    private int originalSlot = -1;
    private long nextAt;

    public KeyPearlModule(GameAdapter game, Notifier notifier) {
        super("Key Pearl", game, notifier);
    }

    @Override
    public void onKey(int key, boolean down) {
        if (key != settings.activateKey) {
            return;
        }
        if (down) {
            if (!keyDown) {
                keyDown = true;
                pendingTrigger = true;
            }
        } else {
            keyDown = false;
        }
    }

    @Override
    public void onTick(long nowMs) {
        clockMs = nowMs;
        settings.sanitize();
        boolean trigger = pendingTrigger;
        pendingTrigger = false;

        if (state != State.IDLE) {
            if (!isEnabled() || !game.inGameplay()) {
                abort("interrupted");
                return;
            }
            if (nowMs < nextAt) {
                return;
            }
            switch (state) {
                case PEARL_SELECTED -> {
                    if (game.selectedSlot() != pearlSlot || game.hotbarItem(pearlSlot) != ItemKind.ENDER_PEARL) {
                        abort("pearl slot changed");
                        return;
                    }
                    game.useMainHand();
                    state = State.THROWN;
                    nextAt = nowMs + Humanize.delayMs(settings.delayMs, settings.humanizeMs, random);
                    info("pearl thrown");
                }
                case THROWN -> {
                    switchToEndSlot();
                    state = State.IDLE;
                    info("done");
                }
                default -> {
                }
            }
            return;
        }

        if (trigger && isEnabled() && game.inGameplay()) {
            start(nowMs);
        }
    }

    private void start(long nowMs) {
        pearlSlot = findSlot(game, ItemKind.ENDER_PEARL, settings.pearlKey);
        if (pearlSlot < 0) {
            notice(Notifier.Level.WARNING, "No ender pearl in the configured slot");
            return;
        }
        originalSlot = game.selectedSlot();
        if (originalSlot != pearlSlot) {
            game.selectSlot(pearlSlot);
            nextAt = nowMs + Humanize.delayMs(settings.delayMs, settings.humanizeMs, random);
        } else {
            nextAt = nowMs;
        }
        state = State.PEARL_SELECTED;
        info("pearl selected");
    }

    private void switchToEndSlot() {
        int target = settings.returnToPrevious ? originalSlot : (settings.handSlot > 0 ? settings.handSlot - 1 : -1);
        if (target >= 0 && target != game.selectedSlot()) {
            game.selectSlot(target);
        }
    }

    private void abort(String reason) {
        if (originalSlot >= 0 && game.selectedSlot() != originalSlot && game.inGameplay()) {
            game.selectSlot(originalSlot);
        }
        state = State.IDLE;
        notice(Notifier.Level.WARNING, "Aborted: " + reason);
    }

    @Override
    protected void onDisabled() {
        if (state != State.IDLE) {
            abort("module disabled");
        }
    }
}
