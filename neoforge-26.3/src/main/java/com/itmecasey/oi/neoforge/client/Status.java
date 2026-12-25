package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.neoforge.Specs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** One thing running on the whole body: its icon, name, ticks left (below 0 for none) and what it does. */
record Status(Glyph icon, int color, Component name, int ticks, List<Component> values, boolean onHud) {
    private static final Glyph PAIN = new Glyph(ModInfo.ID, "pain");
    private static final Glyph PAINKILLER = new Glyph(ModInfo.ID, "painkiller");
    private static final Glyph PEN = new Glyph(ModInfo.ID, "pen");
    private static final Glyph AFTER = new Glyph(ModInfo.ID, "after");

    static List<Status> of(LocalPlayer player, Health health) {
        List<Status> out = new ArrayList<>();
        if (health.pain()) {
            out.add(new Status(PAIN, 0xFFFFDE5A, Component.translatable("oi.status.pain"), -1,
                    List.of(value("sway", "1.4"), value("use_time", "1.25")), true));
        }
        if (health.get("painless") > 0) {
            out.add(new Status(PAINKILLER, 0xFF82DCFF, Component.translatable("oi.status.painkiller"), (int) health.get("painless"),
                    List.of(value("no_pain")), true));
        }
        effect(out, player, MobEffects.POISON, "poison", 0xFF78D646);
        effect(out, player, MobEffects.WITHER, "wither", 0xFFB282D2);
        effect(out, player, MobEffects.HUNGER, "hunger", 0xFFC4A05A);
        effect(out, player, MobEffects.NAUSEA, "nausea", 0xFFD66EBE);
        for (String name : Specs.names()) {
            double on = health.get("on." + name);
            if (on > 0) {
                ItemSpec spec = Specs.get(name);
                out.add(new Status(PEN, 0xFF50E6D2, Component.translatable("item.oi." + name), (int) on, running(spec), spec.kind().equals("pen")));
            }
        }
        // a pen that only heals has no "on" time: it runs until its after-effect starts
        for (String name : Specs.names()) {
            ItemSpec spec = Specs.get(name);
            if (spec.kind().equals("pen") && spec.get("heal") > 0 && health.get("on." + name) <= 0 && health.get("wait." + name) > 0
                    && health.get("heal_ticks") > 0) {
                out.add(new Status(PEN, 0xFF50E6D2, Component.translatable("item.oi." + name), (int) health.get("heal_ticks"),
                        List.of(value("heals", text(spec.get("heal")))), true));
            }
        }
        if (health.get("splinted") > 0) {
            out.add(new Status(Figure.FRACTURE, 0xFFFFBE50, Component.translatable("item.oi.splint"), (int) health.get("splinted"),
                    List.of(value("walk", "85%")), false));
        }
        for (String name : Specs.names()) {
            double after = health.get("after." + name);
            if (after > 0) {
                out.add(new Status(AFTER, 0xFFFF8C3C, Component.translatable("oi.status.after", Component.translatable("item.oi." + name)), (int) after,
                        later(Specs.get(name).after()), true));
            }
        }
        return out;
    }

    private static void effect(List<Status> out, LocalPlayer player, Holder<MobEffect> effect, String name, int color) {
        MobEffectInstance instance = player.getEffect(effect);
        if (instance != null) {
            out.add(new Status(new Glyph(ModInfo.ID, name), color, effect.value().getDisplayName(),
                    instance.isInfiniteDuration() ? -1 : instance.getDuration(), List.of(), true));
        }
    }

    private static List<Component> running(ItemSpec spec) {
        List<Component> out = new ArrayList<>();
        Map<String, Double> n = spec.numbers();
        number(out, n, "speed");
        number(out, n, "stamina_use");
        number(out, n, "stamina_back");
        number(out, n, "aim_sway");
        number(out, n, "arms_use");
        if (n.containsKey("no_bleeding")) {
            out.add(value("no_bleeding"));
        }
        if (spec.immune().contains("minecraft:poison")) {
            out.add(value("no_poison"));
        }
        if (spec.immune().contains("minecraft:wither")) {
            out.add(value("no_wither"));
        }
        return out;
    }

    private static List<Component> later(Map<String, Double> n) {
        List<Component> out = new ArrayList<>();
        number(out, n, "stamina_back");
        number(out, n, "aim_sway");
        for (String key : new String[] {"energy", "hydration", "health_max"}) {
            if (n.getOrDefault(key, 0.0) != 0) {
                out.add(value(key, text(n.get(key))));
            }
        }
        return out;
    }

    private static void number(List<Component> out, Map<String, Double> numbers, String key) {
        if (numbers.containsKey(key)) {
            out.add(value(key, text(numbers.get(key))));
        }
    }

    private static String text(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static Component value(String key, Object... arguments) {
        return Component.translatable("oi.value." + key, arguments);
    }
}
