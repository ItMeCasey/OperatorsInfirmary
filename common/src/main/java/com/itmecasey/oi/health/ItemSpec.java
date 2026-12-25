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
