package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.logging.Logger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Operator's Theater's skills and statistics ({@code com.itmecasey.ot.api.Theater}), by name: Theater is optional, and
 * without it there is no bonus and nothing is counted.
 */
final class TheaterLink {
    private static final Logger LOG = Logger.getLogger("oi");
    static final String SURGERY = "infirmary.treatment_time";
    static final String PHARMACY = "infirmary.medicine_strength";

    private static boolean looked;
    private static Method bonus;
    private static Method addStat;

    private TheaterLink() {
    }

    static synchronized void connect() {
        if (looked || !BarelyCoreMods.isLoaded("ot")) {
            return;
        }
        looked = true;
        try {
            Class<?> theater = Class.forName("com.itmecasey.ot.api.Theater");
            Method provides = theater.getMethod("provides", String.class);
            provides.invoke(null, SURGERY);
            provides.invoke(null, PHARMACY);
            bonus = theater.getMethod("bonus", MinecraftServer.class, UUID.class, String.class);
            addStat = theater.getMethod("addStat", UUID.class, String.class, double.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.warning("Operator's Infirmary: this Operator's Theater has no skills or statistics: " + e);
        }
    }

    /** The share a player's skills give of an effect, 0 without one. */
    static double bonus(ServerPlayer player, String effect) {
        if (bonus == null) {
            return 0;
        }
        try {
            return (double) bonus.invoke(null, player.level().getServer(), player.getUUID(), effect);
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Theater's bonus failed: " + e);
            bonus = null;
            return 0;
        }
    }

    static void stat(ServerPlayer player, String key, double amount) {
        if (addStat == null || amount <= 0) {
            return;
        }
        try {
            addStat.invoke(null, player.getUUID(), key, amount);
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Theater's statistics failed: " + e);
            addStat = null;
        }
    }
}
