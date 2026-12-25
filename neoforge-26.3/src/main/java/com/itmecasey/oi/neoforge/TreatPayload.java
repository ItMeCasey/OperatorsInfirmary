package com.itmecasey.oi.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload; // core-bypass: the payload type BarelyCorePayloads takes

/** To the server: use the stack on the cursor on this part, by its number, or on nothing in particular (-1). */
// core-bypass: the payload type BarelyCorePayloads takes
public record TreatPayload(int part) implements CustomPacketPayload {
    public static final Type<TreatPayload> TYPE = new Type<>(Ids.id("treat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TreatPayload> CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast()
            .map(TreatPayload::new, TreatPayload::part);

    @Override
    public Type<TreatPayload> type() {
        return TYPE;
    }
}
