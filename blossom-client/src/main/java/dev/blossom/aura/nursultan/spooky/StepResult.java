package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/** Result of the step evaluator. Port of Nursultan {@code game.runtime.We} (record {@code rotation;yawSpeed;pitchSpeed}). */
public record StepResult(RotValue rotation, float limitA, float limitB) {}
