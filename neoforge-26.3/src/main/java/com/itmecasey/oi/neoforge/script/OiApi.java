package com.itmecasey.oi.neoforge.script;

import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import com.itmecasey.oi.neoforge.Specs;
import com.itmecasey.oi.script.ScriptEvents;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What scripts see as {@code OperatorsInfirmary}: events, a player's body to read and change, and what items do. Recipes,
 * loot and item numbers are datapack JSON, so scripts change those with their own events. Players are named; health is in
 * half hearts.
 */
public final class OiApi {
    /** The object KubeJS scripts load. */
    public static final OiApi KUBEJS = new OiApi("KUBEJS");
    private static MinecraftServer server;

    private final String owner;

    public OiApi(String owner) {
        this.owner = owner;
    }

    /** The server the player names are looked up on; null when it stops. */
    public static void server(MinecraftServer now) {
        server = now;
    }

    public void on(String event, Consumer<ScriptEvents.Event> listener) {
        ScriptEvents.on(owner, event, listener);
    }

    public void clearListeners() {
        ScriptEvents.clear(owner);
    }

    public List<String> events() {
        return ScriptEvents.NAMES;
    }

    public List<String> parts() {
        return java.util.Arrays.stream(Part.values()).map(Part::key).toList();
    }

    public List<String> items() {
        return Specs.names().stream().map(name -> "oi:" + name).toList();
    }

    /** What an item does, or null for a name that is not one of ours. */
    public Map<String, Object> item(String id) {
        ItemSpec spec = Specs.get(id.substring(id.indexOf(':') + 1));
        if (spec == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>(spec.numbers());
        out.put("kind", spec.kind());
        out.put("stops", List.copyOf(spec.stops()));
        out.put("fixes", spec.fixes());
        out.put("after", spec.after());
        return out;
    }

    /** Energy, hydration, pain and each part's health, or null when the player is not there. */
    public Map<String, Object> body(String player) {
        ServerPlayer found = find(player);
        if (found == null) {
            return null;
        }
        Health health = Medical.health(found);
        Map<String, Object> parts = new LinkedHashMap<>();
        for (Part part : Part.values()) {
            double max = found.getMaxHealth() * part.share();
            parts.put(part.key(), Map.of("health", health.left(part) * max, "max", max, "bleeding", health.bleeding(part),
                    "fractured", health.broken(part), "destroyed", health.destroyed(part)));
        }
        return Map.of("parts", parts, "energy", health.energy(), "hydration", health.hydration(), "pain", health.pain());
    }

    public boolean hurt(String player, String part, double amount) {
        return change(player, part, (health, p, max) -> health.damage(p, amount, max));
    }

    public boolean bleed(String player, String part, boolean heavy) {
        return change(player, part, (health, p, max) -> health.bleed(p, heavy ? Health.HEAVY : Health.LIGHT));
    }

    public boolean fracture(String player, String part) {
        return change(player, part, (health, p, max) -> health.fracture(p));
    }

    public boolean heal(String player, double amount) {
        return change(player, (health, max) -> health.heal(amount, max));
    }

    public boolean stopBleeding(String player) {
        return change(player, (health, max) -> {
            while (health.stopBleeding(true, true)) {
                continue;
            }
        });
    }

    public boolean fixFractures(String player) {
        return change(player, (health, max) -> {
            while (health.fixFracture()) {
                continue;
            }
        });
    }

    public boolean restore(String player) {
        return change(player, Health::restore);
    }

    public boolean setEnergy(String player, double value) {
        return change(player, (health, max) -> health.energy(value - health.energy()));
    }

    public boolean setHydration(String player, double value) {
        return change(player, (health, max) -> health.hydration(value - health.hydration()));
    }

    public boolean reset(String player) {
        ServerPlayer found = find(player);
        if (found == null) {
            return false;
        }
        Medical.reset(found);
        return true;
    }

    public boolean limbHealth() {
        return OiConfig.limbs.get();
    }

    public boolean injuries() {
        return OiConfig.injuries.get();
    }

    public boolean energyAndHydration() {
        return OiConfig.needs.get();
    }

    private interface OnPart {
        void apply(Health health, Part part, double max);
    }

    private static ServerPlayer find(String name) {
        return server == null ? null : server.getPlayerList().getPlayerByName(name);
    }

    private static boolean change(String player, String part, OnPart what) {
        for (Part p : Part.values()) {
            if (p.key().equals(part.toLowerCase(Locale.ROOT))) {
                return change(player, (health, max) -> what.apply(health, p, max));
            }
        }
        return false;
    }

    private static boolean change(String player, BiConsumer<Health, Double> what) {
        ServerPlayer found = find(player);
        if (found == null) {
            return false;
        }
        Medical.change(found, what);
        return true;
    }
}
