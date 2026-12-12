package dev.blossom.aura.nursultan;

/**
 * pg (SPOOKY, id spooky). NOT PORTED: the original is a pipeline over 73 classes (about 406 KB of bytecode, a neural policy
 * whose model file is not in client.jar). The mode stays selectable so ordinals and saved profiles keep their meaning,
 * but it never changes the rotation and {@link #available()} is false so the UI and Aura can report it.
 */
public final class SpookyMode implements NMode {
    @Override public NRot rotate(NContext c, boolean attackFlag, float range) { return c.serverRotation(); }
    @Override public boolean available() { return false; }
}
