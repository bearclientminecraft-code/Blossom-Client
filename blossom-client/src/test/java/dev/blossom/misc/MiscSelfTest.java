package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;

import dev.blossom.misc.GameAdapter.ItemKind;
import dev.blossom.misc.GameAdapter.PearlState;
import java.util.*;

public class MiscSelfTest {
    static void check(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok: " + m); }

    static final class Ent {
        int id; Vec3 pos, prev, vel; int age; boolean pearl; double minDist = 1e9;
    }

    /** Fake world. Uses the same kinematics as PearlPhysics, so it validates timing and aiming, not the constants. */
    static final class FakeWorld implements GameAdapter {
        ItemKind[] slots = {ItemKind.ENDER_PEARL, ItemKind.WIND_CHARGE, ItemKind.OTHER, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY};
        int selected = 2;
        Rotation rot = new Rotation(0f, -90f);
        boolean dead; int respawnCalls;
        List<Ent> pearls = new ArrayList<>(), charges = new ArrayList<>();
        int nextId = 1; List<String> log = new ArrayList<>();
        Vec3 eye = new Vec3(0, 1.62, 0);

        public boolean inGameplay() { return !dead; }
        public boolean isDead() { return dead; }
        public void respawn() { respawnCalls++; }
        public int selectedSlot() { return selected; }
        public void selectSlot(int s) { selected = s; log.add("select " + s); }
        public ItemKind hotbarItem(int s) { return slots[s]; }
        public Rotation rotation() { return rot; }
        public void setRotation(Rotation r) { rot = r; }
        public Vec3 eyePos() { return eye; }
        public Vec3 velocity() { return Vec3.ZERO; }
        public boolean onGround() { return true; }
        public boolean blockBetween(Vec3 a, Vec3 b) { return b.y() < 0.0; } // flat floor at y = 0

        static Vec3 dir(Rotation r) {
            double y = Math.toRadians(r.yaw()), p = Math.toRadians(r.pitch());
            return new Vec3(-Math.cos(p) * Math.sin(y), -Math.sin(p), Math.cos(p) * Math.cos(y));
        }
        public void useMainHand() {
            ItemKind k = slots[selected];
            log.add("use " + k);
            Ent e = new Ent();
            e.id = nextId++;
            if (k == ItemKind.ENDER_PEARL) {
                e.pearl = true; e.pos = eye.add(new Vec3(0, -0.1, 0)); e.vel = dir(rot).scale(1.5);
                e.prev = e.pos; pearls.add(e);
            } else if (k == ItemKind.WIND_CHARGE) {
                e.pos = eye.add(new Vec3(0, PearlPhysics.CHARGE_SPAWN_Y_OFFSET, 0)); e.vel = dir(rot).scale(PearlPhysics.CHARGE_SPEED);
                e.prev = e.pos; charges.add(e);
            }
        }
        public List<PearlState> ownPearls() {
            List<PearlState> l = new ArrayList<>();
            for (Ent e : pearls) if (e.age >= 2) l.add(new PearlState(e.id, e.pos, e.vel));
            return l;
        }
        void advance() {
            for (Ent e : pearls) {
                e.age++; e.prev = e.pos; e.pos = e.pos.add(e.vel);
                e.vel = new Vec3(e.vel.x() * PearlPhysics.PEARL_DRAG, e.vel.y() * PearlPhysics.PEARL_DRAG - PearlPhysics.PEARL_GRAVITY, e.vel.z() * PearlPhysics.PEARL_DRAG);
            }
            for (Ent c : charges) { c.age++; c.prev = c.pos; c.pos = c.pos.add(c.vel); }
            for (Ent c : charges) for (Ent p : pearls)
                for (double s = 0; s <= 1.0001; s += 0.05)
                    c.minDist = Math.min(c.minDist, c.prev.lerp(c.pos, s).distanceTo(p.prev.lerp(p.pos, s)));
        }
    }

    record Note(Notifier.Level level, String title, String message) {}
    static final List<Note> notes = new ArrayList<>();
    static final Notifier NOTIFIER = (l, ti, m) -> notes.add(new Note(l, ti, m));

    static long now;
    static void run(FakeWorld w, MiscModule m, int ticks) {
        for (int i = 0; i < ticks; i++) {
            now += 16; m.onFrame(now); now += 17; m.onFrame(now); now += 17;
            w.advance(); m.onTick(now);
        }
    }

    public static void main(String[] a) {
        // Auto Respawn
        FakeWorld w = new FakeWorld();
        AutoRespawnModule ar = new AutoRespawnModule(w, NOTIFIER);
        w.dead = true; run(w, ar, 5);
        check(w.respawnCalls == 0, "auto respawn does nothing while disabled");
        ar.setEnabled(true); run(w, ar, 3);
        check(w.respawnCalls == 1, "auto respawn sends one respawn, not one per tick");
        run(w, ar, 25);
        check(w.respawnCalls == 2, "auto respawn retries after one second if still dead");
        w.dead = false; run(w, ar, 3); int before = w.respawnCalls; run(w, ar, 30);
        check(w.respawnCalls == before, "auto respawn is quiet while alive");
        check(notes.isEmpty(), "auto respawn sends no notifications");

        // Key Pearl
        w = new FakeWorld(); KeyPearlModule kp = new KeyPearlModule(w, NOTIFIER);
        kp.settings.activateKey = 70; kp.settings.delayMs = 100; kp.settings.returnToPrevious = true;
        kp.setEnabled(true); now = 0;
        kp.onKey(70, true); kp.onKey(70, false); run(w, kp, 10);
        check(w.log.equals(List.of("select 0", "use ENDER_PEARL", "select 2")), "key pearl: select, throw, return -> " + w.log);
        w = new FakeWorld(); kp = new KeyPearlModule(w, NOTIFIER); kp.settings.activateKey = 70; kp.settings.returnToPrevious = false;
        kp.settings.handSlot = 6; kp.settings.pearlKey = 1; kp.setEnabled(true);
        kp.onKey(70, true); run(w, kp, 10);
        check(w.log.equals(List.of("select 0", "use ENDER_PEARL", "select 5")), "key pearl: ends on hand slot 6 -> " + w.log);
        w = new FakeWorld(); w.slots[0] = ItemKind.OTHER; kp = new KeyPearlModule(w, NOTIFIER); kp.settings.activateKey = 70; kp.setEnabled(true);
        kp.onKey(70, true); run(w, kp, 5);
        kp.onKey(70, false); kp.onKey(70, true); run(w, kp, 2);
        check(w.log.isEmpty() && kp.status().contains("No ender pearl"), "key pearl: no pearl, nothing happens (" + kp.status() + ")");
        check(notes.size() == 1 && notes.get(0).level() == Notifier.Level.WARNING && notes.get(0).title().equals("Key Pearl"),
                "key pearl: one warning notification, repeats within 1 s are dropped");
        notes.clear();

        // PearlCatch: pearl up at several pitches
        for (float pitch : new float[]{-90f, -75f, -60f}) {
            w = new FakeWorld(); w.rot = new Rotation(35f, pitch);
            PearlCatchModule pc = new PearlCatchModule(w, NOTIFIER);
            pc.settings.activateKey = 71; pc.settings.flickDelayMs = 150; pc.setEnabled(true); now = 0;
            pc.onKey(71, true); run(w, pc, 80);
            boolean fired = w.charges.size() == 1;
            double miss = fired ? w.charges.get(0).minDist : -1;
            System.out.println("pitch " + pitch + " -> " + pc.status() + ", closest approach " + String.format("%.2f", miss) + ", log " + w.log);
            check(notes.size() == 1 && notes.get(0).level() == Notifier.Level.SUCCESS && notes.get(0).title().equals("PearlCatch"),
                    "pearlcatch pitch " + pitch + ": exactly one SUCCESS notification -> " + notes);
            notes.clear();
            check(fired && miss < 1.2, "pearlcatch pitch " + pitch + ": charge passes within explosion range of the pearl (" + String.format("%.2f", miss) + ")");
            check(w.selected == 2 && Math.abs(RotationMath.wrap(w.rot.yaw() - 35f)) < 0.01f && Math.abs(w.rot.pitch() - pitch) < 0.01f, "pearlcatch pitch " + pitch + ": slot and view restored");
        }

        // Horizontal pearl: report whatever happens, must not throw and must end idle
        w = new FakeWorld(); w.rot = new Rotation(0f, 0f);
        PearlCatchModule pc = new PearlCatchModule(w, NOTIFIER); pc.settings.activateKey = 71; pc.setEnabled(true); now = 0;
        pc.onKey(71, true); run(w, pc, 80);
        System.out.println("horizontal -> " + pc.status() + ", charges " + w.charges.size() + (w.charges.isEmpty() ? "" : ", closest " + String.format("%.2f", w.charges.get(0).minDist)));
        check(w.selected == 2, "pearlcatch horizontal: slot restored whatever the outcome");
        check(notes.size() == 1 && notes.get(0).level() == Notifier.Level.WARNING && notes.get(0).message().contains("no intercept"),
                "pearlcatch horizontal: one WARNING notification -> " + notes);
        notes.clear();

        // missing items
        w = new FakeWorld(); w.slots[1] = ItemKind.OTHER; pc = new PearlCatchModule(w, NOTIFIER); pc.settings.activateKey = 71; pc.setEnabled(true);
        pc.onKey(71, true); run(w, pc, 5);
        check(w.log.isEmpty() && pc.status().contains("No wind charge"), "pearlcatch: no wind charge, nothing happens");
        check(notes.size() == 1 && notes.get(0).level() == Notifier.Level.WARNING, "pearlcatch: missing item gives one WARNING notification -> " + notes);
    }
}
