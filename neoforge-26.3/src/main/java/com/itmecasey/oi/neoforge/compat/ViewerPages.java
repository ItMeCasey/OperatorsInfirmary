package com.itmecasey.oi.neoforge.compat;

import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.neoforge.Content;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Specs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the recipe viewers show besides the crafting recipes, which they read themselves: what each item does and which chests
 * hold what. Read from the mod's own files, so a datapack's changes to the chest tables are not shown here.
 */
public final class ViewerPages {
    public static final int COLUMNS = 9;
    public static final int ROWS = 3;

    public record Chest(Identifier id, Component title, List<ItemStack> items) {
    }

    private ViewerPages() {
    }

    public static List<String> names() {
        return Specs.names();
    }

    public static ItemStack stack(String name) {
        return new ItemStack(Content.ITEMS.get(name));
    }

    /** One page for every chest, and more where one holds more than fits. */
    public static List<Chest> chests() {
        List<Chest> out = new ArrayList<>();
        for (var chest : Specs.read("/oi_chests.json").getAsJsonArray()) {
            String path = chest.getAsString();
            List<ItemStack> items = new ArrayList<>();
            for (var pool : Specs.read("/data/oi/loot_table/extra/" + path + ".json").getAsJsonObject().getAsJsonArray("pools")) {
                for (var entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                    items.add(stack(entry.getAsJsonObject().get("name").getAsString().substring(3)));
                }
            }
            for (int i = 0; i < items.size(); i += COLUMNS * ROWS) {
                out.add(new Chest(Ids.id("chest/" + path + "/" + i / (COLUMNS * ROWS)), Component.translatable("oi.chest." + path.replace('/', '.')),
                        items.subList(i, Math.min(items.size(), i + COLUMNS * ROWS))));
            }
        }
        return out;
    }

    public static ItemStack chestIcon() {
        return new ItemStack(Items.CHEST);
    }

    public static List<Component> lines(String name) {
        ItemSpec spec = Specs.get(name);
        List<Component> lines = new ArrayList<>();
        if (spec.stops().contains("light_bleed")) {
            lines.add(Component.translatable("oi.tooltip.stops_light"));
        }
        if (spec.stops().contains("heavy_bleed")) {
            lines.add(Component.translatable("oi.tooltip.stops_heavy"));
        }
        if (spec.fixes()) {
            lines.add(Component.translatable("oi.tooltip.fixes"));
        }
        if (spec.kind().equals("surgery")) {
            lines.add(Component.translatable("oi.tooltip.restores"));
        }
        if (spec.get("heal") > 0) {
            lines.add(Component.translatable("oi.tooltip.heals", number(spec.get("heal") / 2)));
        }
        if (spec.get("painless") > 0) {
            lines.add(Component.translatable("oi.tooltip.painless", time(spec.get("painless"))));
        }
        if (spec.get("speed") > 0) {
            lines.add(Component.translatable("oi.tooltip.speed", number(spec.get("speed")), time(spec.get("lasts"))));
        }
        if (spec.get("arms_use") > 0) {
            lines.add(Component.translatable("oi.tooltip.haste", time(spec.get("lasts"))));
        }
        if (spec.numbers().containsKey("no_bleeding")) {
            lines.add(Component.translatable("oi.tooltip.no_bleeding", time(spec.get("lasts"))));
        }
        spec.clears().stream().sorted().forEach(id -> lines.add(Component.translatable("oi.tooltip.clears",
                Component.translatable("effect." + id.replace(':', '.')))));
        for (String key : new String[] {"energy", "hydration"}) {
            if (spec.get(key) != 0) {
                lines.add(Component.translatable("oi.tooltip." + key, (spec.get(key) > 0 ? "+" : "") + number(spec.get(key))));
            }
        }
        return lines;
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static String time(double ticks) {
        int seconds = (int) (ticks / 20);
        return seconds % 60 == 0 && seconds > 0 ? seconds / 60 + " min" : seconds + " s";
    }
}
