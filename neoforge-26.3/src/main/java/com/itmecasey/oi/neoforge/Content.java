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
                    properties.stacksTo((int) spec.get("stack"));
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
}
