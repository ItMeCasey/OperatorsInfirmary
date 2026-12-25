package com.itmecasey.oi.health;

import java.util.Map;
import java.util.Set;

/** What one item does, as data. Times are in ticks, health in half hearts, energy and hydration from 0 to 100. */
public record ItemSpec(String kind, Map<String, Double> numbers, Set<String> stops, boolean fixes, Set<String> clears, Set<String> immune, Map<String, Double> after, String refill) {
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
