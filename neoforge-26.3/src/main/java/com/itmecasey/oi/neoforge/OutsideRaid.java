package com.itmecasey.oi.neoforge;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** The loot condition {@code oi:outside_raid}: true everywhere but in a Raid world, where vanilla chests hold none of the mod's items. */
record OutsideRaid() implements LootItemCondition {
    static final MapCodec<OutsideRaid> CODEC = MapCodec.unit(new OutsideRaid());

    @Override
    public MapCodec<OutsideRaid> codec() {
        return CODEC;
    }

    @Override
    public boolean test(LootContext context) {
        return !RaidLink.raid(context.getLevel().getServer());
    }
}
