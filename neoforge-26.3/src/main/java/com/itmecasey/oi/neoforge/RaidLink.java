package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import java.lang.reflect.Method;
import java.util.logging.Logger;
import net.minecraft.server.MinecraftServer;

/** Operator's Theater's {@code com.itmecasey.ot.RaidWorld}, by name: Theater is optional, and without it no world is a Raid world. */
final class RaidLink {
    private static final Logger LOG = Logger.getLogger("oi");
    private static boolean looked;
    private static Method is;

    private RaidLink() {
    }

    static synchronized boolean raid(MinecraftServer server) {
        if (!looked) {
            looked = true;
            if (BarelyCoreMods.isLoaded("ot")) {
                try {
                    is = Class.forName("com.itmecasey.ot.RaidWorld").getMethod("is", MinecraftServer.class);
                } catch (ReflectiveOperationException | LinkageError e) {
                    LOG.warning("Operator's Infirmary: this Operator's Theater has no Raid worlds: " + e);
                }
            }
        }
        try {
            return is != null && server != null && (boolean) is.invoke(null, server);
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Theater's Raid check failed: " + e);
            is = null;
            return false;
        }
    }
}
