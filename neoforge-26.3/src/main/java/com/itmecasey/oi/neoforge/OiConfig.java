package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Tuning;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

public final class OiConfig {
    public static Supplier<Boolean> limbs = () -> true;
    public static Supplier<Boolean> injuries = () -> true;
    public static Supplier<Boolean> needs = () -> true;
    public static Supplier<Double> chance = () -> 1.0;
    public static Supplier<Double> drain = () -> 1.0;
    public static Supplier<Boolean> mobs = () -> true;
    public static Supplier<Boolean> painSounds = () -> true;
    public static Supplier<Double> painSoundVolume = () -> 1.0;
    // the player's own screen
    public static Supplier<Double> heartbeatVolume = () -> 1.0;
    public static Supplier<Double> colorDrain = () -> 1.0;
    public static Supplier<Double> darkEdges = () -> 1.0;
    public static Supplier<Double> headBlur = () -> 1.0;
    public static Supplier<Double> painBlur = () -> 1.0;
    public static Supplier<Double> painShake = () -> 1.0;
    public static Supplier<Double> lowHealthAt = () -> 0.5;
    public static Supplier<Boolean> hudShow = () -> true;
    public static Supplier<Boolean> hudFigure = () -> true;
    public static Supplier<Boolean> energyAndHydrationNumbers = () -> true;
    public static Supplier<Boolean> effectIcons = () -> true;
    public static Supplier<Boolean> hideFigureWhenUnhurt = () -> false;
    public static Supplier<Boolean> hideHearts = () -> true;
    public static Supplier<Boolean> healthTabOnInventory = () -> true;
    public static Supplier<Boolean> healthTabOnArmory = () -> true;
    public static Supplier<Boolean> itemDetailsInTooltips = () -> true;
    public static Supplier<Integer> hudX = () -> 10;
    public static Supplier<Integer> hudY = () -> 11;
    public static Supplier<Integer> lowWarning = () -> 25;
    public static Supplier<Double> hudScale = () -> 1.0;

    private OiConfig() {
    }

    static void register() {
        BarelyCoreConfigs.Builder b = BarelyCoreConfigs.builder(ModInfo.ID, BarelyCoreConfigs.Side.SYNCED, "oi-common.toml");
        b.push("body");
        limbs = b.comment("Health is split over seven body parts instead of hearts.").define("limbHealth", true);
        mobs = b.comment("Enemies listed in the oi:has_limbs tag have body parts too.").define("enemyLimbs", true);
        Tuning.headHealth = number(b, "headHealth", 0.35, 0.05, 3.0, "Head health as a share of maximum health.");
        Tuning.chestHealth = number(b, "chestHealth", 0.85, 0.05, 3.0, "Chest health as a share of maximum health.");
        Tuning.stomachHealth = number(b, "stomachHealth", 0.7, 0.05, 3.0, "Stomach health as a share of maximum health.");
        Tuning.armHealth = number(b, "armHealth", 0.6, 0.05, 3.0, "Health of each arm as a share of maximum health.");
        Tuning.legHealth = number(b, "legHealth", 0.65, 0.05, 3.0, "Health of each leg as a share of maximum health.");
        b.pop();
        b.push("injuries");
        injuries = b.comment("Hits and falls can cause bleeding and fractures.").define("injuries", true);
        chance = b.comment("Chance of injuries, as a factor.").define("injuryChance", 1.0, 0.0, 10.0);
        Tuning.bleeding = flag(b, "bleeding", "Hits can cause bleeding.");
        Tuning.fractures = flag(b, "fractures", "Hits and falls can break limbs.");
        Tuning.fallFractureMinDamage = number(b, "fallFractureMinDamage", 4.0, 0.0, 100.0, "Least fall damage that can break a leg, in half hearts.");
        Tuning.fallFractureChance = number(b, "fallFractureChance", 0.15, 0.0, 1.0, "Fracture chance for each half heart above the fall minimum, less one.");
        Tuning.bleedMinDamage = number(b, "bleedMinDamage", 2.0, 0.0, 100.0, "Least hit damage that can cause light bleeding.");
        Tuning.bleedChance = number(b, "bleedChance", 0.08, 0.0, 1.0, "Light bleeding chance for each half heart of damage.");
        Tuning.bleedChanceLimit = number(b, "bleedChanceLimit", 0.6, 0.0, 1.0, "Highest light bleeding chance.");
        Tuning.heavyBleedMinDamage = number(b, "heavyBleedMinDamage", 6.0, 0.0, 100.0, "Least damage that can cause heavy bleeding.");
        Tuning.heavyBleedChance = number(b, "heavyBleedChance", 0.05, 0.0, 1.0, "Heavy bleeding chance for each half heart above the minimum, plus one.");
        Tuning.heavyBleedChanceLimit = number(b, "heavyBleedChanceLimit", 0.4, 0.0, 1.0, "Highest heavy bleeding chance.");
        Tuning.fractureMinDamage = number(b, "fractureMinDamage", 8.0, 0.0, 100.0, "Least damage from a hit or explosion that can break a limb.");
        Tuning.fractureChance = number(b, "fractureChance", 0.25, 0.0, 1.0, "Fracture chance of a hit that reaches the minimum.");
        Tuning.lightBleedSeconds = number(b, "lightBleedSeconds", 60.0, 1.0, 3600.0, "How long light bleeding lasts.");
        Tuning.lightBleedIntervalSeconds = number(b, "lightBleedIntervalSeconds", 6.0, 0.5, 600.0, "Seconds between damage from light bleeding.");
        Tuning.heavyBleedIntervalSeconds = number(b, "heavyBleedIntervalSeconds", 3.0, 0.5, 600.0, "Seconds between damage from heavy bleeding.");
        Tuning.bleedDamage = number(b, "bleedDamage", 1.0, 0.0, 20.0, "Damage of each bleeding tick, in half hearts.");
        Tuning.heavyBleedHydrationPerMinute = number(b, "heavyBleedHydrationPerMinute", 6.0, 0.0, 100.0, "Hydration lost each minute to heavy bleeding.");
        b.pop();
        b.push("effects");
        Tuning.pain = flag(b, "pain", "Injuries cause pain.");
        Tuning.brokenLegStopsSprint = flag(b, "brokenLegStopsSprint", "A broken or destroyed leg stops sprinting.");
        Tuning.brokenLegSlow = number(b, "brokenLegSlow", 0.4, 0.0, 0.9, "Share of walking speed lost to a broken or destroyed leg.");
        Tuning.splintedSlow = number(b, "splintedSlow", 0.15, 0.0, 0.9, "Share of walking speed lost while a splinted leg settles.");
        Tuning.hurtArmUseTime = number(b, "hurtArmUseTime", 1.5, 1.0, 5.0, "Use time factor with a broken or destroyed arm.");
        Tuning.painUseTime = number(b, "painUseTime", 1.25, 1.0, 5.0, "Use time factor while in pain.");
        Tuning.painSway = number(b, "painSway", 1.4, 1.0, 10.0, "Aim sway factor while in pain.");
        Tuning.hurtArmSway = number(b, "hurtArmSway", 2.0, 1.0, 10.0, "Aim sway factor with a broken or destroyed arm.");
        b.pop();
        b.push("needs");
        needs = b.comment("Players use energy and hydration.").define("energyAndHydration", true);
        drain = b.comment("How fast energy and hydration run out, as a factor.").define("drainRate", 1.0, 0.0, 10.0);
        Tuning.energyPerMinute = number(b, "energyPerMinute", 1.2, 0.0, 100.0, "Energy used each minute.");
        Tuning.hydrationPerMinute = number(b, "hydrationPerMinute", 1.8, 0.0, 100.0, "Hydration used each minute.");
        Tuning.sprintDrain = number(b, "sprintDrain", 2.0, 0.0, 20.0, "Drain factor while sprinting.");
        Tuning.destroyedStomachDrain = number(b, "destroyedStomachDrain", 3.0, 0.0, 20.0, "Drain factor with a destroyed stomach.");
        Tuning.starveIntervalSeconds = number(b, "starveIntervalSeconds", 10.0, 0.5, 600.0, "Seconds between damage with no energy.");
        Tuning.dehydrateIntervalSeconds = number(b, "dehydrateIntervalSeconds", 8.0, 0.5, 600.0, "Seconds between damage with no hydration.");
        Tuning.starveDamage = number(b, "starveDamage", 1.0, 0.0, 20.0, "Damage of each of those, in half hearts.");
        Tuning.otherFoodEnergy = number(b, "otherFoodEnergy", 1.0, 0.0, 10.0, "Energy factor for food from other mods and the game.");
        Tuning.otherFoodHydration = number(b, "otherFoodHydration", 1.0, 0.0, 10.0, "Hydration factor for food from other mods and the game.");
        b.pop();
        b.push("medicine");
        Tuning.healingAmount = number(b, "healingAmount", 1.0, 0.0, 10.0, "Factor on what items heal.");
        Tuning.healingDuration = number(b, "healingDuration", 1.0, 0.05, 10.0, "Factor on how long items take to heal.");
        Tuning.useTime = number(b, "useTime", 1.0, 0.05, 10.0, "Factor on how long items take to use.");
        Tuning.painkillerDuration = number(b, "painkillerDuration", 1.0, 0.0, 10.0, "Factor on how long painkillers work.");
        Tuning.effectDuration = number(b, "effectDuration", 1.0, 0.0, 10.0, "Factor on how long pen and drink effects last.");
        Tuning.afterEffectStrength = number(b, "afterEffectStrength", 1.0, 0.0, 10.0, "Factor on what after effects take away.");
        Tuning.itemEnergy = number(b, "itemEnergy", 1.0, 0.0, 10.0, "Factor on the energy items give or take.");
        Tuning.itemHydration = number(b, "itemHydration", 1.0, 0.0, 10.0, "Factor on the hydration items give or take.");
        b.pop();
        b.push("healing");
        Tuning.naturalHealing = flag(b, "naturalHealing", "Limbs heal slowly while well fed.");
        Tuning.regenerationHealsLimbs = flag(b, "regenerationHealsLimbs", "The Regeneration effect heals limbs.");
        Tuning.naturalHealIntervalSeconds = number(b, "naturalHealIntervalSeconds", 4.0, 0.5, 600.0, "Seconds between natural healing.");
        Tuning.naturalHealAmount = number(b, "naturalHealAmount", 1.0, 0.0, 20.0, "Half hearts of each natural or Regeneration heal.");
        Tuning.naturalHealFoodLevel = number(b, "naturalHealFoodLevel", 18.0, 0.0, 20.0, "Least food level for natural healing.");
        Tuning.naturalHealExhaustion = number(b, "naturalHealExhaustion", 6.0, 0.0, 40.0, "Exhaustion each natural heal costs.");
        b.pop();
        b.push("loot");
        Tuning.itemsInChests = flag(b, "itemsInChests", "Vanilla chests hold the mod's items.");
        b.pop();
        b.push("raid");
        Tuning.noChestItemsInRaidWorlds = flag(b, "noChestItemsInRaidWorlds", "Raid worlds keep the items out of vanilla chests.");
        Tuning.noMedicineCraftingInRaidWorlds = flag(b, "noMedicineCraftingInRaidWorlds", "Medicine cannot be crafted in Raid worlds.");
        b.pop();
        b.push("theater");
        Tuning.skills = flag(b, "skills", "Theater's Surgery and Pharmacy skills apply.");
        Tuning.statistics = flag(b, "statistics", "Medicine used and injuries treated are counted.");
        b.pop();
        b.push("armory");
        Tuning.armoryHitZones = flag(b, "armoryHitZones", "Armory's bullets land where they hit.");
        Tuning.armoryStamina = flag(b, "armoryStamina", "Injuries, pens and drinks change Armory's stamina and sway.");
        Tuning.hurtEnemySway = number(b, "hurtEnemySway", 2.0, 1.0, 10.0, "Aim sway of an enemy with a hurt arm.");
        Tuning.hurtEnemyShake = number(b, "hurtEnemyShake", 0.3, 0.0, 1.0, "Aim shake of an enemy with a hurt arm.");
        b.pop();
        b.push("sounds");
        painSounds = b.comment("Hurt players are heard: grunts, groans, wincing and ragged breathing.").define("painSounds", true);
        painSoundVolume = b.comment("Loudness of those.").define("painSoundVolume", 1.0, 0.0, 2.0);
        b.pop();
        b.register();
        BarelyCoreConfigs.Builder c = BarelyCoreConfigs.builder(ModInfo.ID, BarelyCoreConfigs.Side.CLIENT, "oi-client.toml");
        c.push("hud");
        hudShow = c.comment("Show the health display.").define("show", true);
        hudFigure = c.comment("Show the body figure.").define("figure", true);
        energyAndHydrationNumbers = c.comment("Show energy and hydration.").define("energyAndHydrationNumbers", true);
        effectIcons = c.comment("Show running effects.").define("effectIcons", true);
        hideFigureWhenUnhurt = c.comment("Hide the figure while nothing is wrong.").define("hideFigureWhenUnhurt", false);
        hudX = c.comment("Distance from the left edge.").define("x", 10, 0, 4000);
        hudY = c.comment("Distance from the top edge.").define("y", 11, 0, 4000);
        lowWarning = c.comment("Energy and hydration turn red below this.").define("lowWarning", 25, 0, 100);
        hudScale = c.comment("Size of the display.").define("scale", 1.0, 0.25, 4.0);
        c.pop();
        c.push("screens");
        hideHearts = c.comment("Hide the game's hearts while limbs are on.").define("hideHearts", true);
        healthTabOnInventory = c.comment("Health tab on the inventory.").define("healthTabOnInventory", true);
        healthTabOnArmory = c.comment("Health tab on Armory's screen.").define("healthTabOnArmory", true);
        itemDetailsInTooltips = c.comment("Show what an item does in its tooltip.").define("itemDetailsInTooltips", true);
        c.pop();
        c.push("pain");
        heartbeatVolume = c.comment("Your own heartbeat when low or bleeding heavily; 0 turns it off.").define("heartbeatVolume", 1.0, 0.0, 2.0);
        colorDrain = c.comment("Color draining at low health; 0 turns it off.").define("colorDrain", 1.0, 0.0, 2.0);
        darkEdges = c.comment("Pulsing dark edges at low health; 0 turns them off.").define("darkEdges", 1.0, 0.0, 2.0);
        headBlur = c.comment("Blur after a hit to the head; 0 turns it off.").define("headBlur", 1.0, 0.0, 2.0);
        painBlur = c.comment("Slight blur while in pain; 0 turns it off.").define("painBlur", 1.0, 0.0, 3.0);
        painShake = c.comment("Shaking while in pain; 0 turns it off.").define("painShake", 1.0, 0.0, 3.0);
        lowHealthAt = c.comment("Head or chest health below which you count as low.").define("lowHealthAt", 0.5, 0.05, 1.0);
        c.pop();
        c.register();
    }

    private static BooleanSupplier flag(BarelyCoreConfigs.Builder b, String name, String comment) {
        Supplier<Boolean> value = b.comment(comment).define(name, true);
        return value::get;
    }

    private static DoubleSupplier number(BarelyCoreConfigs.Builder b, String name, double standard, double least, double most, String comment) {
        Supplier<Double> value = b.comment(comment).define(name, standard, least, most);
        return value::get;
    }
}
