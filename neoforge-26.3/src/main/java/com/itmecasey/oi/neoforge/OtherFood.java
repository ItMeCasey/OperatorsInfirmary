package com.itmecasey.oi.neoforge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

/** Energy and hydration of food and drink that is not ours, from what the game knows about it. */
final class OtherFood {
    private static final JsonObject RULES = Specs.read("/data/oi/other_food.json").getAsJsonObject();

    private OtherFood() {
    }

    /** {energy, hydration}, or null when the item is not eaten or drunk. */
    static double[] of(ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null && stack.getUseAnimation() != ItemUseAnimation.DRINK) {
            return null;
        }
        JsonObject energy = RULES.getAsJsonObject("energy");
        double value = food == null ? 0 : Math.min(energy.get("most").getAsDouble(),
                food.nutrition() * energy.get("per_nutrition").getAsDouble() + food.saturation() * energy.get("per_saturation").getAsDouble());
        for (JsonElement rule : RULES.getAsJsonArray("hydration")) {
            if (matches(rule.getAsJsonObject(), stack)) {
                return new double[] {value, rule.getAsJsonObject().get("is").getAsDouble()};
            }
        }
        return new double[] {value, 0};
    }

    private static boolean matches(JsonObject rule, ItemStack stack) {
        if (rule.has("tag")) {
            return stack.is(TagKey.create(Registries.ITEM, Identifier.parse(rule.get("tag").getAsString())));
        }
        if (rule.has("items")) {
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            return rule.getAsJsonArray("items").asList().stream().anyMatch(e -> e.getAsString().equals(id));
        }
        return true;
    }
}
