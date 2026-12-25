package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import java.lang.reflect.Method;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Operator's Armory's calls ({@code com.itmecasey.oa.api.Armory}), by name: Armory is optional and its API is not on our Maven
 * yet. An Armory without them behaves like no Armory.
 */
final class ArmoryLink {
    /** A bullet that hurt somebody: the body part by Armory's name, and whether it got through armor. */
    record Hit(LivingEntity target, String part, boolean through) {
    }

    private static final Logger LOG = Logger.getLogger("oi");
    private static boolean looked;
    private static Method affect;

    private ArmoryLink() {
    }

    static boolean active() {
        return affect != null;
    }

    /** Looks once, when the server first starts. */
    static void connect(Consumer<Hit> hits) {
        if (looked || !BarelyCoreMods.isLoaded("oa")) {
            return;
        }
        looked = true;
        try {
            Class<?> armory = Class.forName("com.itmecasey.oa.api.Armory");
            Class<?> hit = Class.forName("com.itmecasey.oa.api.Armory$Hit");
            Method target = hit.getMethod("target");
            Method part = hit.getMethod("part");
            Method through = hit.getMethod("through");
            armory.getMethod("onHit", Consumer.class).invoke(null, (Consumer<Object>) made -> {
                try {
                    hits.accept(new Hit((LivingEntity) target.invoke(made), (String) part.invoke(made), (Boolean) through.invoke(made)));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            affect = armory.getMethod("affect", ServerPlayer.class, String.class, float.class, float.class, float.class, float.class, float.class, int.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.warning("Operator's Infirmary: this Operator's Armory has no calls for hits and stamina: " + e);
        }
    }

    /** Factors on what effort costs legs and arms, how fast strength returns and how far the sights sway; 1 changes nothing. */
    static void affect(ServerPlayer player, float legs, float arms, float back, float sway, int ticks) {
        try {
            affect.invoke(null, player, "oi", legs, arms, back, sway, 0F, ticks);
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Armory's affect failed: " + e);
            affect = null;
        }
    }
}
