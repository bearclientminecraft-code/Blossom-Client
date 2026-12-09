package dev.blossom.aura.rotation;

import java.util.Optional;

public interface RotationMode {
    /** Empty means: do not override, the player's real rotation goes out as usual. */
    Optional<RotationResult> update(RotationInput in);

    void reset();
}
