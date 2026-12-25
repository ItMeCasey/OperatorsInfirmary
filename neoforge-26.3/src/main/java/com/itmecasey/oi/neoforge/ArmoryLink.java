package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import java.lang.reflect.Method;
import java.util.logging.Logger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Operator's Armory's calls ({@code com.itmecasey.oa.api.Armory}), by name: Armory is optional and its API is not on our Maven
 * yet. An Armory without them behaves like no Armory.
 */
final class ArmoryLink {
    /** The bullet being dealt: the body part by Armory's name, and whether it got through armor. */
    record Hit(String part, boolean through) {
    }

    private static final Logger LOG = Logger.getLogger("oi");
    private static boolean looked;
    private static Method current;
    private static Method target;
    private static Method part;
    private static Method through;
    private static Method affect;
    private static Method affectMob;

    private ArmoryLink() {
    }

    static boolean active() {
        return affectMob != null;
    }

    /** Looks once, when the server first starts. */
    static void connect() {
        if (looked || !BarelyCoreMods.isLoaded("oa")) {
            return;
        }
        looked = true;
        try {
            Class<?> armory = Class.forName("com.itmecasey.oa.api.Armory");
            Class<?> hit = Class.forName("com.itmecasey.oa.api.Armory$Hit");
            target = hit.getMethod("target");
            part = hit.getMethod("part");
            through = hit.getMethod("through");
            current = armory.getMethod("current");
            affect = armory.getMethod("affect", ServerPlayer.class, String.class, float.class, float.class, float.class, float.class, float.class, int.class);
            affectMob = armory.getMethod("affectMob", Mob.class, String.class, float.class, float.class, int.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            current = null;
            LOG.warning("Operator's Infirmary: this Operator's Armory has no calls for hits and stamina: " + e);
        }
    }

    /** The bullet whose damage to this body is being dealt, or null. */
    static Hit current(LivingEntity entity) {
        if (current == null) {
            return null;
        }
        try {
            Object hit = current.invoke(null);
            return hit == null || target.invoke(hit) != entity ? null : new Hit((String) part.invoke(hit), (Boolean) through.invoke(hit));
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Armory's current hit failed: " + e);
            current = null;
            return null;
        }
    }

    /** Factors on what effort costs legs and arms, how fast strength returns and how far the sights sway; 1 changes nothing. */
    static void affect(ServerPlayer player, float legs, float arms, float back, float sway, int ticks) {
        call(affect, player, "oi", legs, arms, back, sway, 0F, ticks);
    }

    /** Pulls a gunner's shots off where it aims. */
    static void affect(Mob mob, float sway, float shake, int ticks) {
        call(affectMob, mob, "oi", sway, shake, ticks);
    }

    private static void call(Method method, Object... arguments) {
        try {
            method.invoke(null, arguments);
        } catch (ReflectiveOperationException e) {
            LOG.warning("Operator's Infirmary: Armory's " + method.getName() + " failed: " + e);
        }
    }
}
