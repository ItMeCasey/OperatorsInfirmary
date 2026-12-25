package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.OiConfig;
import com.itmecasey.oi.neoforge.OiItem;
import com.itmecasey.oi.neoforge.TreatPayload;
import com.itmecasey.oi.neoforge.Treatment;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority; // core-bypass: Core cannot add to another mod's or the game's screen
import net.neoforged.neoforge.client.event.ScreenEvent; // core-bypass: Core cannot add to another mod's or the game's screen
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot add to another mod's or the game's screen

/**
 * The Health tab on the left of Armory's worn gear window and of the inventory. Medicine taken on the cursor
 * and let go on a part is used there.
 */
final class HealthTab {
    private static final String GEAR = "com.itmecasey.oa.client.GearScreen";
    private static final int WIDE = 220;

    private static boolean open;
    /** Where the drawer and its parts were last drawn. */
    private static int left;
    private static int top;
    private static int tall;
    private static final Map<Part, int[]> ROWS = new EnumMap<>(Part.class);
    /** The treatment the server was asked for, to draw its time running. */
    private static Screen on;
    private static ItemStack using = ItemStack.EMPTY;
    private static Part usingPart;
    private static long from;
    private static int lasts;

    private HealthTab() {
    }

    /** Armory's gear window has a place for hydration and leaves the number to us. */
    private static void hydration() {
        try {
            IntSupplier ours = () -> {
                LocalPlayer player = Minecraft.getInstance().player;
                return player != null && OiConfig.needs.get() && Medical.counts(player) ? (int) Math.round(Medical.health(player).hydration()) : -1;
            };
            Class.forName(GEAR).getField("hydration").set(null, ours);
        } catch (ReflectiveOperationException | LinkageError e) {
            // no Armory, or one without the place
        }
    }

    static void install() {
        hydration();
        // core-bypass: Core cannot add to another mod's or the game's screen
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Foreground.class, HealthTab::render);
        // the foreground is over the window and its slots and under the stack on the cursor
        // ahead of others, so that a click on the tab is nobody else's
        // core-bypass: Core cannot add to another mod's or the game's screen
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ScreenEvent.MouseButtonPressed.Pre.class, event -> {
            if (click(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton(), true)) {
                event.setCanceled(true);
            }
        });
        // core-bypass: Core cannot add to another mod's or the game's screen
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ScreenEvent.MouseButtonReleased.Pre.class, event -> {
            if (click(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton(), false)) {
                event.setCanceled(true);
            }
        });
    }

    private static AbstractContainerScreen<?> window(Screen screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null || !Medical.counts(player)) {
            return null;
        }
        boolean ours = screen.getClass().getName().equals(GEAR) || screen instanceof InventoryScreen;
        return ours ? window : null;
    }

    private static boolean inTab(AbstractContainerScreen<?> window, double x, double y) {
        int tabX = window.getLeftPos() - 19;
        int tabY = window.getTopPos() + 8;
        return x >= tabX && x < tabX + 19 && y >= tabY && y < tabY + 22;
    }

    private static boolean click(Screen screen, double x, double y, int button, boolean pressed) {
        AbstractContainerScreen<?> window = window(screen);
        if (window == null) {
            return false;
        }
        if (inTab(window, x, y)) {
            if (pressed && button == 0) {
                open = !open;
            }
            return true;
        }
        if (!open || x < left || x >= left + WIDE || y < top || y >= top + tall) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack held = window.getMenu().getCarried();
        if (button == 0 && held.getItem() instanceof OiItem && !running(screen, held)) {
            Health health = Medical.health(player);
            Part part = Figure.at(left + 9, top + 21, x, y);
            for (var row : ROWS.entrySet()) {
                if (y >= row.getValue()[0] && y < row.getValue()[1]) {
                    part = row.getKey();
                }
            }
            boolean healable = !health.unhurt();
            // an item that works anywhere needs no part
            if (Treatment.fits(held, health, null, healable)) {
                part = null;
            }
            if (Treatment.fits(held, health, part, healable)) {
                BarelyCorePayloads.sendToServer(new TreatPayload(part == null ? -1 : part.ordinal()));
                on = screen;
                using = held.copy();
                usingPart = part;
                from = player.level().getGameTime();
                lasts = Treatment.ticks(held, health);
            }
        }
        return true; // nothing let go on the tab is ever thrown away
    }

    private static boolean running(Screen screen, ItemStack held) {
        LocalPlayer player = Minecraft.getInstance().player;
        return on == screen && held.getItem() == using.getItem() && player.level().getGameTime() - from < lasts + 5;
    }

    private static void render(ScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> window = window(event.getScreen());
        if (window == null) {
            return;
        }
        Canvas canvas = Canvas.of(event.getGuiGraphics());
        canvas.nextLayer();
        int tabX = window.getLeftPos() - 19;
        int tabY = window.getTopPos() + 8;
        canvas.fill(tabX, tabY, tabX + 19, tabY + 22, canvas.color(Color.PANEL));
        canvas.fill(tabX, tabY, tabX + 19, tabY + 1, canvas.color(Color.ACCENT));
        canvas.glyphIn(Glyph.PLUS, tabX + 4, tabY + 5, 11, 11, canvas.color(Color.TEXT));
        if (open) {
            drawer(canvas, window, window);
        } else if (inTab(window, event.getMouseX(), event.getMouseY())) {
            canvas.tooltip(List.of(Component.translatable("oi.health")), event.getMouseX(), event.getMouseY());
        }
        canvas.finish();
    }

    private static void drawer(Canvas canvas, AbstractContainerScreen<?> window, Screen screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        Health health = Medical.health(player);
        List<Status> running = Status.of(player, health);
        boolean limbs = OiConfig.limbs.get();
        boolean needs = OiConfig.needs.get();
        int upper = 26 + running.stream().mapToInt(s -> 11 + 9 * s.values().size()).sum();
        upper = limbs ? Math.max(upper, Figure.HEIGHT + 4) : upper;
        int lower = 0;
        if (limbs) {
            for (Part part : Part.values()) {
                lower += 11 + 10 * injuries(health, part);
            }
        }
        tall = 20 + upper + 6 + lower + 4;
        left = Math.max(4, window.getLeftPos() - 20 - WIDE);
        top = Math.max(4, Math.min(window.getTopPos(), screen.height - 4 - tall));
        int text = canvas.color(Color.TEXT);
        int muted = canvas.color(Color.TEXT_MUTED);
        int box = canvas.color(Color.SLOT);
        int panel = canvas.color(Color.PANEL);
        boolean light = ((panel >> 16 & 255) + (panel >> 8 & 255) + (panel & 255)) / 3 > 128;
        Panels.panel(canvas, left, top, WIDE, tall);
        write(canvas, Component.translatable("oi.health"), left + 7, top + 7, text);

        ItemStack held = window.getMenu().getCarried();
        boolean busy = held.getItem() instanceof OiItem && running(screen, held);
        boolean holding = held.getItem() instanceof OiItem && !busy;
        Set<Part> marked = EnumSet.noneOf(Part.class);
        if (holding && limbs) {
            for (Part part : Part.values()) {
                if (Treatment.fits(held, health, part, !health.unhurt())) {
                    marked.add(part);
                }
            }
        }
        int x = left;
        int right = limbs ? left + 70 : left + 7;
        int edge = left + WIDE - 7;
        if (limbs) {
            Figure.draw(canvas, x + 9, top + 21, health, text, false, false, marked);
        }
        int y = top + 21;
        if (needs) {
            need(canvas, Glyph.ENERGY, tone(0xFFFFD246, light), "oi.hud.energy", health.energy(), right, edge, y, box, text);
            y += 11;
            need(canvas, Glyph.FLUID, tone(0xFF50AAFF, light), "oi.hud.hydration", health.hydration(), right, edge, y, box, text);
            y += 11;
        }
        y += 4;
        for (Status status : running) {
            canvas.glyphIn(status.icon(), right, y - 1, 9, 9, tone(status.color(), light));
            write(canvas, status.name(), right + 12, y, text);
            if (status.ticks() >= 0) {
                writeRight(canvas, clock(status.ticks()), edge, y, text);
            }
            y += 11;
            for (Component value : status.values()) {
                write(canvas, value, right + 12, y - 1, muted);
                y += 9;
            }
        }

        ROWS.clear();
        if (limbs) {
            y = top + 20 + upper + 3;
            canvas.fill(left + 7, y, left + WIDE - 6, y + 1, box);
            y += 4;
            for (Part part : Part.values()) {
                y = row(canvas, player, health, part, y, marked, holding, busy, light, text, muted, box, panel);
            }
        }
    }

    private static int row(Canvas canvas, LocalPlayer player, Health health, Part part, int y, Set<Part> marked, boolean holding,
            boolean busy, boolean light, int text, int muted, int box, int panel) {
        int edge = left + WIDE - 7;
        int start = y;
        if (marked.contains(part)) {
            canvas.fill(left + 4, y - 2, left + WIDE - 3, y + 10 + 10 * injuries(health, part), Figure.ACCENT & 0xFFFFFF | 0x45000000);
        }
        write(canvas, Component.translatable("oi.part." + part.key()), left + 7, y, text);
        double lost = health.lost(part);
        canvas.fill(left + 76, y + 2, left + 174, y + 6, box);
        if (lost < 1) {
            canvas.fill(left + 76, y + 2, left + 76 + (int) Math.round(98 * (1 - lost)), y + 6, lost <= 0 ? 0xFF788490 : Figure.healthColor(lost));
        }
        double max = player.getMaxHealth() * part.share;
        long now = lost >= 1 ? 0 : Math.max(1, (long) Math.ceil(max * (1 - lost) - 1e-6));
        writeRight(canvas, Component.literal(now + "/" + Math.round(max)), edge, y, lost >= .65 ? tone(0xFFFF382C, light) : text);
        y += 11;
        if (health.bleeding(part) == Health.HEAVY) {
            y = injury(canvas, Figure.HEAVY, tone(0xFFFF382C, light), "heavy_bleed", Component.translatable("oi.value.heavy_bleed"), y, muted);
        }
        if (health.broken(part)) {
            y = injury(canvas, Figure.FRACTURE, tone(0xFFFFBE50, light), "fracture", Component.translatable("oi.value." + (part.leg() ? "leg" : "arm")), y, muted);
        }
        if (health.bleeding(part) == Health.LIGHT) {
            y = injury(canvas, Figure.LIGHT, tone(0xFFFF745C, light), "light_bleed", clock((int) health.get("bleed_ticks." + part.key())), y, muted);
        }
        if (busy && usingPart == part) {
            bar(canvas, player, y - 1, box);
        }
        if (holding && !marked.isEmpty() && !marked.contains(part)) {
            canvas.nextLayer();
            canvas.fill(left + 4, start - 1, left + WIDE - 3, y - 1, panel & 0xFFFFFF | 0x96000000);
        }
        ROWS.put(part, new int[] {start - 1, y - 1});
        if (busy && usingPart == null && part == Part.RIGHT_LEG) {
            bar(canvas, player, top + 16, box);
        }
        return y;
    }

    /** The use time running out. */
    private static void bar(Canvas canvas, LocalPlayer player, int y, int box) {
        double done = Math.min(1, (player.level().getGameTime() - from) / (double) lasts);
        canvas.fill(left + 7, y, left + WIDE - 6, y + 2, box);
        canvas.fill(left + 7, y, left + 7 + (int) ((WIDE - 13) * done), y + 2, Figure.ACCENT);
    }

    private static int injuries(Health health, Part part) {
        return (health.bleeding(part) > 0 ? 1 : 0) + (health.broken(part) ? 1 : 0);
    }

    private static int injury(Canvas canvas, Glyph icon, int color, String name, Component value, int y, int muted) {
        canvas.glyphIn(icon, left + 15, y - 2, 9, 9, color);
        write(canvas, Component.translatable("oi.status." + name), left + 27, y - 1, color);
        writeRight(canvas, value, left + WIDE - 7, y - 1, muted);
        return y + 10;
    }

    private static void need(Canvas canvas, Glyph icon, int color, String name, double value, int x, int edge, int y, int box, int text) {
        canvas.glyphIn(icon, x, y - 1, 9, 9, color);
        write(canvas, Component.translatable(name), x + 12, y, text);
        int from = x + 70;
        int to = edge - 22;
        canvas.fill(from, y + 2, to, y + 6, box);
        canvas.fill(from, y + 2, from + (int) Math.round((to - from) * value / 100), y + 6, color);
        writeRight(canvas, Component.literal(Long.toString(Math.round(value))), edge, y, value < 25 ? 0xFFC4241A : text);
    }

    /** Colors meant for the world are darkened on a light panel. */
    private static int tone(int color, boolean light) {
        if (!light) {
            return color;
        }
        return 0xFF000000 | (color >> 16 & 255) * 6 / 10 << 16 | (color >> 8 & 255) * 6 / 10 << 8 | (color & 255) * 6 / 10;
    }

    private static Component clock(int ticks) {
        int seconds = (ticks + 19) / 20;
        return Component.literal(seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60);
    }

    private static void write(Canvas canvas, Component line, int x, int y, int color) {
        canvas.text(line, x, y, color);
    }

    private static void writeRight(Canvas canvas, Component line, int edge, int y, int color) {
        canvas.text(line, edge - canvas.textWidth(line), y, color);
    }
}
