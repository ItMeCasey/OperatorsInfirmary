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
        boolean breaks = Tuning.fractures.getAsBoolean();
        boolean bleeds = Tuning.bleeding.getAsBoolean();
        if (cause == Cause.FALL) {
            double least = Tuning.fallFractureMinDamage.getAsDouble();
            if (breaks && damage >= least && random.getAsDouble() < Tuning.fallFractureChance.getAsDouble() * (damage - least + 1) * factor) {
                health.fracture(part);
            }
            return;
        }
        if (bleeds && cause == Cause.HIT && damage >= Tuning.bleedMinDamage.getAsDouble()
                && random.getAsDouble() < Math.min(Tuning.bleedChanceLimit.getAsDouble(), Tuning.bleedChance.getAsDouble() * damage) * factor) {
            health.bleed(part, Health.LIGHT);
        }
        double heavy = Tuning.heavyBleedMinDamage.getAsDouble();
        if (bleeds && damage >= heavy
                && random.getAsDouble() < Math.min(Tuning.heavyBleedChanceLimit.getAsDouble(), Tuning.heavyBleedChance.getAsDouble() * (damage - heavy + 1)) * factor) {
            health.bleed(part, Health.HEAVY);
        }
        if (breaks && damage >= Tuning.fractureMinDamage.getAsDouble() && random.getAsDouble() < Tuning.fractureChance.getAsDouble() * factor) {
            health.fracture(part);
        }
    }
}
