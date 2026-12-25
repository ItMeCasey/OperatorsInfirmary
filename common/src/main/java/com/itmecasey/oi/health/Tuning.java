package com.itmecasey.oi.health;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

/** Every number and switch of the rules, with its default. The mod points each at its setting. */
public final class Tuning {
    public static DoubleSupplier headHealth = () -> 0.35;
    public static DoubleSupplier chestHealth = () -> 0.85;
    public static DoubleSupplier stomachHealth = () -> 0.7;
    public static DoubleSupplier armHealth = () -> 0.6;
    public static DoubleSupplier legHealth = () -> 0.65;
    public static DoubleSupplier fallFractureMinDamage = () -> 4.0;
    public static DoubleSupplier fallFractureChance = () -> 0.15;
    public static DoubleSupplier bleedMinDamage = () -> 2.0;
    public static DoubleSupplier bleedChance = () -> 0.08;
    public static DoubleSupplier bleedChanceLimit = () -> 0.6;
    public static DoubleSupplier heavyBleedMinDamage = () -> 6.0;
    public static DoubleSupplier heavyBleedChance = () -> 0.05;
    public static DoubleSupplier heavyBleedChanceLimit = () -> 0.4;
    public static DoubleSupplier fractureMinDamage = () -> 8.0;
    public static DoubleSupplier fractureChance = () -> 0.25;
    public static DoubleSupplier lightBleedSeconds = () -> 60.0;
    public static DoubleSupplier lightBleedIntervalSeconds = () -> 6.0;
    public static DoubleSupplier heavyBleedIntervalSeconds = () -> 3.0;
    public static DoubleSupplier bleedDamage = () -> 1.0;
    public static DoubleSupplier heavyBleedHydrationPerMinute = () -> 6.0;
    public static DoubleSupplier brokenLegSlow = () -> 0.4;
    public static DoubleSupplier splintedSlow = () -> 0.15;
    public static DoubleSupplier hurtArmUseTime = () -> 1.5;
    public static DoubleSupplier painUseTime = () -> 1.25;
    public static DoubleSupplier painSway = () -> 1.4;
    public static DoubleSupplier hurtArmSway = () -> 2.0;
    public static DoubleSupplier energyPerMinute = () -> 1.2;
    public static DoubleSupplier hydrationPerMinute = () -> 1.8;
    public static DoubleSupplier sprintDrain = () -> 2.0;
    public static DoubleSupplier destroyedStomachDrain = () -> 3.0;
    public static DoubleSupplier starveIntervalSeconds = () -> 10.0;
    public static DoubleSupplier dehydrateIntervalSeconds = () -> 8.0;
    public static DoubleSupplier starveDamage = () -> 1.0;
    public static DoubleSupplier otherFoodEnergy = () -> 1.0;
    public static DoubleSupplier otherFoodHydration = () -> 1.0;
    public static DoubleSupplier healingAmount = () -> 1.0;
    public static DoubleSupplier healingDuration = () -> 1.0;
    public static DoubleSupplier useTime = () -> 1.0;
    public static DoubleSupplier painkillerDuration = () -> 1.0;
    public static DoubleSupplier effectDuration = () -> 1.0;
    public static DoubleSupplier afterEffectStrength = () -> 1.0;
    public static DoubleSupplier itemEnergy = () -> 1.0;
    public static DoubleSupplier itemHydration = () -> 1.0;
    public static DoubleSupplier naturalHealIntervalSeconds = () -> 4.0;
    public static DoubleSupplier naturalHealAmount = () -> 1.0;
    public static DoubleSupplier naturalHealFoodLevel = () -> 18.0;
    public static DoubleSupplier naturalHealExhaustion = () -> 6.0;
    public static DoubleSupplier hurtEnemySway = () -> 2.0;
    public static DoubleSupplier hurtEnemyShake = () -> 0.3;

    public static BooleanSupplier bleeding = () -> true;
    public static BooleanSupplier fractures = () -> true;
    public static BooleanSupplier pain = () -> true;
    public static BooleanSupplier brokenLegStopsSprint = () -> true;
    public static BooleanSupplier naturalHealing = () -> true;
    public static BooleanSupplier regenerationHealsLimbs = () -> true;
    public static BooleanSupplier itemsInChests = () -> true;
    public static BooleanSupplier noChestItemsInRaidWorlds = () -> true;
    public static BooleanSupplier noMedicineCraftingInRaidWorlds = () -> true;
    public static BooleanSupplier skills = () -> true;
    public static BooleanSupplier statistics = () -> true;
    public static BooleanSupplier armoryHitZones = () -> true;
    public static BooleanSupplier armoryStamina = () -> true;

    private Tuning() {
    }

    static int ticks(DoubleSupplier seconds) {
        return (int) Math.max(1, Math.round(seconds.getAsDouble() * 20));
    }
}
