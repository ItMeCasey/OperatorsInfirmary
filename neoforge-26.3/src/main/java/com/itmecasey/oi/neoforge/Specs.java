package com.itmecasey.oi.neoforge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.itmecasey.oi.health.ItemSpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;

/** What the items do: the jar's numbers, replaced by any datapack's item_stats files. */
public final class Specs extends SimpleJsonResourceReloadListener<JsonElement> {
    private static final Map<String, ItemSpec> BUILT_IN = new LinkedHashMap<>();
    private static Map<String, ItemSpec> loaded = Map.of();
    private static Map<String, String> files = Map.of();

    Specs() {
        super(ExtraCodecs.JSON, FileToIdConverter.json("item_stats"));
    }

    static {
        for (JsonElement name : read("/oi_items.json").getAsJsonArray()) {
            BUILT_IN.put(name.getAsString(), parse(read("/data/oi/item_stats/" + name.getAsString() + ".json").getAsJsonObject()));
        }
    }

    public static List<String> names() {
        return new ArrayList<>(BUILT_IN.keySet());
    }

    /** By item path, "bandage"; null for a name that is not one of ours. */
    public static ItemSpec raw(String name) {
        return loaded.getOrDefault(name, BUILT_IN.get(name));
    }

    /** An item as the settings make it. */
    public static ItemSpec get(String name) {
        ItemSpec item = raw(name);
        return item == null ? null : item.tuned();
    }

    public static JsonElement read(String path) {
        try (InputStream in = Specs.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ItemSpec parse(JsonObject json) {
        Map<String, Double> numbers = new HashMap<>();
        Map<String, Double> after = new HashMap<>();
        json.entrySet().forEach(e -> {
            if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
                numbers.put(e.getKey(), e.getValue().getAsDouble());
            } else if (e.getKey().equals("no_bleeding")) {
                numbers.put("no_bleeding", 1.0);
            }
        });
        if (json.has("after")) {
            json.getAsJsonObject("after").entrySet().forEach(e -> after.put(e.getKey(), e.getValue().getAsDouble()));
        }
        return new ItemSpec(json.get("kind").getAsString(), numbers, words(json, "stops"), json.has("fixes"), words(json, "clears"), words(json, "immune"), after,
                json.has("refill") ? json.get("refill").getAsString() : "");
    }

    private static Set<String> words(JsonObject json, String key) {
        Set<String> out = new HashSet<>();
        if (json.has(key)) {
            json.getAsJsonArray(key).forEach(e -> out.add(e.getAsString()));
        }
        return out;
    }

    static SpecsPayload payload() {
        return new SpecsPayload(files);
    }

    static void use(Map<String, String> sent) {
        Map<String, ItemSpec> next = new HashMap<>();
        sent.forEach((name, text) -> next.put(name, parse(JsonParser.parseString(text).getAsJsonObject())));
        loaded = next;
    }

    @Override
    protected void apply(Map<Identifier, JsonElement> found, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, String> ours = new HashMap<>();
        found.forEach((id, json) -> {
            if (id.getNamespace().equals("oi")) {
                ours.put(id.getPath(), json.toString());
            }
        });
        files = ours;
        use(ours);
    }
}
