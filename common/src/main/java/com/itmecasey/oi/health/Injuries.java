package com.itmecasey.oi.health;

import java.util.function.DoubleSupplier;

/** Where a hit lands and what it leaves behind. */
public final class Injuries {
    public enum Cause {
        FALL, HIT, EXPLOSION
    }

    private Injuries() {
    }

    /** Where a projectile lands, from how far up the body it struck (0 the feet, 1 the top). */
    public static Part byHeight(double up, DoubleSupplier random) {
        boolean left = random.getAsDouble() < .5;
        if (up > .82) {
            return Part.HEAD;
        }
        if (up > .60) {
            return random.getAsDouble() < .3 ? left ? Part.LEFT_ARM : Part.RIGHT_ARM : Part.CHEST;
        }
        if (up > .45) {
            return Part.STOMACH;
        }
        return left ? Part.LEFT_LEG : Part.RIGHT_LEG;
    }

    /** Where a blow lands. Small attackers reach the legs. */
    public static Part melee(boolean low, DoubleSupplier random) {
        double r = random.getAsDouble();
        boolean left = random.getAsDouble() < .5;
        if (low) {
            return left ? Part.LEFT_LEG : Part.RIGHT_LEG;
        }
        if (r < .35) {
            return Part.CHEST;
        }
        if (r < .60) {
            return left ? Part.LEFT_ARM : Part.RIGHT_ARM;
        }
        if (r < .80) {
            return left ? Part.LEFT_LEG : Part.RIGHT_LEG;
        }
        return r < .95 ? Part.STOMACH : Part.HEAD;
    }

    /** Rolls the injuries of a hit of {@code damage} half hearts on a part. {@code factor} scales every chance. */
    public static void roll(Health health, Cause cause, Part part, double damage, double factor, DoubleSupplier random) {
        if (cause == Cause.FALL) {
            if (damage >= 4 && random.getAsDouble() < .15 * (damage - 3) * factor) {
                health.fracture(part);
            }
            return;
        }
        if (cause == Cause.HIT && damage >= 2 && random.getAsDouble() < Math.min(.6, .08 * damage) * factor) {
            health.bleed(part, Health.LIGHT);
        }
        if (damage >= 6 && random.getAsDouble() < Math.min(.4, .05 * (damage - 5)) * factor) {
            health.bleed(part, Health.HEAVY);
        }
        if (damage >= 8 && random.getAsDouble() < .25 * factor) {
            health.fracture(part);
        }
    }
}
