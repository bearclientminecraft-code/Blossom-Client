package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Final pipeline result. Port of Nursultan {@code game.runtime.WE}.
 * Original component/field order was (yawSpeed f_super, pitchSpeed f_while, rotation f_static) with
 * ctor {@code WE(cg, f, f2)} mapping cg→rotation, f→yawSpeed, f2→pitchSpeed; the port pins the
 * readable component order (rotation, speedYaw, speedPitch) per the shared contract.
 */
// was: WE
public record FinalResult(RotValue rotation, float speedYaw, float speedPitch) {}
