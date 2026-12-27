package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.ItemSpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class Content {
    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private Content() {
    }

    static void register() {
        List<Entry<Item>> entries = new ArrayList<>();
        for (String name : Specs.names()) {
            entries.add(new Entry<>(ModInfo.ID, name, id -> {
                ItemSpec spec = Specs.raw(name);
                Item.Properties properties = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
                if (spec.uses() > 1) {
                    properties.durability(spec.uses());
                } else {
                    properties.stacksTo(stackSize(name, spec));
                }
                Item item = new OiItem(name, properties);
                ITEMS.put(name, item);
                return item;
            }));
        }
        BarelyCoreRegistrations.registerAll(Registries.ITEM, entries);
        BarelyCoreRegistrations.registerAll(Registries.RECIPE_SERIALIZER, List.of(new Entry<>(ModInfo.ID, "medicine", id -> MedicineRecipe.SERIALIZER)));
        BarelyCoreRegistrations.registerAll(Registries.LOOT_CONDITION_TYPE, List.of(new Entry<>(ModInfo.ID, "outside_raid", id -> OutsideRaid.CODEC)));
        BarelyCoreTabs.register(ModInfo.ID, "main", Component.translatable("itemGroup.oi"), () -> ITEMS.get("splint_kit"), output -> ITEMS.values().forEach(output::accept));
    }

    /** Stack size for single-use items (3-5); multi-use items use durability (stack size 1). */
    public static int stackSize(String name, ItemSpec spec) {
        return switch (name) {
            // Small/lightweight single-use meds & snacks -> 5
            case "bandage", "clotting_gauze",
                 "beef_jerky", "chocolate", "cookies", "crackers",
                 "granola_bar", "gummy_candy", "potato_chips",
                 "protein_bar", "trail_mix" -> 5;
            // Medium single-use items (pressure bandage, auto-injector pens, pouches/cartons) -> 4
            case "pressure_bandage",
                 "apple_juice", "juice_carton", "milk_carton", "water_pouch" -> 4;
            default -> switch (spec.kind()) {
                case "pen" -> 4;
                case "painkiller" -> 5;
                default -> 3;
            };
        };
    }
}
