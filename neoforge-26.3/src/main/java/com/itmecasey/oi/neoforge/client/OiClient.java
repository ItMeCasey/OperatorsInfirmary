package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.compat.ViewerPages;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import com.itmecasey.oi.neoforge.OiItem;
import com.itmecasey.oi.neoforge.Specs;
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
        if (System.getenv("OI_TOUR") != null) {
            try {
                Class.forName("com.itmecasey.oi.neoforge.dev.Tour").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("OI_TOUR is set but the tour is not in this build (run with -PdevTools)", e);
            }
        }
        BarelyCoreClient.hudLayer(Ids.id("health"), (canvas, partial) -> draw(canvas));
        // sprinting is the client's to decide, so bad legs stop it here as well as on the server
        BarelyCoreClient.tick(minecraft -> {
            LocalPlayer player = minecraft.player;
            if (player != null && player.isSprinting() && Medical.counts(player) && Medical.health(player).legsBad()) {
                player.setSprinting(false);
            }
        });
        BarelyCoreClient.itemTooltip((stack, context, flag, lines) -> {
            if (stack.getItem() instanceof OiItem item) {
                lines.addAll(ViewerPages.lines(item.key()));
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
                fill(canvas, x + box[0], y + box[1], box[2], box[3], color(health.left(part)));
                if (health.bleeding(part) > 0) {
                    fill(canvas, x + box[0], y + box[1], 3, 3, health.bleeding(part) == Health.HEAVY ? 0xFFFF2020 : 0xFFFF8080);
                }
                if (health.broken(part)) {
                    fill(canvas, x + box[0] + box[2] - 3, y + box[1], 3, 3, 0xFFFFFFFF);
                }
            }
        }
        if (OiConfig.needs.get()) {
            canvas.shadowText(Component.translatable("oi.hud.energy").append(" " + Math.round(health.energy())), x + 30, y + 4, 0xFFFFE08A);
            canvas.shadowText(Component.translatable("oi.hud.hydration").append(" " + Math.round(health.hydration())), x + 30, y + 16, 0xFF8AD0FF);
        }
    }

    private static void fill(Canvas canvas, int x, int y, int width, int height, int color) {
        canvas.fill(x, y, x + width, y + height, color);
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
