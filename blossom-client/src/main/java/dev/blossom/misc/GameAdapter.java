package dev.blossom.misc;

import dev.blossom.aura.rotation.Rotation;
import java.util.List;

/**
 * Everything the Misc modules need from the game. Implement it once against your client's mappings.
 * All methods are called on the client thread. Hotbar slots are 0..8 here; settings use 1..9 for the user.
 */
public interface GameAdapter {
    enum ItemKind { EMPTY, ENDER_PEARL, WIND_CHARGE, OTHER }

    /** An ender pearl entity owned by the local player. vel is its current delta movement, blocks per tick. */
    record PearlState(int id, Vec3 pos, Vec3 vel) {
    }

    /** World loaded, player alive, no screen open (chat, inventory, death screen). */
    boolean inGameplay();

    boolean isDead();

    void respawn();

    int selectedSlot();

    void selectSlot(int slot);

    ItemKind hotbarItem(int slot);

    /** Right click with the main hand, as a player pressing use. */
    void useMainHand();

    /** Rotation of the local player, which is what the use-item action will be sent with. */
    Rotation rotation();

    void setRotation(Rotation r);

    Vec3 eyePos();

    /** Player delta movement, blocks per tick. */
    Vec3 velocity();

    boolean onGround();

    List<PearlState> ownPearls();

    /** True when a block collision shape lies on the segment a-b. */
    boolean blockBetween(Vec3 a, Vec3 b);
}
