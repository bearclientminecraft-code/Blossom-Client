package dev.blossom.aura.nursultan.spooky;

import dev.blossom.aura.nursultan.core.RotValue;

/**
 * Port of Nursultan {@code game.runtime.Wx} — the plan record the Wc pattern memory returns to WS.
 *
 * <p>Component order follows the original constructor (cg, f, f2, f3, f4, bl):
 * rotation=yaw/pitch pair, yawOffset={@code f_long} ({@code m_super()}), pitchOffset={@code f_static}
 * ({@code m_try()}), yawSpeed={@code f_transient} ({@code m_long()}), pitchSpeed={@code f_while}
 * ({@code m_while()}), active={@code f_try} ({@code m_static()}). The static factory mirrors
 * {@code Wx.m_super(cg,float,float)} = (rotation, 0, 0, yawSpeed, pitchSpeed, false).
 */
// was: Wx
record WxRecord(RotValue rotation, float yawOffset, float pitchOffset,
                float yawSpeed, float pitchSpeed, boolean active) {

    /** was: Wx.m_super(cg, float, float) — inactive plan carrying only the inbound speeds. */
    static WxRecord inactive(RotValue rotation, float yawSpeed, float pitchSpeed) {
        return new WxRecord(rotation, 0.0f, 0.0f, yawSpeed, pitchSpeed, false);
    }
}
