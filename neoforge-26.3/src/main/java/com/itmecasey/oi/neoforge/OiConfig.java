package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import com.itmecasey.oi.ModInfo;
import java.util.function.Supplier;

public final class OiConfig {
    public static Supplier<Boolean> limbs = () -> true;
    public static Supplier<Boolean> injuries = () -> true;
    public static Supplier<Boolean> needs = () -> true;
    public static Supplier<Double> chance = () -> 1.0;
    public static Supplier<Double> drain = () -> 1.0;
    public static Supplier<Boolean> mobs = () -> true;
    public static Supplier<Boolean> loot = () -> true;

    private OiConfig() {
    }

    static void register() {
        BarelyCoreConfigs.Builder b = BarelyCoreConfigs.builder(ModInfo.ID, BarelyCoreConfigs.Side.SYNCED, "oi-common.toml");
        limbs = b.comment("Health is split over seven body parts instead of hearts.").define("limbHealth", true);
        injuries = b.comment("Hits and falls can cause bleeding and fractures.").define("injuries", true);
        needs = b.comment("Players use energy and hydration.").define("energyAndHydration", true);
        chance = b.comment("Chance of injuries, as a factor.").define("injuryChance", 1.0, 0.0, 10.0);
        drain = b.comment("How fast energy and hydration run out, as a factor.").define("drainRate", 1.0, 0.0, 10.0);
        mobs = b.comment("Enemies listed in the oi:has_limbs tag have body parts too.").define("enemyLimbs", true);
        loot = b.comment("Medicine and food are found in chests.").define("chestLoot", true);
        b.register();
    }
}
