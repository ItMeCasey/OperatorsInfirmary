package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import com.itmecasey.oi.neoforge.PainSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ViewportEvent; // core-bypass: Core cannot move the camera
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot move the camera

/**
 * What being hurt looks and sounds like to the one it happens to: color draining and dark edges when low, blur after a blow to
 * the head, a slight blur and shake while in pain. Nothing says where a hit came from.
 */
final class PainView {
    private static final int DAZE = 60;

    private static double headLost;
    private static int daze;
    private static int beat;
    /** 0 while well, to 1 at the edge of death. */
    private static float low;
    private static boolean pain;

    private PainView() {
    }

    static void install() {
        BarelyCoreClient.tick(PainView::tick);
        BarelyCoreClient.hudLayer(Ids.id("pain_edges"), PainView::edges);
        // core-bypass: Core cannot move the camera
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, PainView::shake);
    }

    private static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            low = 0;
            pain = false;
            daze = 0;
            headLost = 0;
            return;
        }
        List<Identifier> wanted = new ArrayList<>();
        if (Medical.counts(player)) {
            Health health = Medical.health(player);
            double left = OiConfig.limbs.get() ? health.vital() : player.getHealth() / player.getMaxHealth();
            double from = OiConfig.lowHealthAt.get();
            low = (float) Math.max(0, Math.min(1, (from - left) / from));
            pain = health.pain();
            double head = health.lost(Part.HEAD);
            if (head > headLost + .02) {
                daze = DAZE;
            }
            headLost = head;
            if (low > 0) {
                add(wanted, "drain_", OiConfig.colorDrain.get() * (1 + low * 2));
            }
            if (daze > 0) {
                add(wanted, "daze_", OiConfig.headBlur.get() * 3 * daze / DAZE);
            } else if (pain) {
                add(wanted, "ache_", OiConfig.painBlur.get());
            }
            boolean bleeding = health.bleedingAt(Health.HEAVY);
            if ((low > 0 || bleeding) && --beat <= 0) {
                beat = (int) (24 - 12 * low);
                float volume = OiConfig.heartbeatVolume.get().floatValue();
                if (volume > 0) {
                    player.playSound(PainSounds.get("heartbeat"), volume * (.4F + .6F * low), 1);
                }
            }
        } else {
            low = 0;
            pain = false;
            headLost = 0;
            daze = 0;
        }
        if (daze > 0 && !minecraft.isPaused()) {
            daze--;
        }
        // the server's own list replaces this one when it changes, so it is kept right every tick
        List<Identifier> active = player.getActivePostEffects();
        active.removeIf(id -> ours(id) && !wanted.contains(id));
        for (Identifier id : wanted) {
            if (!active.contains(id)) {
                active.add(id);
            }
        }
    }

    private static boolean ours(Identifier id) {
        return id.getNamespace().equals("oi");
    }

    private static void add(List<Identifier> wanted, String name, double strength) {
        int level = (int) Math.min(3, Math.round(strength));
        if (level > 0) {
            wanted.add(Ids.id(name + level));
        }
    }

    /** Dark edges that pulse with the heart. */
    private static void edges(Canvas canvas, float partial) {
        LocalPlayer player = Minecraft.getInstance().player;
        double strength = OiConfig.darkEdges.get();
        if (player == null || low <= 0 || strength <= 0 || !Medical.counts(player)) {
            return;
        }
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        double pulse = .75 + .25 * Math.sin((player.tickCount + partial) * (.25 + .25 * low));
        double most = Math.min(1, low * strength * pulse) * 210;
        int bands = 20;
        int step = Math.max(1, Math.min(width, height) / 90);
        for (int i = 0; i < bands; i++) {
            double near = 1 - i / (double) bands;
            int color = (int) (most * near * near) << 24;
            int a = i * step;
            int b = a + step;
            canvas.fill(a, a, width - a, b, color);
            canvas.fill(a, height - b, width - a, height - a, color);
            canvas.fill(a, b, b, height - b, color);
            canvas.fill(width - b, b, width - a, height - b, color);
        }
    }

    private static void shake(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        double strength = OiConfig.painShake.get();
        if (player == null || !pain || strength <= 0 || Minecraft.getInstance().isPaused()) {
            return;
        }
        double time = player.tickCount + event.getPartialTick();
        float size = (float) (.18 * strength);
        event.setYaw(event.getYaw() + size * (float) (Math.sin(time * 1.3) + Math.sin(time * 3.1) * .5));
        event.setPitch(event.getPitch() + size * (float) (Math.sin(time * 1.7) + Math.sin(time * 2.3) * .5));
    }
}
