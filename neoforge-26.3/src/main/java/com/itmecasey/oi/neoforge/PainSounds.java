package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** What a hurt player is heard to do, by themselves and by those near. The heartbeat is the client's own. */
public final class PainSounds {
    private static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();
    private static final Map<ServerPlayer, Waits> WAITS = new WeakHashMap<>();

    /** Ticks until each kind of sound may be heard again. */
    private static final class Waits {
        int hit;
        int groan;
        int step;
        int breath;
    }

    private PainSounds() {
    }

    static void register() {
        List<Entry<SoundEvent>> entries = new ArrayList<>();
        for (String name : new String[] {"hurt_grunt", "hurt_gasp", "broken_groan", "limp", "heartbeat", "breath_ragged"}) {
            entries.add(new Entry<>(ModInfo.ID, name, id -> {
                SoundEvent sound = SoundEvent.createVariableRangeEvent(id);
                SOUNDS.put(name, sound);
                return sound;
            }));
        }
        BarelyCoreRegistrations.registerAll(Registries.SOUND_EVENT, entries);
    }

    public static SoundEvent get(String name) {
        return SOUNDS.get(name);
    }

    /** A blow of this many half hearts has landed. */
    static void hit(ServerPlayer player, double damage) {
        Waits waits = WAITS.computeIfAbsent(player, p -> new Waits());
        if (waits.hit <= 0) {
            waits.hit = 12;
            play(player, damage < 5 ? "hurt_grunt" : "hurt_gasp", 1);
        }
    }

    static void tick(ServerPlayer player, Health health) {
        Waits waits = WAITS.computeIfAbsent(player, p -> new Waits());
        waits.hit--;
        waits.groan--;
        waits.step--;
        waits.breath--;
        // painkillers quiet what pain causes
        boolean pain = health.pain();
        boolean broken = health.anyBroken() || health.anyDestroyed();
        if (pain && broken && waits.groan <= 0) {
            // not at once: the blow that broke it already had its sound
            if (waits.groan > -20) {
                play(player, "broken_groan", .8F);
            }
            waits.groan = 160 + player.getRandom().nextInt(120);
        }
        boolean limping = health.legsBad() || health.lost(Part.LEFT_LEG) > .5 || health.lost(Part.RIGHT_LEG) > .5;
        if (limping && health.get("painless") <= 0 && player.onGround() && player.getKnownMovement().horizontalDistanceSqr() > .001 && waits.step <= 0) {
            waits.step = 26 + player.getRandom().nextInt(14);
            play(player, "limp", .5F);
        }
        boolean bleeding = health.bleedingAt(Health.LIGHT) || health.bleedingAt(Health.HEAVY);
        double left = OiConfig.limbs.get() ? health.vital() : player.getHealth() / player.getMaxHealth();
        if ((bleeding || left < .4) && waits.breath <= 0) {
            waits.breath = 70 + player.getRandom().nextInt(30);
            play(player, "breath_ragged", .6F);
        }
    }

    private static void play(ServerPlayer player, String name, float loud) {
        float volume = (float) (OiConfig.painSoundVolume.get() * loud);
        if (!OiConfig.painSounds.get() || volume <= 0 || player.isSilent()) {
            return;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SOUNDS.get(name), SoundSource.PLAYERS,
                volume, .92F + player.getRandom().nextFloat() * .16F);
    }
}
