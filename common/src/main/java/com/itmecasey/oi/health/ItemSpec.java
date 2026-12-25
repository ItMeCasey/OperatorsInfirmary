package com.itmecasey.oi.health;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** What one item does, as data. Times are in ticks, health in half hearts, energy and hydration from 0 to 100. */
public record ItemSpec(String kind, Map<String, Double> numbers, Set<String> stops, boolean fixes, Set<String> clears, Set<String> immune, Map<String, Double> after, String refill) {
    /** The same item for somebody who gets this share more out of medicine: what it heals and how long it works. */
    public ItemSpec stronger(double share) {
        if (share <= 0 || food()) {
            return this;
        }
        Map<String, Double> more = new HashMap<>(numbers);
        for (String key : new String[] {"heal", "painless", "lasts"}) {
            more.computeIfPresent(key, (k, value) -> value * (1 + share));
        }
        return new ItemSpec(kind, more, stops, fixes, clears, immune, after, refill);
    }

    /** The item with the settings' factors on it; itself when they are all 1. */
    public ItemSpec tuned() {
        double heal = Tuning.healingAmount.getAsDouble();
        double slow = Tuning.healingDuration.getAsDouble();
        double use = Tuning.useTime.getAsDouble();
        double painless = Tuning.painkillerDuration.getAsDouble();
        double lasts = Tuning.effectDuration.getAsDouble();
        double after = Tuning.afterEffectStrength.getAsDouble();
        double energy = Tuning.itemEnergy.getAsDouble();
        double water = Tuning.itemHydration.getAsDouble();
        if (heal == 1 && slow == 1 && use == 1 && painless == 1 && lasts == 1 && after == 1 && energy == 1 && water == 1) {
            return this;
        }
        Map<String, Double> mine = scale(numbers, Map.of("heal", heal, "heal_ticks", slow, "use_ticks", use, "painless", painless,
                "lasts", lasts, "energy", energy, "hydration", water));
        return new ItemSpec(kind, mine, stops, fixes, clears, immune, scale(this.after, Map.of("energy", after, "hydration", after, "health_max", after)), refill);
    }

    private static Map<String, Double> scale(Map<String, Double> numbers, Map<String, Double> factors) {
        Map<String, Double> result = new HashMap<>(numbers);
        factors.forEach((key, factor) -> result.computeIfPresent(key, (k, value) -> value * factor));
        return result;
    }

    public double get(String key) {
        return numbers.getOrDefault(key, 0.0);
    }

    public double afterGet(String key) {
        return after.getOrDefault(key, 0.0);
    }

    public int uses() {
        return Math.max(1, (int) get("uses"));
    }

    public boolean food() {
        return kind.equals("food") || kind.equals("drink");
    }
}
