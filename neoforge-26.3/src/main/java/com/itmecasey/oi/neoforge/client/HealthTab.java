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
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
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
        ArmoryTab.install();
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
        boolean ours = screen.getClass().getName().equals(GEAR) && !ArmoryTab.installed() || screen instanceof InventoryScreen && OiConfig.healthTabOnInventory.get();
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
            if (pressed && button == InputConstants.MOUSE_BUTTON_LEFT) {
                open = !open;
            }
            return true;
        }
        if (!open || x < left || x >= left + WIDE || y < top || y >= top + tall) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack held = window.getMenu().getCarried();
        if (button == InputConstants.MOUSE_BUTTON_LEFT && held.getItem() instanceof OiItem && !running(screen, held)) {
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
                BarelyCorePayloads.sendToServer(new TreatPayload(part == null ? -1 : part.ordinal(), -1));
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
        boolean light = light(canvas);
        Panels.panel(canvas, left, top, WIDE, tall);
        write(canvas, Component.translatable("oi.health"), left + 7, top + 7, text);

        ItemStack held = window.getMenu().getCarried();
        boolean busy = held.getItem() instanceof OiItem && running(screen, held);
        content(canvas, player, health, running, held, busy, upper, 0, light);
    }

    /** The figure, needs, effects and parts, from {@code left} and {@code top}; the parts stand {@code beside} to the right of that, or under it. */
    private static void content(Canvas canvas, LocalPlayer player, Health health, List<Status> running, ItemStack held, boolean busy,
            int upper, int beside, boolean light) {
        boolean limbs = OiConfig.limbs.get();
        boolean needs = OiConfig.needs.get();
        int text = canvas.color(Color.TEXT);
        int muted = canvas.color(Color.TEXT_MUTED);
        int box = canvas.color(Color.SLOT);
        int panel = canvas.color(Color.PANEL);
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
            int home = left;
            if (beside > 0) {
                left += beside;
                y = top + 21;
            } else {
                y = top + 20 + upper + 3;
                canvas.fill(left + 7, y, left + WIDE - 6, y + 1, box);
                y += 4;
            }
            for (Part part : Part.values()) {
                y = row(canvas, player, health, part, y, marked, holding, busy, light, text, muted, box, panel);
            }
            left = home;
        }
    }

    private static boolean light(Canvas canvas) {
        int panel = canvas.color(Color.PANEL);
        return ((panel >> 16 & 255) + (panel >> 8 & 255) + (panel & 255)) / 3 > 128;
    }

    // ---- the tab on Armory's screen, which hides the slots: medicine is picked from a list, then put on a part

    private static final int CELL = 18;
    private static final int LIST_TOP = 126;
    private static final int LIST_WIDE = 12;
    private static final int PARTS = 228;

    /** The slot picked in the list, or -1. */
    private static int picked = -1;
    /** The slots the list was last drawn with. */
    private static final List<Integer> LISTED = new ArrayList<>();

    static void shown() {
        picked = -1;
    }

    static void drawTab(Canvas canvas, int x, int y, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        Screen screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null) {
            return;
        }
        Health health = Medical.health(player);
        var slots = window.getMenu().slots;
        LISTED.clear();
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i).getItem();
            if (stack.getItem() instanceof OiItem && !OiItem.empty(stack)) {
                LISTED.add(i);
            }
        }
        if (!LISTED.contains(picked)) {
            picked = -1;
        }
        left = x;
        top = y - 17;
        ItemStack held = picked < 0 ? ItemStack.EMPTY : slots.get(picked).getItem();
        boolean busy = !held.isEmpty() && running(screen, held);
        content(canvas, player, health, Status.of(player, health), held, busy, LIST_TOP, PARTS, light(canvas));
        List<Component> hover = null;
        for (int i = 0; i < LISTED.size(); i++) {
            int cellX = x + 7 + i % LIST_WIDE * CELL;
            int cellY = y + LIST_TOP + i / LIST_WIDE * CELL;
            ItemStack stack = slots.get(LISTED.get(i)).getItem();
            canvas.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, canvas.color(Color.SLOT));
            canvas.item(stack, cellX, cellY);
            canvas.itemDecorations(stack, cellX, cellY);
            if (LISTED.get(i) == picked) {
                canvas.outline(cellX - 1, cellY - 1, CELL + 1, CELL + 1, Figure.ACCENT);
            }
            if (mouseX >= cellX && mouseX < cellX + CELL && mouseY >= cellY && mouseY < cellY + CELL) {
                hover = List.of(stack.getHoverName());
            }
        }
        if (hover != null) {
            canvas.tooltip(hover, mouseX, mouseY);
        }
    }

    /** A click on the list picks; one on a part, or a second one on medicine that needs no part, uses it. */
    static void clickTab(int x, int y, double mouseX, double mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        Screen screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null) {
            return;
        }
        var slots = window.getMenu().slots;
        Part part = null;
        boolean again = false;
        int cellX = (int) Math.floor((mouseX - x - 7) / CELL);
        int cellY = (int) Math.floor((mouseY - y - LIST_TOP) / CELL);
        if (cellX >= 0 && cellX < LIST_WIDE && cellY >= 0 && cellY * LIST_WIDE + cellX < LISTED.size()) {
            int slot = LISTED.get(cellY * LIST_WIDE + cellX);
            again = slot == picked;
            picked = slot;
            if (!again) {
                return;
            }
        } else {
            if (OiConfig.limbs.get()) {
                part = Figure.at(x + 9, y + 4, mouseX, mouseY);
                if (mouseX >= x + PARTS) {
                    for (var row : ROWS.entrySet()) {
                        if (mouseY >= row.getValue()[0] && mouseY < row.getValue()[1]) {
                            part = row.getKey();
                        }
                    }
                }
            }
            if (part == null) {
                return;
            }
        }
        if (picked < 0 || picked >= slots.size()) {
            return;
        }
        ItemStack held = slots.get(picked).getItem();
        if (!(held.getItem() instanceof OiItem) || running(screen, held)) {
            return;
        }
        Health health = Medical.health(player);
        boolean healable = !health.unhurt();
        if (Treatment.fits(held, health, null, healable)) {
            part = null;
        }
        if (Treatment.fits(held, health, part, healable)) {
            BarelyCorePayloads.sendToServer(new TreatPayload(part == null ? -1 : part.ordinal(), picked));
            on = screen;
            using = held.copy();
            usingPart = part;
            from = player.level().getGameTime();
            lasts = Treatment.ticks(held, health);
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
        double max = player.getMaxHealth() * part.share();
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
