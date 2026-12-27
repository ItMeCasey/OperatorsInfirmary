package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Tuning;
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
import net.neoforged.bus.api.IEventBus; // core-bypass: RegisterClientExtensionsEvent lives on the mod event bus
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent; // core-bypass: Core cannot hide the game's hearts
import net.neoforged.neoforge.client.gui.VanillaGuiLayers; // core-bypass: Core cannot hide the game's hearts
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot hide the game's hearts

@Mod(value = ModInfo.ID, dist = Dist.CLIENT)
public final class OiClient {
    public OiClient(IEventBus modBus) {
        OiUseAnims.register(modBus);
        BarelyCoreClient.configScreen(ModInfo.ID);
        if (System.getenv("OI_TOUR") != null) {
            try {
                Class.forName("com.itmecasey.oi.neoforge.dev.Tour").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("OI_TOUR is set but the tour is not in this build (run with -PdevTools)", e);
            }
        }
        // under the health display
        PainView.install();
        LimpView.install(modBus);
        BarelyCoreClient.hudLayer(Ids.id("health"), (canvas, partial) -> Hud.draw(canvas));
        HealthTab.install();
        // sprinting is the client's to decide, so bad legs stop it here as well as on the server
        BarelyCoreClient.tick(minecraft -> {
            LocalPlayer player = minecraft.player;
            if (player != null && player.isSprinting() && Tuning.brokenLegStopsSprint.getAsBoolean() && Medical.counts(player) && Medical.health(player).legsBad()) {
                player.setSprinting(false);
            }
        });
        BarelyCoreClient.itemTooltip((stack, context, flag, lines) -> {
            if (stack.getItem() instanceof OiItem item && OiConfig.itemDetailsInTooltips.get()) {
                if (stack.isDamageableItem()) {
                    int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
                    lines.add(Component.translatable("oi.tooltip.uses", remaining + "/" + stack.getMaxDamage()));
                }
                lines.addAll(ViewerPages.lines(item.key()));
            }
        });
        // core-bypass: Core cannot hide the game's hearts
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Pre.class, event -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) && player != null && OiConfig.limbs.get() && OiConfig.hideHearts.get() && Medical.counts(player)) {
                event.setCanceled(true);
            }
        });
    }
}
