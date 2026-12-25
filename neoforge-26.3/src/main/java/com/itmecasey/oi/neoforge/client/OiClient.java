package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import com.itmecasey.oi.neoforge.OiItem;
import com.itmecasey.oi.neoforge.Specs;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist; // core-bypass: a client only entry point
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent; // core-bypass: Core cannot hide the game's hearts
import net.neoforged.neoforge.client.gui.VanillaGuiLayers; // core-bypass: Core cannot hide the game's hearts
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot hide the game's hearts

@Mod(value = ModInfo.ID, dist = Dist.CLIENT)
public final class OiClient {
    public OiClient() {
        BarelyCoreClient.configScreen(ModInfo.ID);
        BarelyCoreClient.hudLayer(Ids.id("health"), (canvas, partial) -> draw(canvas));
        BarelyCoreClient.itemTooltip((stack, context, flag, lines) -> {
            if (stack.getItem() instanceof OiItem item) {
                tooltip(Specs.get(item.key()), lines);
            }
        });
        // core-bypass: Core cannot hide the game's hearts
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Pre.class, event -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) && player != null && OiConfig.limbs.get() && Medical.counts(player)) {
                event.setCanceled(true);
            }
        });
    }

    private static void tooltip(ItemSpec spec, List<Component> lines) {
        if (spec.stops().contains("light_bleed")) {
            lines.add(Component.translatable("oi.tooltip.stops_light"));
        }
        if (spec.stops().contains("heavy_bleed")) {
            lines.add(Component.translatable("oi.tooltip.stops_heavy"));
        }
        if (spec.fixes()) {
            lines.add(Component.translatable("oi.tooltip.fixes"));
        }
        if (spec.kind().equals("surgery")) {
            lines.add(Component.translatable("oi.tooltip.restores"));
        }
        if (spec.get("heal") > 0) {
            lines.add(Component.translatable("oi.tooltip.heals", number(spec.get("heal"))));
        }
        if (spec.get("painless") > 0) {
            lines.add(Component.translatable("oi.tooltip.painless", time(spec.get("painless"))));
        }
        for (String key : new String[] {"energy", "hydration"}) {
            if (spec.get(key) != 0) {
                lines.add(Component.translatable("oi.tooltip." + key, (spec.get(key) > 0 ? "+" : "") + number(spec.get(key))));
            }
        }
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static String time(double ticks) {
        int seconds = (int) (ticks / 20);
        return seconds % 60 == 0 && seconds > 0 ? seconds / 60 + " min" : seconds + " s";
    }

    // ---- the HUD until the picked design is in ----

    private static final int[][] FIGURE = {{9, 0, 8, 8}, {6, 9, 14, 12}, {7, 22, 12, 7}, {0, 9, 5, 18}, {21, 9, 5, 18}, {7, 30, 5, 18}, {14, 30, 5, 18}};

    private static void draw(Canvas canvas) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !Medical.counts(player)) {
            return;
        }
        Health health = Medical.health(player);
        int x = 8;
        int y = 8;
        if (OiConfig.limbs.get()) {
            for (Part part : Part.values()) {
                int[] box = FIGURE[part.ordinal()];
                canvas.fill(x + box[0], y + box[1], box[2], box[3], color(health.left(part)));
                if (health.bleeding(part) > 0) {
                    canvas.fill(x + box[0], y + box[1], 3, 3, health.bleeding(part) == Health.HEAVY ? 0xFFFF2020 : 0xFFFF8080);
                }
                if (health.broken(part)) {
                    canvas.fill(x + box[0] + box[2] - 3, y + box[1], 3, 3, 0xFFFFFFFF);
                }
            }
        }
        if (OiConfig.needs.get()) {
            canvas.shadowText(Component.translatable("oi.hud.energy").append(" " + Math.round(health.energy())), x + 30, y + 4, 0xFFFFE08A);
            canvas.shadowText(Component.translatable("oi.hud.hydration").append(" " + Math.round(health.hydration())), x + 30, y + 16, 0xFF8AD0FF);
        }
    }

    private static int color(double left) {
        if (left <= 0) {
            return 0xFF101010;
        }
        int red = (int) Math.min(255, 510 * (1 - left));
        int green = (int) Math.min(200, 400 * left);
        return 0xFF000000 | red << 16 | green << 8 | 40;
    }
}
