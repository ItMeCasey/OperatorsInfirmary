package com.itmecasey.oi.client;

import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;

/**
 * Pure-Java asymmetric limp animation math for hurt, fractured, or destroyed legs.
 * No Minecraft dependencies so it can be unit-tested directly.
 */
public final class LimpMath {
    public static final int NONE = 0;
    public static final int LEFT = 1;
    public static final int RIGHT = 2;
    public static final int BOTH = 3;

    /**
     * Computed limp pose offsets.
     * <ul>
     *   <li>{@code bodyRoll}: Z-axis body roll in radians (positive leans right, away from a hurt left leg)</li>
     *   <li>{@code headDip}: vertical dip offset in model pixels (positive moves down in Minecraft model space)</li>
     *   <li>{@code leftLegScale}, {@code rightLegScale}: swing amplitude multipliers in {@code [0, 1]}</li>
     *   <li>{@code leftLegBend}, {@code rightLegBend}: additive X-axis drag bend in radians</li>
     *   <li>{@code cameraRollDeg}: subtle first-person camera roll in degrees</li>
     *   <li>{@code cameraDip}: subtle first-person vertical dip magnitude (blocks/bob scale)</li>
     * </ul>
     */
    public record Limp(
            float bodyRoll,
            float headDip,
            float leftLegScale,
            float rightLegScale,
            float leftLegBend,
            float rightLegBend,
            float cameraRollDeg,
            float cameraDip
    ) {
        public static final Limp ZERO = new Limp(0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        public boolean isFinite() {
            return Float.isFinite(bodyRoll)
                    && Float.isFinite(headDip)
                    && Float.isFinite(leftLegScale)
                    && Float.isFinite(rightLegScale)
                    && Float.isFinite(leftLegBend)
                    && Float.isFinite(rightLegBend)
                    && Float.isFinite(cameraRollDeg)
                    && Float.isFinite(cameraDip);
        }
    }

    private LimpMath() {
    }

    /**
     * Computes the hurt-leg bitmask matching {@code PainSounds}:
     * {@code 0} none, {@code 1} left, {@code 2} right, {@code 3} both.
     * Silenced to {@code 0} while on painkillers ({@code health.get("painless") > 0}).
     */
    public static int hurtLegMask(Health health) {
        if (health == null || health.get("painless") > 0.0) {
            return NONE;
        }
        boolean badLeft = health.broken(Part.LEFT_LEG) || health.destroyed(Part.LEFT_LEG) || health.lost(Part.LEFT_LEG) > 0.5;
        boolean badRight = health.broken(Part.RIGHT_LEG) || health.destroyed(Part.RIGHT_LEG) || health.lost(Part.RIGHT_LEG) > 0.5;
        return (badLeft ? LEFT : NONE) | (badRight ? RIGHT : NONE);
    }

    /**
     * Computes asymmetric limp offsets for a single walk-cycle sample.
     *
     * @param walkPhase walk animation phase in radians
     * @param speed     normalized horizontal movement speed in {@code [0, 1]}
     * @param badLeft   true when the left leg is fractured, destroyed, or badly hurt
     * @param badRight  true when the right leg is fractured, destroyed, or badly hurt
     */
    public static Limp sample(float walkPhase, float speed, boolean badLeft, boolean badRight) {
        if (!badLeft && !badRight) {
            return Limp.ZERO;
        }
        float s = clamp01(speed);
        if (s <= 0.0F) {
            return Limp.ZERO;
        }
        float phase = Float.isFinite(walkPhase) ? walkPhase : 0.0F;
        float wave = (float) Math.sin(phase);

        if (badLeft && badRight) {
            float dip = Math.abs(wave);
            float scale = 1.0F - 0.45F * s;
            float bend = 0.16F * s;
            return new Limp(
                    0.12F * s * wave,
                    1.4F * s * dip,
                    scale,
                    scale,
                    bend,
                    bend,
                    1.4F * s * wave,
                    0.038F * s * dip
            );
        }

        if (badLeft) {
            float load = Math.max(0.0F, wave);
            float lurch = load * load;
            return new Limp(
                    (0.09F + 0.14F * lurch) * s,
                    1.8F * s * lurch,
                    1.0F - 0.58F * s,
                    1.0F,
                    0.22F * s,
                    0.0F,
                    (0.9F + 1.6F * lurch) * s,
                    0.045F * s * lurch
            );
        }

        // badRight only: exact mirror of badLeft
        float load = Math.max(0.0F, -wave);
        float lurch = load * load;
        return new Limp(
                -(0.09F + 0.14F * lurch) * s,
                1.8F * s * lurch,
                1.0F,
                1.0F - 0.58F * s,
                0.0F,
                0.22F * s,
                -(0.9F + 1.6F * lurch) * s,
                0.045F * s * lurch
        );
    }

    private static float clamp01(float v) {
        if (!Float.isFinite(v)) {
            return 0.0F;
        }
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}
