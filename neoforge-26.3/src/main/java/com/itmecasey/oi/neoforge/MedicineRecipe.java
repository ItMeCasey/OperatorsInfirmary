package com.itmecasey.oi.neoforge;

import com.itmecasey.oi.health.Tuning;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/** {@code oi:medicine}: a shapeless recipe that makes nothing in a Raid world, where medicine comes from traders and raids. */
final class MedicineRecipe extends ShapelessRecipe {
    private final Recipe.CommonInfo common;
    private final CraftingRecipe.CraftingBookInfo book;
    private final ItemStackTemplate made;
    private final List<Ingredient> needs;

    private MedicineRecipe(Recipe.CommonInfo common, CraftingRecipe.CraftingBookInfo book, ItemStackTemplate made, List<Ingredient> needs) {
        super(common, book, made, needs);
        this.common = common;
        this.book = book;
        this.made = made;
        this.needs = needs;
    }

    private static final MapCodec<ShapelessRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter((ShapelessRecipe r) -> ((MedicineRecipe) r).common),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter((ShapelessRecipe r) -> ((MedicineRecipe) r).book),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter((ShapelessRecipe r) -> ((MedicineRecipe) r).made),
            Codec.lazyInitialized(() -> Ingredient.CODEC.listOf(1, 9)).fieldOf("ingredients").forGetter((ShapelessRecipe r) -> ((MedicineRecipe) r).needs))
            .apply(i, MedicineRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, ShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, r -> ((MedicineRecipe) r).common,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> ((MedicineRecipe) r).book,
            ItemStackTemplate.STREAM_CODEC, r -> ((MedicineRecipe) r).made,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> ((MedicineRecipe) r).needs,
            MedicineRecipe::new);

    static final RecipeSerializer<ShapelessRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !(Tuning.noMedicineCraftingInRaidWorlds.getAsBoolean() && RaidLink.raid(level.getServer())) && super.matches(input, level);
    }
}
