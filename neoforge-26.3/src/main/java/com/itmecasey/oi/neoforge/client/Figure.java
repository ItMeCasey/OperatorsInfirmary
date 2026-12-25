package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;

/** The body as seven blocks, filled by damage, with its injuries on them. */
final class Figure {
    static final int WIDTH = 52;
    static final int HEIGHT = 102;
    static final int ACCENT = 0xFFBC861C;
    private static final int RED = 0xFFDE2E24;

    /** Left, top, right, bottom and the middle of each part's injuries, in the order of {@link Part}. */
    private static final int[][] BLOCKS = {{18, 2, 34, 18, 26, 10}, {14, 21, 38, 46, 26, 33}, {14, 49, 38, 60, 26, 55}, {41, 21, 48, 60, 45, 40},
            {4, 21, 11, 60, 8, 40}, {27, 63, 38, 99, 33, 81}, {14, 63, 25, 99, 20, 81}};

    static final Glyph LIGHT = Glyph.FLUID;
    static final Glyph HEAVY = new Glyph(ModInfo.ID, "heavy_bleed");
    static final Glyph FRACTURE = new Glyph(ModInfo.ID, "fracture");

    private Figure() {
    }

    /** The part whose block is at this spot of a figure drawn at x, y; null for none. */
    static Part at(int x, int y, double atX, double atY) {
        for (Part part : Part.values()) {
            int[] b = BLOCKS[part.ordinal()];
            if (atX >= x + b[0] - 1 && atX < x + b[2] + 1 && atY >= y + b[1] - 1 && atY < y + b[3] + 1) {
                return part;
            }
        }
        return null;
    }

    static int healthColor(double lost) {
        return lost < .35 ? mix(0xD6CC78, 0xE8C43C, lost / .35) : mix(0xE8C43C, 0xDE2E24, Math.min(1, (lost - .35) / .45));
    }

    private static int mix(int a, int b, double t) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255;
            int to = b >> shift & 255;
            out |= (int) Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }

    /** {@code line} is the outline's color; on the HUD it has a shadow. {@code marked} parts can take the held item. */
    static void draw(Canvas canvas, int x, int y, Health health, int line, boolean hud, boolean faint, Set<Part> marked) {
        int scale = Math.clamp((int) Minecraft.getInstance().getWindow().getGuiScale(), 2, 4);
        for (Part part : Part.values()) {
            String path = "textures/gui/body/" + scale + "x/" + part.key();
            double lost = health.lost(part);
            if (hud) {
                pushHalf(canvas);
                image(canvas, path + "_line.png", x, y, scale, faint ? 0x50000000 : 0xBF000000);
                pop(canvas);
            }
            if (lost > 0) {
                image(canvas, path + ".png", x, y, scale, lost >= 1 ? 0xFF26262A : healthColor(lost));
            }
            int color = marked.contains(part) ? ACCENT : lost >= 1 ? RED : faint ? line & 0xFFFFFF | 0x6E000000 : line;
            image(canvas, path + "_line.png", x, y, scale, color);
            if (marked.contains(part)) {
                int[] b = BLOCKS[part.ordinal()];
                canvas.outline(x + b[0] - 1, y + b[1] - 1, b[2] - b[0] + 2, b[3] - b[1] + 2, ACCENT);
            }
        }
        for (Part part : Part.values()) {
            List<Glyph> icons = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            if (health.bleeding(part) == Health.HEAVY) {
                icons.add(HEAVY);
                colors.add(0xFFFF382C);
            }
            if (health.broken(part)) {
                icons.add(FRACTURE);
                colors.add(0xFFFFBE50);
            }
            if (health.bleeding(part) == Health.LIGHT) {
                icons.add(LIGHT);
                colors.add(0xFFFF745C);
            }
            int[] b = BLOCKS[part.ordinal()];
            for (int i = 0; i < icons.size(); i++) {
                int left = x + b[4] - 3;
                int top = y + b[5] - 3 + Math.round((i - (icons.size() - 1) / 2F) * 9);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (dx != 0 || dy != 0) {
                            canvas.glyphIn(icons.get(i), left + dx, top + dy, 7, 7, 0xE6000000);
                        }
                    }
                }
                canvas.glyphIn(icons.get(i), left, top, 7, 7, colors.get(i));
            }
        }
    }

    private static void image(Canvas canvas, String path, int x, int y, int scale, int color) {
        canvas.image(ModInfo.ID, path, x - 25, y, HEIGHT, HEIGHT, HEIGHT * scale, color);
    }

    /** Half a unit down and right, for shadows; {@link #pop} ends it. */
    static void pushHalf(Canvas canvas) {
        canvas.raw().pose().pushMatrix();
        canvas.raw().pose().translate(.5F, .5F);
    }

    static void pop(Canvas canvas) {
        canvas.raw().pose().popMatrix();
    }
}
