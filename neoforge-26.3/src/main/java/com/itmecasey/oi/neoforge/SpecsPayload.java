package com.itmecasey.oi.neoforge;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload; // core-bypass: the payload type BarelyCorePayloads takes

/** To the player: the server's item_stats files, so that a datapack's numbers hold on the client too. */
// core-bypass: the payload type BarelyCorePayloads takes
public record SpecsPayload(Map<String, String> files) implements CustomPacketPayload {
    public static final Type<SpecsPayload> TYPE = new Type<>(Ids.id("item_stats"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpecsPayload> CODEC = ByteBufCodecs
            .map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8, 1024)
            .<Map<String, String>>map(m -> m, HashMap::new).<RegistryFriendlyByteBuf>cast()
            .map(SpecsPayload::new, SpecsPayload::files);

    @Override
    public Type<SpecsPayload> type() {
        return TYPE;
    }
}
