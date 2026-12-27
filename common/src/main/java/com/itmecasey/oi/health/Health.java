package com.itmecasey.oi.health;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The medical state of one being. Each part holds how much of it is lost, from 0 to 1. Everything is kept in one map of
 * names to numbers, so saving and sending it is the map itself; a missing name is 0.
 */
public final class Health {
    public static final int LIGHT = 1;
    public static final int HEAVY = 2;

    private final Map<String, Double> values;

    public Health() {
        this(Map.of());
    }

    public Health(Map<String, Double> saved) {
        values = new HashMap<>(saved);
    }

    public Map<String, Double> save() {
        return Map.copyOf(values);
    }

    public double get(String key) {
        return values.getOrDefault(key, 0.0);
    }

    public void set(String key, double value) {
        if (value == 0) {
            values.remove(key);
        } else {
            values.put(key, value);
        }
    }

    private void add(String key, double value) {
        set(key, get(key) + value);
    }

    // ---- parts ----

    public double lost(Part part) {
        return get("lost." + part.key());
    }

    public double left(Part part) {
        return 1 - lost(part);
    }

    public boolean destroyed(Part part) {
        return lost(part) >= 1;
    }

    private void lose(Part part, double share) {
        double next = lost(part) + share;
        set("lost." + part.key(), next < 1e-9 ? 0 : next > 1 - 1e-9 ? 1 : next);
    }

    public boolean dead() {
        return destroyed(Part.HEAD) || destroyed(Part.CHEST);
    }

    /** What the rest of the game sees: the worse of head and chest. */
    public double vital() {
        return Math.min(left(Part.HEAD), left(Part.CHEST));
    }

    public boolean unhurt() {
        for (Part part : Part.values()) {
            if (lost(part) > 0) {
                return false;
            }
        }
        return true;
    }

    /** Damage to one part. What a limb cannot take any more is shared by the others. */
    public void damage(Part part, double amount, double max) {
        double room = left(part) * max * part.share();
        lose(part, amount / (max * part.share()));
        double over = amount - room;
        if (over > 1e-6 && !part.vital()) {
            int others = 0;
            for (Part other : Part.values()) {
                if (other != part && !destroyed(other)) {
                    others++;
                }
            }
            for (Part other : Part.values()) {
                if (other != part && !destroyed(other)) {
                    lose(other, over / others / (max * other.share()));
                }
            }
        }
    }

    /** Damage with no place: every part loses the same share, so it kills after as much as without limbs. */
    public void spread(double amount, double max) {
        for (Part part : Part.values()) {
            lose(part, amount / max);
        }
    }

    /** A death that was prevented: head and chest work again, with one health. */
    public void revive(double max) {
        for (Part part : Part.values()) {
            if (part.vital() && destroyed(part)) {
                set("lost." + part.key(), 1 - 1 / (max * part.share()));
            }
        }
    }

    /** Whether medicine has anything to fill: a destroyed part takes surgery. */
    public boolean healable() {
        for (Part part : Part.values()) {
            if (!destroyed(part) && lost(part) > 0) {
                return true;
            }
        }
        return false;
    }

    /** Fills the worst part first. A destroyed part takes nothing. Returns what was not needed. */
    public double heal(double amount, double max) {
        while (amount > 1e-6) {
            Part worst = null;
            for (Part part : Part.values()) {
                if (!destroyed(part) && lost(part) > 1e-6 && (worst == null || lost(part) > lost(worst))) {
                    worst = part;
                }
            }
            if (worst == null) {
                break;
            }
            double take = Math.min(amount, lost(worst) * max * worst.share());
            lose(worst, -take / (max * worst.share()));
            amount -= take;
        }
        return amount;
    }

    /** Surgery: the first destroyed limb works again, with one health. */
    public boolean restore(double max) {
        for (Part part : Part.values()) {
            if (destroyed(part)) {
                set("lost." + part.key(), 1 - 1 / (max * part.share()));
                return true;
            }
        }
        return false;
    }

    public boolean anyDestroyed() {
        for (Part part : Part.values()) {
            if (destroyed(part)) {
                return true;
            }
        }
        return false;
    }

    /** Medicine dragged onto a part: that part first. */
    private double healPart(Part first, double amount, double max) {
        if (first != null && !destroyed(first) && lost(first) > 1e-6) {
            double take = Math.min(amount, lost(first) * max * first.share());
            lose(first, -take / (max * first.share()));
            amount -= take;
        }
        return amount;
    }

    // ---- injuries ----

    public int bleeding(Part part) {
        return (int) get("bleed." + part.key());
    }

    public void bleed(Part part, int kind) {
        if (get("no_bleed") > 0 || kind < bleeding(part)) {
            return;
        }
        set("bleed." + part.key(), kind);
        set("bleed_ticks." + part.key(), kind == LIGHT ? Tuning.ticks(Tuning.lightBleedSeconds) : 0);
    }

    public boolean broken(Part part) {
        return get("broken." + part.key()) > 0;
    }

    public void fracture(Part part) {
        if (part.arm() || part.leg()) {
            set("broken." + part.key(), 1);
        }
    }

    public boolean bleedingAt(int kind) {
        for (Part part : Part.values()) {
            if (bleeding(part) == kind) {
                return true;
            }
        }
        return false;
    }

    public boolean anyBroken() {
        for (Part part : Part.values()) {
            if (broken(part)) {
                return true;
            }
        }
        return false;
    }

    /** Stops the worst bleeding of the given kinds on one part. */
    public boolean stopBleeding(boolean light, boolean heavy) {
        for (int kind = HEAVY; kind >= LIGHT; kind--) {
            if (kind == HEAVY ? !heavy : !light) {
                continue;
            }
            for (Part part : Part.values()) {
                if (bleeding(part) == kind) {
                    set("bleed." + part.key(), 0);
                    set("bleed_ticks." + part.key(), 0);
                    return true;
                }
            }
        }
        return false;
    }

    public boolean fixFracture() {
        // legs before arms: a broken leg holds the player up most
        for (Part part : new Part[] {Part.LEFT_LEG, Part.RIGHT_LEG, Part.LEFT_ARM, Part.RIGHT_ARM}) {
            if (broken(part)) {
                set("broken." + part.key(), 0);
                return true;
            }
        }
        return false;
    }

    private boolean stopBleeding(Part part, boolean light, boolean heavy) {
        int kind = bleeding(part);
        if (kind == LIGHT && light || kind == HEAVY && heavy) {
            set("bleed." + part.key(), 0);
            set("bleed_ticks." + part.key(), 0);
            return true;
        }
        return false;
    }

    private boolean fixFracture(Part part) {
        boolean was = broken(part);
        set("broken." + part.key(), 0);
        return was;
    }

    /** Whether an item works wherever it is put, so that no part has to be chosen. */
    public static boolean anywhere(ItemSpec item) {
        return switch (item.kind()) {
            case "bandage", "splint", "surgery" -> false;
            case "painkiller" -> item.get("heal") <= 0;
            default -> true;
        };
    }

    /** Whether an item dragged onto this part has something to do there. */
    public boolean treats(ItemSpec item, Part part) {
        if (anywhere(item)) {
            return true;
        }
        boolean hurt = lost(part) > 0 && !destroyed(part);
        return switch (item.kind()) {
            case "bandage" -> item.stops().contains("light_bleed") && bleeding(part) == LIGHT
                    || item.stops().contains("heavy_bleed") && bleeding(part) == HEAVY || item.get("heal") > 0 && hurt;
            case "splint" -> broken(part);
            case "surgery" -> destroyed(part);
            case "painkiller" -> pain() || hurt;
            default -> hurt;
        };
    }

    public boolean pain() {
        if (!Tuning.pain.getAsBoolean() || get("painless") > 0) {
            return false;
        }
        return bleedingAt(LIGHT) || bleedingAt(HEAVY) || anyBroken() || anyDestroyed();
    }

    public boolean legsBad() {
        return broken(Part.LEFT_LEG) || broken(Part.RIGHT_LEG) || destroyed(Part.LEFT_LEG) || destroyed(Part.RIGHT_LEG);
    }

    public boolean armsBad() {
        return broken(Part.LEFT_ARM) || broken(Part.RIGHT_ARM) || destroyed(Part.LEFT_ARM) || destroyed(Part.RIGHT_ARM);
    }

    /** How much longer using things takes. */
    public double treatFactor() {
        return useFactor() * (1 - Math.min(.9, get("skill.treatment")));
    }

    /** The share by which a skill shortens treatment, kept here so that the client sees it. */
    public void treatmentSkill(double share) {
        set("skill.treatment", share);
    }

    /** How many bleeds, fractures and destroyed parts there are. */
    public int injuries() {
        int count = 0;
        for (Part part : Part.values()) {
            count += (bleeding(part) > 0 ? 1 : 0) + (broken(part) ? 1 : 0) + (destroyed(part) ? 1 : 0);
        }
        return count;
    }

    public double useFactor() {
        return (armsBad() ? Tuning.hurtArmUseTime.getAsDouble() : 1) * (pain() ? Tuning.painUseTime.getAsDouble() : 1);
    }

    /** What a body does to stamina and aim, as factors: cost to the legs, cost to the arms, how fast strength returns, sway. */
    public record Aim(double legs, double arms, double back, double sway) {
        public boolean none() {
            return legs == 1 && arms == 1 && back == 1 && sway == 1;
        }
    }

    public Aim aim(Function<String, ItemSpec> items) {
        double legs = 1;
        double arms = 1;
        double back = 1;
        double sway = (pain() ? Tuning.painSway.getAsDouble() : 1) * (armsBad() ? Tuning.hurtArmSway.getAsDouble() : 1);
        for (String key : values.keySet()) {
            boolean on = key.startsWith("on.");
            if (!on && !key.startsWith("after.")) {
                continue;
            }
            ItemSpec item = items.apply(key.substring(on ? 3 : 6));
            if (item == null) {
                continue;
            }
            Map<String, Double> numbers = on ? item.numbers() : item.after();
            legs *= numbers.getOrDefault("stamina_use", 1.0);
            arms *= numbers.getOrDefault("stamina_use", 1.0) * numbers.getOrDefault("arms_use", 1.0);
            back *= numbers.getOrDefault("stamina_back", 1.0);
            sway *= numbers.getOrDefault("aim_sway", 1.0);
        }
        return new Aim(legs, arms, back, sway);
    }

    // ---- needs, kept as what is missing so that a fresh body is all zeros ----

    public double energy() {
        return 100 - get("tired");
    }

    public double hydration() {
        return 100 - get("thirst");
    }

    public void energy(double change) {
        set("tired", Math.min(100, Math.max(0, get("tired") - change)));
    }

    public void hydration(double change) {
        set("thirst", Math.min(100, Math.max(0, get("thirst") - change)));
    }

    // ---- items ----

    /** Whether the item would do anything now. Food and drink always can be taken. */
    public boolean helps(ItemSpec item, boolean healable) {
        if (item.food()) {
            return true;
        }
        if (item.stops().contains("light_bleed") && bleedingAt(LIGHT) || item.stops().contains("heavy_bleed") && bleedingAt(HEAVY)) {
            return true;
        }
        return switch (item.kind()) {
            case "bandage" -> item.get("heal") > 0 && healable;
            case "splint" -> anyBroken();
            case "surgery" -> anyDestroyed();
            case "painkiller" -> true;
            default -> true;
        };
    }

    /** One use of an item. {@code id} names it for its effects that last. */
    public void use(String id, ItemSpec item, double max) {
        use(id, item, max, null);
    }

    /** One use of an item on a chosen part; with none it treats the worst it can. */
    public void use(String id, ItemSpec item, double max, Part at) {
        boolean light = item.stops().contains("light_bleed");
        boolean heavy = item.stops().contains("heavy_bleed");
        if (at == null || !stopBleeding(at, light, heavy) && anywhere(item)) {
            stopBleeding(light, heavy);
        }
        if (item.fixes() && (at == null ? fixFracture() : fixFracture(at)) && item.get("walk_ticks") > 0) {
            set("splinted", item.get("walk_ticks"));
        }
        if (item.kind().equals("surgery")) {
            if (at == null) {
                restore(max);
            } else if (destroyed(at)) {
                set("lost." + at.key(), 1 - 1 / (max * at.share()));
            }
        }
        energy(item.get("energy"));
        hydration(item.get("hydration"));
        if (item.get("heal") > 0) {
            // what an earlier item still had to give is kept
            double total = get("heal_rate") * get("heal_ticks") + item.get("heal");
            double ticks = Math.max(get("heal_ticks"), Math.max(1, item.get("heal_ticks")));
            set("heal_rate", total / ticks);
            set("heal_ticks", ticks);
            set("heal_part", at == null || anywhere(item) ? 0 : at.ordinal() + 1);
        }
        if (item.get("painless") > 0) {
            set("painless", Math.max(get("painless"), item.get("painless")));
        }
        if (item.numbers().containsKey("no_bleeding")) {
            set("no_bleed", item.get("lasts"));
        }
        if (item.get("lasts") > 0) {
            set("on." + id, item.get("lasts"));
        }
        if (!item.after().isEmpty()) {
            set("wait." + id, Math.max(1, item.afterGet("delay")));
        }
    }

    // ---- time ----

    /** What a tick costs: bleeding on a part and damage with no place. */
    public record Toll(Map<Part, Double> parts, double spread) {
    }

    /**
     * One tick. {@code items} finds the items whose effects still run; {@code needs} is false for those who neither eat nor
     * drink.
     */
    public Toll tick(Function<String, ItemSpec> items, double max, boolean sprinting, boolean needs, double drain) {
        Map<Part, Double> parts = new HashMap<>();
        double spread = 0;
        for (Part part : Part.values()) {
            int kind = bleeding(part);
            if (kind == 0) {
                continue;
            }
            double count = get("bleed_count." + part.key()) + 1;
            if (count >= (Tuning.ticks(kind == LIGHT ? Tuning.lightBleedIntervalSeconds : Tuning.heavyBleedIntervalSeconds))) {
                count = 0;
                parts.put(part, Tuning.bleedDamage.getAsDouble());
            }
            set("bleed_count." + part.key(), count);
            if (kind == HEAVY && needs) {
                hydration(-Tuning.heavyBleedHydrationPerMinute.getAsDouble() / 1200);
            }
            if (kind == LIGHT) {
                add("bleed_ticks." + part.key(), -1);
                if (get("bleed_ticks." + part.key()) <= 0) {
                    set("bleed." + part.key(), 0);
                    set("bleed_count." + part.key(), 0);
                }
            }
        }
        if (get("heal_ticks") > 0) {
            int chosen = (int) get("heal_part");
            heal(healPart(chosen > 0 ? Part.values()[chosen - 1] : null, get("heal_rate"), max), max);
            add("heal_ticks", -1);
            if (get("heal_ticks") <= 0) {
                set("heal_rate", 0);
                set("heal_part", 0);
            }
        }
        for (String key : new String[] {"painless", "no_bleed", "splinted"}) {
            if (get(key) > 0) {
                add(key, -1);
            }
        }
        for (String key : values.keySet().toArray(String[]::new)) {
            if (key.startsWith("on.")) {
                add(key, -1);
            } else if (key.startsWith("wait.")) {
                add(key, -1);
                String id = key.substring(5);
                ItemSpec item = items.apply(id);
                if (get(key) <= 0 && item != null) {
                    set("after." + id, Math.max(1, item.afterGet("lasts")));
                }
            } else if (key.startsWith("after.")) {
                ItemSpec item = items.apply(key.substring(6));
                if (item != null) {
                    double lasts = Math.max(1, item.afterGet("lasts"));
                    energy(item.afterGet("energy") / lasts);
                    hydration(item.afterGet("hydration") / lasts);
                    spread += Math.max(0, -item.afterGet("health_max")) / lasts;
                }
                add(key, -1);
            }
        }
        if (needs) {
            double rate = drain * (sprinting ? Tuning.sprintDrain.getAsDouble() : 1) * (destroyed(Part.STOMACH) ? Tuning.destroyedStomachDrain.getAsDouble() : 1);
            energy(-Tuning.energyPerMinute.getAsDouble() * rate / 1200);
            hydration(-Tuning.hydrationPerMinute.getAsDouble() * rate / 1200);
            spread += starve("energy_count", energy(), Tuning.ticks(Tuning.starveIntervalSeconds))
                    + starve("hydration_count", hydration(), Tuning.ticks(Tuning.dehydrateIntervalSeconds));
        }
        return new Toll(parts, spread);
    }

    private double starve(String key, double value, int every) {
        if (value > 0) {
            set(key, 0);
            return 0;
        }
        double count = get(key) + 1;
        set(key, count >= every ? 0 : count);
        return count >= every ? Tuning.starveDamage.getAsDouble() : 0;
    }
}
