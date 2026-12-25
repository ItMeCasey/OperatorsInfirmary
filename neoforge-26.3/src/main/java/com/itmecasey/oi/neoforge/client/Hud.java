package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** The top left corner: the figure, energy and hydration, and an icon for each thing running. */
final class Hud {
    private Hud() {
    }

    static void draw(Canvas canvas) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !Medical.counts(player) || !OiConfig.hudShow.get()) {
            return;
        }
        Health health = Medical.health(player);
        List<Status> running = Status.of(player, health).stream().filter(Status::onHud).toList();
        var pose = canvas.raw().pose();
        pose.pushMatrix();
        pose.translate(OiConfig.hudX.get(), OiConfig.hudY.get());
        pose.scale(OiConfig.hudScale.get().floatValue(), OiConfig.hudScale.get().floatValue());
        if (OiConfig.limbs.get() && OiConfig.hudFigure.get()) {
            boolean faint = health.unhurt() && running.isEmpty() && !health.bleedingAt(Health.LIGHT) && !health.bleedingAt(Health.HEAVY) && !health.anyBroken();
            if (!faint || !OiConfig.hideFigureWhenUnhurt.get()) {
                Figure.draw(canvas, 0, 0, health, 0xFFE6E9EC, true, faint, Set.of());
            }
        }
        // beside the figure, or in its place
        int beside = OiConfig.limbs.get() && OiConfig.hudFigure.get() ? 56 : 0;
        if (OiConfig.needs.get() && OiConfig.energyAndHydrationNumbers.get()) {
            need(canvas, Glyph.ENERGY, 0xFFFFD246, health.energy(), beside, 0);
            need(canvas, Glyph.FLUID, 0xFF50AAFF, health.hydration(), beside, 12);
        }
        if (OiConfig.effectIcons.get()) {
            for (int i = 0; i < running.size(); i++) {
                icon(canvas, running.get(i).icon(), beside + i % 3 * 12, 29 + i / 3 * 12, running.get(i).color());
            }
        }
        pose.popMatrix();
    }

    private static void need(Canvas canvas, Glyph glyph, int color, double value, int x, int y) {
        icon(canvas, glyph, x, y, color);
        canvas.shadowText(Component.literal(Long.toString(Math.round(value))), x + 12, y + 1, value < OiConfig.lowWarning.get() ? 0xFFE0563C : 0xFFFFFFFF);
    }

    private static void icon(Canvas canvas, Glyph glyph, int x, int y, int color) {
        Figure.pushHalf(canvas);
        canvas.glyphIn(glyph, x, y, 9, 9, 0xC8000000);
        Figure.pop(canvas);
        canvas.glyphIn(glyph, x, y, 9, 9, color);
    }
}
