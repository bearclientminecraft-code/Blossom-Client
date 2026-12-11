package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;
import dev.blossom.misc.GameAdapter.ItemKind;
import dev.blossom.misc.GameAdapter.PearlState;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * PearlCatch: throw a pearl, switch to the wind charge, flick the camera so the charge meets the pearl
 * in flight, fire, then optionally return slot and view.
 */
public final class PearlCatchModule extends AbstractMiscModule {
    public static final class Settings {
        public int activateKey = -1;
        public int pearlSlot = 0;        // 1..9, 0 = find automatically
        public int windChargeSlot = 0;   // 1..9, 0 = find automatically
        public int delayMs = 50;         // wait between select, throw, fire and return steps
        public int flickDelayMs = 120;   // minimum duration of the camera flick, eased per rendered frame
        public int flickSpeedDegPerSec = 600; // peak turn speed of the flick; a longer turn takes longer (UNCALIBRATED)
        public boolean returnToPrevious = true; // return to the previous slot and view afterwards

        void sanitize() {
            pearlSlot = clampInt(pearlSlot, 0, 9);
            windChargeSlot = clampInt(windChargeSlot, 0, 9);
            delayMs = clampInt(delayMs, 0, 1000);
            flickDelayMs = clampInt(flickDelayMs, 0, 1000);
            flickSpeedDegPerSec = clampInt(flickSpeedDegPerSec, 60, 3600);
        }
    }

    private enum State { IDLE, SELECT_PEARL, WAIT_ENTITY, SELECT_WIND, FLICK, FIRED, RETURN_VIEW }

    public final Settings settings = new Settings();
    private State state = State.IDLE;
    private boolean keyDown;
    private boolean pendingTrigger;

    private int pearlSlot = -1;
    private int windSlot = -1;
    private int originalSlot = -1;
    private Rotation originalRotation;
    private Set<Integer> knownPearls = new HashSet<>();
    private int pearlId = -1;
    private long nextAt;
    private long deadline;
    private long flickStart;
    private Rotation flickFrom;
    private long flickDurationMs;      // minimum until the first aim solution fixes it from the turn angle
    private boolean durationFixed;
    private Rotation lastOut;          // rotation set on the previous frame
    private long lastFrameMs = -1;
    private long lastTickMs;
    private long returnDurationMs = -1;
    private long noSolutionSince = -1;
    private long returnStart;
    private Rotation returnFrom;
    private boolean viewReturned;
    private boolean cameraTouched;

    public PearlCatchModule(GameAdapter game, Notifier notifier) {
        super("PearlCatch", game, notifier);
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
    public void onTick(long now) {
        clockMs = now;
        lastTickMs = now;
        settings.sanitize();
        boolean trigger = pendingTrigger;
        pendingTrigger = false;

        if (state == State.IDLE) {
            if (trigger && isEnabled() && game.inGameplay()) {
                start(now);
            }
            return;
        }
        if (!isEnabled() || !game.inGameplay()) {
            abort("interrupted");
            return;
        }

        switch (state) {
            case SELECT_PEARL -> {
                if (now < nextAt) {
                    return;
                }
                if (game.selectedSlot() != pearlSlot || game.hotbarItem(pearlSlot) != ItemKind.ENDER_PEARL) {
                    abort("pearl slot changed");
                    return;
                }
                game.useMainHand();
                state = State.WAIT_ENTITY;
                deadline = now + PearlPhysics.ENTITY_TIMEOUT_MS;
                info("pearl thrown, waiting for its entity");
            }
            case WAIT_ENTITY -> {
                for (PearlState p : game.ownPearls()) {
                    if (!knownPearls.contains(p.id())) {
                        pearlId = p.id();
                        break;
                    }
                }
                if (pearlId >= 0) {
                    if (game.selectedSlot() != windSlot) {
                        game.selectSlot(windSlot);
                    }
                    nextAt = now + settings.delayMs;
                    state = State.SELECT_WIND;
                    info("wind charge selected");
                } else if (now > deadline) {
                    abort("pearl entity not found");
                }
            }
            case SELECT_WIND -> {
                if (now < nextAt) {
                    return;
                }
                if (game.selectedSlot() != windSlot || game.hotbarItem(windSlot) != ItemKind.WIND_CHARGE) {
                    abort("wind charge slot changed");
                    return;
                }
                if (pearl() == null) {
                    abort("pearl is gone");
                    return;
                }
                flickStart = now;
                flickFrom = game.rotation();
                lastOut = flickFrom;
                lastFrameMs = -1;
                flickDurationMs = settings.flickDelayMs;
                durationFixed = false;
                cameraTouched = true;
                deadline = now + flickDurationMs + PearlPhysics.FLICK_EXTRA_TIMEOUT_MS;
                noSolutionSince = -1;
                state = State.FLICK;
                info("aiming");
            }
            case FLICK -> tickFlick(now);
            case FIRED -> {
                if (now < nextAt) {
                    return;
                }
                if (settings.returnToPrevious) {
                    returnFrom = game.rotation();
                    lastOut = returnFrom;
                    lastFrameMs = -1;
                    returnDurationMs = -1;
                    returnStart = now;
                    viewReturned = false;
                    state = State.RETURN_VIEW;
                } else {
                    state = State.IDLE;
                    notice(Notifier.Level.SUCCESS, "Wind charge fired at the pearl");
                }
            }
            case RETURN_VIEW -> {
                if (viewReturned) {
                    if (originalSlot >= 0 && game.selectedSlot() != originalSlot) {
                        game.selectSlot(originalSlot);
                    }
                    state = State.IDLE;
                    notice(Notifier.Level.SUCCESS, "Wind charge fired at the pearl");
                }
            }
            default -> {
            }
        }
    }

    private void tickFlick(long now) {
        if (game.selectedSlot() != windSlot || game.hotbarItem(windSlot) != ItemKind.WIND_CHARGE) {
            abort("wind charge slot changed");
            return;
        }
        PearlState pearl = pearl();
        if (pearl == null) {
            abort("pearl landed before the catch");
            return;
        }
        if (now > deadline) {
            abort("aim timed out");
            return;
        }
        Optional<PearlIntercept.Solution> sol = solve(pearl, PearlPhysics.FIRE_LATENCY_BIAS_TICKS);
        if (sol.isEmpty()) {
            if (noSolutionSince < 0) {
                noSolutionSince = now;
            } else if (now - noSolutionSince > PearlPhysics.NO_SOLUTION_TIMEOUT_MS) {
                abort("no intercept: the charge cannot reach this pearl path");
            }
            return;
        }
        noSolutionSince = -1;
        fixDuration(sol.get().rotation());
        boolean flickDone = flickProgress(now) >= 1.0;
        double error = RotationMath.angleBetween(game.rotation(), sol.get().rotation());
        if (flickDone && error <= PearlPhysics.FIRE_TOLERANCE_DEG) {
            game.useMainHand();
            state = State.FIRED;
            nextAt = now + settings.delayMs;
            info("charge fired");
        }
    }

    @Override
    public void onFrame(long now) {
        if (state == State.FLICK) {
            PearlState pearl = pearl();
            if (pearl == null) {
                return;
            }
            long dtMs = frameDelta(now);
            // The pearl state is the one from the last tick, so the fire tick is counted from that tick: the aim point
            // then only changes when a tick runs, not on every frame.
            int f = FlickMath.fireTicks(flickStart + flickDurationMs, lastTickMs) + PearlPhysics.FIRE_LATENCY_BIAS_TICKS;
            Optional<PearlIntercept.Solution> sol = solve(pearl, f);
            if (sol.isPresent()) {
                Rotation target = sol.get().rotation();
                fixDuration(target);
                Rotation out = FlickMath.step(flickFrom, target, lastOut, FlickMath.smooth(flickProgress(now)),
                        FlickMath.maxStepDeg(settings.flickSpeedDegPerSec, dtMs), FlickMath.POLE_HOLD_DEG);
                game.setRotation(out);
                lastOut = out;
            }
        } else if (state == State.RETURN_VIEW && !viewReturned && originalRotation != null) {
            long dtMs = frameDelta(now);
            if (returnDurationMs < 0) {
                returnDurationMs = FlickMath.durationMs(RotationMath.angleBetween(returnFrom, originalRotation),
                        settings.flickDelayMs, settings.flickSpeedDegPerSec);
            }
            double p = returnDurationMs <= 0 ? 1.0 : Math.min(1.0, (now - returnStart) / (double) returnDurationMs);
            Rotation out = FlickMath.step(returnFrom, originalRotation, lastOut, FlickMath.smooth(p),
                    FlickMath.maxStepDeg(settings.flickSpeedDegPerSec, dtMs), 0.0);
            game.setRotation(out);
            lastOut = out;
            if (p >= 1.0 && FlickMath.sameView(out, originalRotation)) {
                viewReturned = true;
            }
        }
    }

    /** Sets the flick duration once, from the angle to the first aim solution: a long turn takes longer, never less than Flick Duration. */
    private void fixDuration(Rotation target) {
        if (durationFixed) {
            return;
        }
        durationFixed = true;
        flickDurationMs = FlickMath.durationMs(RotationMath.angleBetween(flickFrom, target), settings.flickDelayMs, settings.flickSpeedDegPerSec);
        deadline = flickStart + flickDurationMs + PearlPhysics.FLICK_EXTRA_TIMEOUT_MS;
    }

    /** Milliseconds since the previous frame of the current flick or return, 1..100 (16 for the first frame). */
    private long frameDelta(long now) {
        long dt = lastFrameMs < 0 ? 16 : now - lastFrameMs;
        lastFrameMs = now;
        return Math.max(1L, Math.min(100L, dt));
    }

    private Optional<PearlIntercept.Solution> solve(PearlState pearl, int fireDelayTicks) {
        return PearlIntercept.solve(game.eyePos(), game.velocity(), game.onGround(),
                pearl.pos(), pearl.vel(), fireDelayTicks, game::blockBetween);
    }

    private PearlState pearl() {
        for (PearlState p : game.ownPearls()) {
            if (p.id() == pearlId) {
                return p;
            }
        }
        return null;
    }

    private double flickProgress(long now) {
        if (flickDurationMs <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (now - flickStart) / (double) flickDurationMs));
    }

    private void start(long now) {
        pearlSlot = findSlot(game, ItemKind.ENDER_PEARL, settings.pearlSlot);
        windSlot = findSlot(game, ItemKind.WIND_CHARGE, settings.windChargeSlot);
        if (pearlSlot < 0 || windSlot < 0) {
            notice(Notifier.Level.WARNING, pearlSlot < 0 ? "No ender pearl in the configured slot" : "No wind charge in the configured slot");
            return;
        }
        originalSlot = game.selectedSlot();
        originalRotation = game.rotation();
        knownPearls = new HashSet<>();
        for (PearlState p : game.ownPearls()) {
            knownPearls.add(p.id());
        }
        pearlId = -1;
        cameraTouched = false;
        if (originalSlot != pearlSlot) {
            game.selectSlot(pearlSlot);
            nextAt = now + settings.delayMs;
        } else {
            nextAt = now;
        }
        state = State.SELECT_PEARL;
        info("pearl selected");
    }

    private void abort(String reason) {
        if (game.inGameplay()) {
            if (cameraTouched && originalRotation != null) {
                game.setRotation(originalRotation);
            }
            if (originalSlot >= 0 && game.selectedSlot() != originalSlot) {
                game.selectSlot(originalSlot);
            }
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
