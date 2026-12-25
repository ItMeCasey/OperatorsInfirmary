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
        if (player == null || !Medical.counts(player)) {
            return;
        }
        Health health = Medical.health(player);
        List<Status> running = Status.of(player, health).stream().filter(Status::onHud).toList();
        if (OiConfig.limbs.get()) {
            boolean faint = health.unhurt() && running.isEmpty() && !health.bleedingAt(Health.LIGHT) && !health.bleedingAt(Health.HEAVY) && !health.anyBroken();
            Figure.draw(canvas, 10, 11, health, 0xFFE6E9EC, true, faint, Set.of());
        }
        if (OiConfig.needs.get()) {
            need(canvas, Glyph.ENERGY, 0xFFFFD246, health.energy(), 11);
            need(canvas, Glyph.FLUID, 0xFF50AAFF, health.hydration(), 23);
        }
        for (int i = 0; i < running.size(); i++) {
            icon(canvas, running.get(i).icon(), 66 + i % 3 * 12, 40 + i / 3 * 12, running.get(i).color());
        }
    }

    private static void need(Canvas canvas, Glyph glyph, int color, double value, int y) {
        icon(canvas, glyph, 66, y, color);
        canvas.shadowText(Component.literal(Long.toString(Math.round(value))), 78, y + 1, value < 25 ? 0xFFE0563C : 0xFFFFFFFF);
    }

    private static void icon(Canvas canvas, Glyph glyph, int x, int y, int color) {
        Figure.pushHalf(canvas);
        canvas.glyphIn(glyph, x, y, 9, 9, 0xC8000000);
        Figure.pop(canvas);
        canvas.glyphIn(glyph, x, y, 9, 9, color);
    }
}
