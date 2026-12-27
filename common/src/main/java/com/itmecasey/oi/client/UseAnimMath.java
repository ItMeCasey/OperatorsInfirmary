package com.itmecasey.oi.client;

import java.util.Locale;

/**
 * Pure-Java classification and animation curve math for OperatorsInfirmary item use poses.
 * No Minecraft dependencies so it can be unit-tested directly.
 */
public final class UseAnimMath {
    private UseAnimMath() {
    }

    public enum Kind {
        EAT,
        DRINK,
        BANDAGE,
        SPLINT,
        PILLS,
        INJECT,
        SURGERY,
        MEDKIT
    }

    /** First-person pose transform: translations in blocks, rotations in degrees. */
    public record Pose(float tx, float ty, float tz, float rx, float ry, float rz) {
        public boolean isFinite() {
            return Float.isFinite(tx) && Float.isFinite(ty) && Float.isFinite(tz)
                    && Float.isFinite(rx) && Float.isFinite(ry) && Float.isFinite(rz);
        }
    }

    /**
     * Third-person arm pose in radians.
     * {@code xRot/yRot/zRot} drive the active arm; {@code other*} drive the opposite arm when {@code bothArms} is true.
     */
    public record ArmPose(float xRot, float yRot, float zRot, float otherXRot, float otherYRot, float otherZRot, boolean bothArms) {
        public boolean isFinite() {
            return Float.isFinite(xRot) && Float.isFinite(yRot) && Float.isFinite(zRot)
                    && Float.isFinite(otherXRot) && Float.isFinite(otherYRot) && Float.isFinite(otherZRot);
        }
    }

    /** Maps an {@code oi:} item key and its {@code ItemSpec.kind()} to an animation kind. */
    public static Kind classify(String itemKey, String specKind) {
        String key = itemKey == null ? "" : itemKey.toLowerCase(Locale.ROOT);
        String kind = specKind == null ? "" : specKind.toLowerCase(Locale.ROOT);
        return switch (kind) {
            case "food" -> Kind.EAT;
            case "drink" -> Kind.DRINK;
            case "surgery" -> Kind.SURGERY;
            case "splint" -> Kind.SPLINT;
            case "pen" -> Kind.INJECT;
            case "bandage" -> Kind.BANDAGE;
            case "medkit", "first_aid", "ifak" -> Kind.MEDKIT;
            case "painkiller" -> (key.equals("salve") || key.contains("balm") || key.contains("salve"))
                    ? Kind.MEDKIT
                    : Kind.PILLS;
            default -> classifyByName(key);
        };
    }

    private static Kind classifyByName(String key) {
        if (key.contains("bandage") || key.contains("gauze") || key.contains("tourniquet")) {
            return Kind.BANDAGE;
        }
        if (key.contains("splint")) {
            return Kind.SPLINT;
        }
        if (key.contains("pen") || key.contains("syringe") || key.contains("injector")) {
            return Kind.INJECT;
        }
        if (key.contains("surgery") || key.contains("cms") || key.contains("suture")) {
            return Kind.SURGERY;
        }
        if (key.contains("pill") || key.contains("tablet") || key.contains("painkiller")) {
            return Kind.PILLS;
        }
        if (key.contains("medkit") || key.contains("ifak") || key.contains("first_aid") || key.contains("salve") || key.contains("balm")) {
            return Kind.MEDKIT;
        }
        if (key.contains("water") || key.contains("juice") || key.contains("coffee") || key.contains("tea")
                || key.contains("soda") || key.contains("cola") || key.contains("drink") || key.contains("canteen")
                || key.contains("milk")) {
            return Kind.DRINK;
        }
        return Kind.MEDKIT;
    }

    /**
     * First-person forearm target defined by wrist/hand center {@code (hx, hy, hz)},
     * shoulder anchor {@code (sx, sy, sz)}, and forearm twist {@code rollDeg} (degrees).
     */
    public record ArmTarget(float hx, float hy, float hz, float sx, float sy, float sz, float rollDeg) {
        public boolean isFinite() {
            return Float.isFinite(hx) && Float.isFinite(hy) && Float.isFinite(hz)
                    && Float.isFinite(sx) && Float.isFinite(sy) && Float.isFinite(sz)
                    && Float.isFinite(rollDeg);
        }

        public boolean hasLength() {
            float dx = hx - sx;
            float dy = hy - sy;
            float dz = hz - sz;
            return dx * dx + dy * dy + dz * dz > 1.0e-6F;
        }
    }

    /** Returns {@code true} for medical animations that bring up the opposite support arm in first and third person. */
    public static boolean isTwoHanded(Kind kind) {
        if (kind == null) {
            return false;
        }
        return switch (kind) {
            case BANDAGE, SPLINT, SURGERY, MEDKIT -> true;
            case EAT, DRINK, PILLS, INJECT -> false;
        };
    }

    /** Smooth enter/exit envelope in {@code [0, 1]} so first-person items and arms never pop at {@code t=0} or {@code t=1}. */
    public static float useEnvelope(float progress) {
        float t = clamp01(progress);
        return smoothStep(0.0F, 0.14F, t) * (1.0F - smoothStep(0.88F, 1.0F, t));
    }

    /**
     * Computes the full first-person hand/item transform for an active use animation.
     *
     * @param kind      animation category
     * @param progress  use progress in {@code [0, 1]} (0 = just started, 1 = finishing)
     * @param rightSign {@code +1} for right hand, {@code -1} for left hand
     */
    public static Pose firstPerson(Kind kind, float progress, float rightSign) {
        Kind safeKind = kind == null ? Kind.MEDKIT : kind;
        float t = clamp01(progress);
        float s = rightSign < 0.0F ? -1.0F : 1.0F;
        // Vanilla rest position
        float baseX = 0.56F * s;
        float baseY = -0.52F;
        float baseZ = -0.72F;
        // Smooth overall enter/exit envelope so hands never pop at t=0 or t=1
        float env = useEnvelope(t);

        return switch (safeKind) {
            case EAT -> eat(baseX, baseY, baseZ, t, s, env);
            case DRINK -> drink(baseX, baseY, baseZ, t, s, env);
            case BANDAGE -> bandage(baseX, baseY, baseZ, t, s, env);
            case SPLINT -> splint(baseX, baseY, baseZ, t, s, env);
            case PILLS -> pills(baseX, baseY, baseZ, t, s, env);
            case INJECT -> inject(baseX, baseY, baseZ, t, s, env);
            case SURGERY -> surgery(baseX, baseY, baseZ, t, s, env);
            case MEDKIT -> medkit(baseX, baseY, baseZ, t, s, env);
        };
    }

    // Steady bite motions toward mouth
    private static Pose eat(float bx, float by, float bz, float t, float s, float env) {
        float bite = Math.abs(sin(t * 3.5F * PI));
        float lift = smoothStep(0.05F, 0.22F, t) * (1.0F - smoothStep(0.82F, 1.0F, t));
        float tx = bx - s * (0.28F * env + 0.04F * bite * lift);
        float ty = by + 0.18F * env - 0.065F * bite * lift;
        float tz = bz + 0.16F * env - 0.025F * bite * lift;
        float rx = -14.0F * env + 12.0F * bite * lift;
        float ry = s * (58.0F * env - 8.0F * bite * lift);
        float rz = s * (16.0F * env + 7.0F * bite * lift);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Tilt up & pour toward mouth, slight swallow bob
    private static Pose drink(float bx, float by, float bz, float t, float s, float env) {
        float pour = smoothStep(0.14F, 0.30F, t) * (1.0F - smoothStep(0.80F, 0.96F, t));
        float gulp = Math.max(0.0F, sin((t - 0.20F) * 5.0F * PI)) * pour;
        float tx = bx - s * (0.30F * env + 0.03F * pour);
        float ty = by + 0.26F * env + 0.07F * pour + 0.028F * gulp;
        float tz = bz + 0.18F * env + 0.06F * pour;
        float rx = 18.0F * env + 26.0F * pour - 6.0F * gulp;
        float ry = s * (64.0F * env + 8.0F * pour);
        float rz = s * (-20.0F * env - 12.0F * pour);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Rhythmic wrap arcs across lower forearm/view
    private static Pose bandage(float bx, float by, float bz, float t, float s, float env) {
        float phase = t * 3.0F * TWO_PI;
        float sweep = sin(phase);
        float depth = cos(phase);
        float tx = bx - s * (0.42F * env + 0.18F * sweep * env);
        float ty = by + 0.06F * env + 0.07F * Math.abs(depth) * env - 0.03F * sweep * env;
        float tz = bz + 0.12F * env + 0.06F * depth * env;
        float rx = -22.0F * env + 14.0F * depth * env;
        float ry = s * (42.0F * env + 28.0F * sweep * env);
        float rz = s * (-30.0F * env - 24.0F * sweep * env);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Firm brace & strap press
    private static Pose splint(float bx, float by, float bz, float t, float s, float env) {
        float press1 = pulse(t, 0.30F, 0.50F);
        float press2 = pulse(t, 0.58F, 0.80F);
        float press = press1 + press2;
        float brace = smoothStep(0.10F, 0.25F, t) * (1.0F - smoothStep(0.84F, 0.98F, t));
        float tx = bx - s * (0.34F * env + 0.08F * press);
        float ty = by - 0.04F * env - 0.08F * brace + 0.04F * press;
        float tz = bz + 0.08F * env - 0.07F * press;
        float rx = -34.0F * env - 12.0F * press;
        float ry = s * (36.0F * env + 14.0F * press);
        float rz = s * (-18.0F * env + 10.0F * (press2 - press1));
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Quick cap pop, raise to mouth, head/hand nod
    private static Pose pills(float bx, float by, float bz, float t, float s, float env) {
        float pop = pulse(t, 0.06F, 0.24F);
        float raise = smoothStep(0.24F, 0.42F, t) * (1.0F - smoothStep(0.76F, 0.94F, t));
        float tip = pulse(t, 0.42F, 0.64F);
        float nod = pulse(t, 0.64F, 0.82F);
        float tx = bx - s * (0.24F * env + 0.14F * raise);
        float ty = by + 0.10F * env + 0.07F * pop + 0.18F * raise - 0.05F * nod;
        float tz = bz + 0.14F * env + 0.08F * raise;
        float rx = -8.0F * pop + 28.0F * tip - 16.0F * nod;
        float ry = s * (48.0F * env + 14.0F * raise);
        float rz = s * (14.0F * pop - 28.0F * tip);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Raise pen, crisp downward jab, steady hold while plunger depresses, slight recoil
    private static Pose inject(float bx, float by, float bz, float t, float s, float env) {
        float raise = smoothStep(0.04F, 0.22F, t) * (1.0F - smoothStep(0.84F, 1.0F, t));
        float cock = pulse(t, 0.20F, 0.34F);
        float jab = smoothStep(0.32F, 0.41F, t) * (1.0F - smoothStep(0.76F, 0.88F, t));
        float holdWindow = smoothStep(0.42F, 0.46F, t) * (1.0F - smoothStep(0.72F, 0.78F, t));
        float tremor = sin(t * 26.0F * PI) * 0.008F * holdWindow;
        float recoil = pulse(t, 0.78F, 0.92F);

        float tx = bx - s * (0.28F * raise + 0.07F * jab - 0.04F * recoil);
        float ty = by + 0.18F * raise + 0.10F * cock - 0.22F * jab + 0.09F * recoil + tremor;
        float tz = bz + 0.14F * raise - 0.12F * jab + 0.06F * recoil;
        float rx = -55.0F * raise - 16.0F * cock - 24.0F * jab + 18.0F * recoil;
        float ry = s * (28.0F * raise + 10.0F * jab);
        float rz = s * (-14.0F * raise + 8.0F * cock - 10.0F * jab);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Methodical open, deliberate suture sweeps
    private static Pose surgery(float bx, float by, float bz, float t, float s, float env) {
        float open = smoothStep(0.04F, 0.18F, t) * (1.0F - smoothStep(0.86F, 0.98F, t));
        float sweepPhase = clamp01((t - 0.18F) / 0.68F) * 3.0F * TWO_PI;
        float sweepX = sin(sweepPhase) * open;
        float stitchDip = Math.max(0.0F, sin(sweepPhase * 0.5F)) * open;
        float tx = bx - s * (0.36F * env + 0.12F * sweepX);
        float ty = by + 0.02F * env - 0.06F * stitchDip;
        float tz = bz + 0.10F * env - 0.05F * Math.abs(sweepX);
        float rx = -28.0F * env - 10.0F * stitchDip;
        float ry = s * (32.0F * env + 22.0F * sweepX);
        float rz = s * (-12.0F * env - 16.0F * sweepX);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    // Steady open & press cycle
    private static Pose medkit(float bx, float by, float bz, float t, float s, float env) {
        float open = smoothStep(0.08F, 0.24F, t) * (1.0F - smoothStep(0.82F, 0.98F, t));
        float press = (pulse(t, 0.28F, 0.52F) + pulse(t, 0.56F, 0.80F));
        float tx = bx - s * (0.34F * env + 0.05F * press);
        float ty = by + 0.08F * env - 0.05F * press;
        float tz = bz + 0.14F * env - 0.08F * press;
        float rx = -18.0F * open - 12.0F * press;
        float ry = s * (46.0F * env + 10.0F * press);
        float rz = s * (-8.0F * open + 6.0F * press);
        return new Pose(tx, ty, tz, rx, ry, rz);
    }

    /**
     * Computes the primary (item-holding) arm segment in <em>item-local space</em>
     * (after applying {@link #firstPerson(Kind, float, float)}).
     */
    public static ArmTarget firstPersonPrimaryArm(Kind kind, float progress, float rightSign) {
        Kind safeKind = kind == null ? Kind.MEDKIT : kind;
        float t = clamp01(progress);
        float s = rightSign < 0.0F ? -1.0F : 1.0F;
        float env = useEnvelope(t);
        return switch (safeKind) {
            case EAT -> new ArmTarget(0.01F * s, -0.05F, 0.04F, 0.38F * s, -0.52F, 0.50F, -10.0F * s);
            case DRINK -> new ArmTarget(0.02F * s, -0.06F, 0.05F, 0.40F * s, -0.54F, 0.48F, -15.0F * s);
            case PILLS -> new ArmTarget(0.01F * s, -0.05F, 0.03F, 0.36F * s, -0.50F, 0.52F, -8.0F * s);
            case INJECT -> new ArmTarget(0.01F * s, -0.04F, 0.04F, 0.42F * s, -0.48F, 0.52F, 12.0F * s * env);
            case BANDAGE -> {
                float sway = sin(t * 3.0F * TWO_PI) * 0.04F * env;
                yield new ArmTarget(0.03F * s, -0.05F, 0.04F, (0.50F + sway) * s, -0.48F, 0.42F, (-18.0F - 6.0F * sway) * s);
            }
            case SPLINT -> new ArmTarget(0.03F * s, -0.05F, 0.05F, 0.52F * s, -0.50F, 0.42F, -12.0F * s);
            case SURGERY -> new ArmTarget(0.02F * s, -0.05F, 0.04F, 0.50F * s, -0.48F, 0.44F, -14.0F * s);
            case MEDKIT -> new ArmTarget(0.03F * s, -0.06F, 0.05F, 0.50F * s, -0.50F, 0.44F, -10.0F * s);
        };
    }

    /**
     * Computes the opposite (support/target) forearm in <em>camera space</em> for two-handed medical animations.
     * Enters and exits cleanly from below the view using {@link #useEnvelope(float)}.
     *
     * @param kind      animation category
     * @param progress  use progress in {@code [0, 1]}
     * @param rightSign {@code +1} if the primary (using) arm is right, {@code -1} if left
     */
    public static ArmTarget firstPersonSupportArm(Kind kind, float progress, float rightSign) {
        Kind safeKind = kind == null ? Kind.MEDKIT : kind;
        float t = clamp01(progress);
        float s = rightSign < 0.0F ? -1.0F : 1.0F;
        float env = useEnvelope(t);

        // Rest position tucked cleanly below the bottom-outer edge of the viewport
        float rhx = -0.36F * s;
        float rhy = -1.06F;
        float rhz = -0.48F;
        float rsx = -0.72F * s;
        float rsy = -1.24F;
        float rsz = -0.22F;
        float rRoll = -10.0F * s;

        if (!isTwoHanded(safeKind) || env <= 0.0F) {
            return new ArmTarget(rhx, rhy, rhz, rsx, rsy, rsz, rRoll);
        }

        float hx;
        float hy;
        float hz;
        float sx = -0.64F * s;
        float sy;
        float sz = -0.34F;
        float roll;

        switch (safeKind) {
            case BANDAGE -> {
                float phase = t * 3.0F * TWO_PI;
                hx = (0.08F - 0.02F * sin(phase)) * s;
                hy = -0.40F + 0.015F * cos(phase);
                hz = -0.60F;
                sy = -0.64F;
                roll = -25.0F * s;
            }
            case SPLINT -> {
                float press = pulse(t, 0.30F, 0.50F) + pulse(t, 0.58F, 0.80F);
                hx = 0.06F * s;
                hy = -0.44F - 0.03F * press;
                hz = -0.62F;
                sy = -0.66F;
                roll = -18.0F * s;
            }
            case SURGERY -> {
                float open = smoothStep(0.04F, 0.18F, t) * (1.0F - smoothStep(0.86F, 0.98F, t));
                float sweepPhase = clamp01((t - 0.18F) / 0.68F) * 3.0F * TWO_PI;
                float stitchDip = Math.max(0.0F, sin(sweepPhase * 0.5F)) * open;
                hx = 0.06F * s;
                hy = -0.44F - 0.018F * stitchDip;
                hz = -0.61F;
                sy = -0.66F;
                roll = -22.0F * s;
            }
            default -> { // MEDKIT
                float press = pulse(t, 0.28F, 0.52F) + pulse(t, 0.56F, 0.80F);
                hx = 0.04F * s;
                hy = -0.42F - 0.02F * press;
                hz = -0.62F;
                sy = -0.66F;
                roll = -20.0F * s;
            }
        }

        return new ArmTarget(
                lerp(rhx, hx, env),
                lerp(rhy, hy, env),
                lerp(rhz, hz, env),
                lerp(rsx, sx, env),
                lerp(rsy, sy, env),
                lerp(rsz, sz, env),
                lerp(rRoll, roll, env)
        );
    }

    /**
     * Computes third-person arm rotations (radians) for a humanoid using an item.
     *
     * @param kind       animation category
     * @param ticksUsing ticks elapsed since use started (continuous, includes partial tick)
     * @param rightSign  {@code +1} for right arm, {@code -1} for left arm
     */
    public static ArmPose thirdPerson(Kind kind, float ticksUsing, float rightSign) {
        Kind safeKind = kind == null ? Kind.MEDKIT : kind;
        float u = Float.isFinite(ticksUsing) && ticksUsing > 0.0F ? ticksUsing : 0.0F;
        float s = rightSign < 0.0F ? -1.0F : 1.0F;
        float ramp = clamp01(u / 6.0F);

        return switch (safeKind) {
            case EAT -> {
                float bob = Math.abs(sin(u * 0.55F)) * 0.14F * ramp;
                yield new ArmPose(-1.45F * ramp - bob, -0.45F * s * ramp, 0.10F * s * ramp, 0.0F, 0.0F, 0.0F, false);
            }
            case DRINK -> {
                float gulp = Math.max(0.0F, sin(u * 0.42F)) * 0.10F * ramp;
                yield new ArmPose(-1.78F * ramp - gulp, -0.35F * s * ramp, 0.18F * s * ramp, 0.0F, 0.0F, 0.0F, false);
            }
            case BANDAGE -> {
                float wrap = sin(u * 0.45F) * 0.28F * ramp;
                float cross = cos(u * 0.45F) * 0.16F * ramp;
                yield new ArmPose(
                        -1.15F * ramp + cross, -0.68F * s * ramp + wrap * s, 0.18F * s * ramp,
                        -1.05F * ramp, 0.62F * s * ramp, -0.15F * s * ramp, true);
            }
            case SPLINT -> {
                float press = Math.max(0.0F, sin(u * 0.25F)) * 0.18F * ramp;
                yield new ArmPose(
                        -0.95F * ramp - press, -0.50F * s * ramp, 0.08F * s * ramp,
                        -0.92F * ramp - press, 0.52F * s * ramp, -0.08F * s * ramp, true);
            }
            case PILLS -> {
                float flick = Math.max(0.0F, sin(u * 0.50F)) * 0.18F * ramp;
                yield new ArmPose(-1.58F * ramp - flick, -0.40F * s * ramp, 0.14F * s * ramp, 0.0F, 0.0F, 0.0F, false);
            }
            case INJECT -> {
                float p = clamp01(u / 30.0F);
                float raise = smoothStep(0.0F, 0.25F, p);
                float jab = smoothStep(0.28F, 0.42F, p) * (1.0F - smoothStep(0.80F, 0.96F, p));
                yield new ArmPose(-1.30F * raise + 0.42F * jab, -0.55F * s * raise, 0.22F * s * raise - 0.14F * s * jab, 0.0F, 0.0F, 0.0F, false);
            }
            case SURGERY -> {
                float sweep = sin(u * 0.22F) * 0.20F * ramp;
                yield new ArmPose(
                        -1.08F * ramp, -0.55F * s * ramp + sweep * s, 0.10F * s * ramp,
                        -1.12F * ramp, 0.55F * s * ramp - sweep * 0.5F * s, -0.10F * s * ramp, true);
            }
            case MEDKIT -> {
                float press = Math.max(0.0F, sin(u * 0.28F)) * 0.16F * ramp;
                yield new ArmPose(
                        -1.18F * ramp - press, -0.58F * s * ramp, 0.12F * s * ramp,
                        -1.14F * ramp - press, 0.56F * s * ramp, -0.12F * s * ramp, true);
            }
        };
    }

    private static final float PI = (float) Math.PI;
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private static float clamp01(float v) {
        if (!Float.isFinite(v)) {
            return 0.0F;
        }
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }

    private static float smoothStep(float edge0, float edge1, float x) {
        if (edge1 <= edge0) {
            return x >= edge1 ? 1.0F : 0.0F;
        }
        float t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float pulse(float x, float start, float end) {
        if (x <= start || x >= end || end <= start) {
            return 0.0F;
        }
        float u = (x - start) / (end - start);
        return sin(u * PI);
    }

    private static float sin(float rad) {
        return (float) Math.sin(rad);
    }

    private static float cos(float rad) {
        return (float) Math.cos(rad);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
