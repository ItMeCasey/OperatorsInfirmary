package com.itmecasey.oi.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload; // core-bypass: the payload type BarelyCorePayloads takes

/**
 * To the server: use medicine on this part, by its number, or on nothing in particular (-1). The medicine is in this slot of the open
 * window, or on the cursor (-1).
 */
// core-bypass: the payload type BarelyCorePayloads takes
public record TreatPayload(int part, int slot) implements CustomPacketPayload {
    public static final Type<TreatPayload> TYPE = new Type<>(Ids.id("treat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TreatPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TreatPayload::part, ByteBufCodecs.VAR_INT, TreatPayload::slot, TreatPayload::new);

    @Override
    public Type<TreatPayload> type() {
        return TYPE;
    }
}
