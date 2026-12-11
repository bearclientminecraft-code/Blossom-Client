package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import dev.blossom.aura.rotation.RotationMath;
import java.util.ArrayList;
import java.util.List;

/** Probe: how smooth is the PearlCatch camera path in the fake world (per set-rotation call = per rendered frame). */
public class CamProbe {
    public static final class W implements GameAdapter {
        ItemKind[] slots = {ItemKind.ENDER_PEARL, ItemKind.WIND_CHARGE, ItemKind.OTHER, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY, ItemKind.EMPTY};
        int selected = 2; Rotation rot; List<Rotation> frames = new ArrayList<>(); List<Long> times = new ArrayList<>();
        List<Vec3[]> pearls = new ArrayList<>(); int pAge; Vec3 pPos, pVel; boolean thrown; int charges;
        Vec3 eye = new Vec3(0, 1.62, 0); Vec3 vel = Vec3.ZERO;
        public boolean inGameplay() { return true; } public boolean isDead() { return false; } public void respawn() {}
        public int selectedSlot() { return selected; } public void selectSlot(int s) { selected = s; }
        public ItemKind hotbarItem(int s) { return slots[s]; } public Rotation rotation() { return rot; }
        public void setRotation(Rotation r) { rot = r; frames.add(r); times.add(now); }
        public Vec3 eyePos() { return eye; } public Vec3 velocity() { return vel; } public boolean onGround() { return true; }
        public boolean blockBetween(Vec3 a, Vec3 b) { return b.y() < 0.0; }
        static Vec3 dir(Rotation r) { double y = Math.toRadians(r.yaw()), p = Math.toRadians(r.pitch()); return new Vec3(-Math.cos(p) * Math.sin(y), -Math.sin(p), Math.cos(p) * Math.cos(y)); }
        public void useMainHand() {
            if (slots[selected] == ItemKind.ENDER_PEARL) { thrown = true; pPos = eye.add(new Vec3(0, -0.1, 0)); pVel = dir(rot).scale(1.5).add(new Vec3(vel.x(), 0, vel.z())); }
            else if (slots[selected] == ItemKind.WIND_CHARGE) charges++;
        }
        public List<PearlState> ownPearls() { List<PearlState> l = new ArrayList<>(); if (thrown && pAge >= 2) l.add(new PearlState(1, pPos, pVel)); return l; }
        void advance() { if (!thrown) return; pAge++; pPos = pPos.add(pVel); pVel = new Vec3(pVel.x() * PearlPhysics.PEARL_DRAG, pVel.y() * PearlPhysics.PEARL_DRAG - PearlPhysics.PEARL_GRAVITY, pVel.z() * PearlPhysics.PEARL_DRAG); }
    }
    public static long now;
    public static void main(String[] args) {
        float[][] cases = {{35f,-75f,1},{35f,-88f,1},{170f,-85f,1},{-175f,-89.5f,1},{0f,-82f,1},{35f, -60f}, {35f, -75f}, {170f, -65f}, {-175f, -70f}, {35f, -90f}, {170f, -88f}, {-175f, -89.5f}, {90f, -86f}};
        for (float[] c : cases) {
            W w = new W(); w.rot = new Rotation(c[0], c[1]); if (c.length > 2) w.vel = new Vec3(0.22, 0, -0.15);
            PearlCatchModule pc = new PearlCatchModule(w, (l, t, m) -> {}); pc.settings.activateKey = 71; pc.setEnabled(true); now = 0;
            pc.onKey(71, true);
            Rotation start = w.rot;
            double[] frameJitterRng = {0};
            for (int i = 0; i < 80; i++) { now += 16; pc.onFrame(now); now += 17; pc.onFrame(now); now += 17; w.advance(); pc.onTick(now); }
            double maxStep = 0, maxYaw = 0, peakSpeed = 0, peakYawSpeed = 0, peakJump = 0, prevV = 0; int reversals = 0; double lastDy = 0; double totalYaw = 0; double peakSecond = 0;
            Rotation prev = start; long prevT = 0;
            for (int fi = 0; fi < w.frames.size(); fi++) { Rotation r = w.frames.get(fi); long ft = w.times.get(fi); double secs = Math.max(1, ft - prevT) / 1000.0; if (fi == 0) secs = 0.0165; prevT = ft;
                float dy = RotationMath.wrap(r.yaw() - prev.yaw()), dp = r.pitch() - prev.pitch();
                double step = Math.hypot(dy, dp); maxStep = Math.max(maxStep, step); peakSpeed = Math.max(peakSpeed, step / secs); peakJump = Math.max(peakJump, Math.abs(step / secs - prevV)); prevV = step / secs; peakYawSpeed = Math.max(peakYawSpeed, Math.abs(dy) / secs); maxYaw = Math.max(maxYaw, Math.abs(dy));
                if (Math.abs(dy) > 0.05) { if (lastDy != 0 && Math.signum(dy) != Math.signum(lastDy)) reversals++; lastDy = dy; }
                totalYaw += Math.abs(dy); prev = r;
            }
            System.out.printf((c.length > 2 ? "MOVING " : "still  ") + "start yaw %.0f pitch %.0f: fired=%d status=%s frames=%d peak=%.0f deg/s peakYaw=%.0f deg/s speedJump=%.0f deg/s yawReversals=%d totalYawTravel=%.1f%n",
                c[0], c[1], w.charges, pc.status(), w.frames.size(), peakSpeed, peakYawSpeed, peakJump, reversals, totalYaw);
        }
    }
}
