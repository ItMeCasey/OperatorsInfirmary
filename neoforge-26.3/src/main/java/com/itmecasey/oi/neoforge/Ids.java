package com.itmecasey.oi.neoforge;

import com.itmecasey.oi.ModInfo;
import net.minecraft.resources.Identifier;

public final class Ids {
    private Ids() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ModInfo.ID, path);
    }
}
