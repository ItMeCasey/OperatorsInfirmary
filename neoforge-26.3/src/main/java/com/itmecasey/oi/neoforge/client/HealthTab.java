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
import java.lang.reflect.Method;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority; // core-bypass: Core cannot add to another mod's or the game's screen
import net.neoforged.neoforge.client.event.ScreenEvent; // core-bypass: Core cannot add to another mod's or the game's screen
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot add to another mod's or the game's screen

/**
 * The Health tab on the left of the inventory, and inside Operator's Armory's Worn Gear screen.
 * Shows the body diagram, vitals, limb statuses, and carried gear/supply slots with drag-and-drop
 * (and click-to-heal) medical treatment.
 */
final class HealthTab {
    private static final String GEAR = "com.itmecasey.oa.client.GearScreen";
    private static final String GEAR_MENU = "com.itmecasey.oa.bench.GearMenu";
    private static final String GEAR_OWN = "com.itmecasey.oa.bench.GearMenu$Own";
    private static final int WIDE = 220;

    // Departures / Terminal charcoal + amber palette matching GearScreen
    private static final int BG_WELL = 0xFF141417;
    private static final int BG_HEADER = 0xFF18181C;
    private static final int BG_ROW = 0xFF1A1A1F;
    private static final int BG_ROW_HOVER = 0xFF232227;
    private static final int BORDER = 0xFF34343B;
    private static final int BORDER_SOFT = 0xFF28282E;
    private static final int AMBER = 0xFFE5A13B;
    private static final int AMBER_DIM = 0xFF6B5430;
    private static final int TEXT_BRIGHT = 0xFFF5F0E6;
    private static final int TEXT_MUTED = 0xFF9A9AA2;
    private static final int SCRIM_DIM = 0x80141417;
    private static final int SCRIM_DRAG = 0xA8141417;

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
    private static int usingSlot = -1;
    private static long from;
    private static int lasts;

    // Optional GearMenu reflection handles (loaded lazily, null if Armory absent)
    private static boolean gearReflectTried;
    private static Class<?> gearMenuClass;
    private static Class<?> gearOwnClass;
    private static Method hotbarMethod;
    private static Method showsInventoryMethod;
    private static Method ownThereMethod;
    private static Method ownGroupMethod;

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
        // Always restore the cursor if the screen closes mid-drag.
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Closing.class, event -> cancelDrag());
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
            if (releaseTab(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
                return;
            }
            if (click(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton(), false)) {
                event.setCanceled(true);
            }
        });
    }

    private static void ensureGearReflection() {
        if (gearReflectTried) {
            return;
        }
        gearReflectTried = true;
        try {
            gearMenuClass = Class.forName(GEAR_MENU);
            gearOwnClass = Class.forName(GEAR_OWN);
            hotbarMethod = gearMenuClass.getMethod("hotbar", int.class);
            showsInventoryMethod = gearMenuClass.getMethod("showsInventory");
            ownThereMethod = gearOwnClass.getMethod("there");
            ownGroupMethod = gearOwnClass.getMethod("group");
        } catch (ReflectiveOperationException | LinkageError e) {
            gearMenuClass = null;
        }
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
                startTreatment(screen, held, part, -1);
            }
        }
        return true; // nothing let go on the tab is ever thrown away
    }

    private static void startTreatment(Screen screen, ItemStack stack, Part part, int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Health health = Medical.health(player);
        BarelyCorePayloads.sendToServer(new TreatPayload(part == null ? -1 : part.ordinal(), slot));
        on = screen;
        using = stack.copy();
        usingPart = part;
        usingSlot = slot;
        from = player.level().getGameTime();
        lasts = Treatment.ticks(stack, health);
    }

    private static boolean running(Screen screen, ItemStack held) {
        LocalPlayer player = Minecraft.getInstance().player;
        return on == screen && player != null && held.getItem() == using.getItem() && player.level().getGameTime() - from < lasts + 5;
    }

    private static boolean runningSlot(Screen screen, int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        return on == screen && player != null && usingSlot == slot && player.level().getGameTime() - from < lasts + 5;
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
        boolean light = light(canvas);
        Panels.panel(canvas, left, top, WIDE, tall);
        write(canvas, Component.translatable("oi.health"), left + 7, top + 7, text);

        ItemStack held = window.getMenu().getCarried();
        boolean busy = held.getItem() instanceof OiItem && running(screen, held);
        content(canvas, player, health, running, held, busy, upper, light);
    }

    /** The standalone inventory drawer: figure, needs, effects and stacked limb rows. */
    private static void content(Canvas canvas, LocalPlayer player, Health health, List<Status> running, ItemStack held, boolean busy,
            int upper, boolean light) {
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
            y = top + 20 + upper + 3;
            canvas.fill(left + 7, y, left + WIDE - 6, y + 1, box);
            y += 4;
            for (Part part : Part.values()) {
                y = drawerRow(canvas, player, health, part, y, marked, holding, busy, light, text, muted, box, panel);
            }
        }
    }

    private static boolean light(Canvas canvas) {
        int panel = canvas.color(Color.PANEL);
        return ((panel >> 16 & 255) + (panel >> 8 & 255) + (panel & 255)) / 3 > 128;
    }

    // ---- Armory's Worn Gear screen Health tab: body diagram + limbs on the left, grouped gear/supplies + drag-to-heal on the right ----

    private static final int CELL = 18;
    private static final int DRAG_THRESHOLD_SQ = 16; // 4 px squared

    private record SlotBox(int menuSlot, int x, int y, boolean usableNow, boolean isMed) {
    }

    private record SlotGroup(String labelKey, List<Integer> slots) {
    }

    /** The slot picked by click-to-heal, or -1. */
    private static int picked = -1;
    /** Drag candidate state (pressed on a slot in the Health tab). */
    private static int dragSlot = -1;
    private static double dragStartX;
    private static double dragStartY;
    private static boolean dragActive;
    private static boolean cursorHidden;
    private static Screen dragScreen;

    /** Scroll offset in pixels for the Gear & Supplies panel. */
    private static int gearScroll;
    private static int gearContentH;
    private static int gearViewH;
    /** Filter toggle: false = show all gear slots, true = meds/food/drink only. */
    private static boolean medsOnly;

    /** Hitboxes recorded during the last drawTab frame. */
    private static final List<SlotBox> DRAWN_SLOTS = new ArrayList<>();
    private static int figWellX;
    private static int figWellY;
    private static int figWellW;
    private static int figWellH;
    private static int figDrawX;
    private static int figDrawY;
    private static int bodyPanelX;
    private static int bodyPanelW;
    private static int gearPanelX;
    private static int gearPanelW;
    private static int gearListTop;
    private static int gearListBottom;
    private static int filterBtnX;
    private static int filterBtnY;
    private static int filterBtnW;
    private static int filterBtnH;

    static void shown() {
        picked = -1;
        cancelDrag();
        gearScroll = 0;
    }

    static void cancelDrag() {
        dragSlot = -1;
        dragActive = false;
        dragScreen = null;
        setCursorHidden(false);
    }

    private static final int GLFW_CURSOR = 0x00033001;
    private static final int GLFW_CURSOR_NORMAL = 0x00034001;
    private static final int GLFW_CURSOR_HIDDEN = 0x00034002;
    private static java.lang.reflect.Method glfwSetInputMode;
    private static boolean glfwLookedUp;

    private static void setCursorHidden(boolean hide) {
        if (cursorHidden == hide) {
            return;
        }
        try {
            if (!glfwLookedUp) {
                glfwLookedUp = true;
                glfwSetInputMode = Class.forName("org.lwjgl.glfw.GLFW").getMethod("glfwSetInputMode", long.class, int.class, int.class);
            }
            var window = Minecraft.getInstance().getWindow();
            if (window != null && glfwSetInputMode != null) {
                glfwSetInputMode.invoke(null, window.handle(), GLFW_CURSOR, hide ? GLFW_CURSOR_HIDDEN : GLFW_CURSOR_NORMAL);
                cursorHidden = hide;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            cursorHidden = false;
        }
    }

    private static List<SlotGroup> collectGroups(AbstractContainerMenu menu, boolean filterMeds) {
        ensureGearReflection();
        List<Integer> hotbar = new ArrayList<>();
        List<Integer> rig = new ArrayList<>();
        List<Integer> backpack = new ArrayList<>();
        List<Integer> secure = new ArrayList<>();
        List<Integer> inventory = new ArrayList<>();

        boolean isGear = gearMenuClass != null && gearMenuClass.isInstance(menu);
        boolean showInv = true;
        if (isGear) {
            try {
                showInv = (boolean) showsInventoryMethod.invoke(menu);
            } catch (ReflectiveOperationException e) {
                showInv = true;
            }
        }

        int[] hotbarByKey = new int[9];
        java.util.Arrays.fill(hotbarByKey, -1);

        var slots = menu.slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            ItemStack stack = slot.getItem();
            boolean isMed = stack.getItem() instanceof OiItem && !OiItem.empty(stack);
            if (isGear) {
                try {
                    int hb = (int) hotbarMethod.invoke(menu, i);
                    if (hb >= 0 && hb < 9) {
                        hotbarByKey[hb] = i;
                        continue;
                    }
                    if (gearOwnClass.isInstance(slot)) {
                        boolean there = (boolean) ownThereMethod.invoke(slot);
                        if (!there) {
                            continue;
                        }
                        if (filterMeds && !isMed) {
                            continue;
                        }
                        int group = (int) ownGroupMethod.invoke(slot);
                        if (group == 0) {
                            rig.add(i);
                        } else if (group == 1) {
                            backpack.add(i);
                        } else if (group == 2) {
                            secure.add(i);
                        }
                        continue;
                    }
                    if (showInv && slot.container instanceof Inventory && slot.getContainerSlot() >= 9 && slot.getContainerSlot() < 36) {
                        if (!filterMeds || isMed) {
                            inventory.add(i);
                        }
                    }
                } catch (ReflectiveOperationException e) {
                    // fall back below
                }
            } else if (slot.container instanceof Inventory) {
                int cs = slot.getContainerSlot();
                if (cs >= 0 && cs < 9) {
                    hotbarByKey[cs] = i;
                } else if (cs >= 9 && cs < 36 && (!filterMeds || isMed)) {
                    inventory.add(i);
                }
            }
        }

        for (int hb : hotbarByKey) {
            if (hb >= 0) {
                ItemStack stack = slots.get(hb).getItem();
                boolean isMed = stack.getItem() instanceof OiItem && !OiItem.empty(stack);
                if (!filterMeds || isMed) {
                    hotbar.add(hb);
                }
            }
        }

        List<SlotGroup> groups = new ArrayList<>();
        if (!hotbar.isEmpty()) {
            groups.add(new SlotGroup("oi.health.group.hotbar", hotbar));
        }
        if (!rig.isEmpty()) {
            groups.add(new SlotGroup("oi.health.group.rig", rig));
        }
        if (!backpack.isEmpty()) {
            groups.add(new SlotGroup("oi.health.group.backpack", backpack));
        }
        if (!secure.isEmpty()) {
            groups.add(new SlotGroup("oi.health.group.secure", secure));
        }
        if (!inventory.isEmpty()) {
            groups.add(new SlotGroup("oi.health.group.inventory", inventory));
        }
        return groups;
    }

    private static boolean canFitAny(ItemStack stack, Health health) {
        if (!(stack.getItem() instanceof OiItem) || OiItem.empty(stack)) {
            return false;
        }
        boolean healable = !health.unhurt();
        if (Treatment.fits(stack, health, null, healable)) {
            return true;
        }
        for (Part part : Part.values()) {
            if (Treatment.fits(stack, health, part, healable)) {
                return true;
            }
        }
        return false;
    }

    private static boolean inFigureWell(double mx, double my) {
        return mx >= figWellX && mx < figWellX + figWellW && my >= figWellY && my < figWellY + figWellH;
    }

    private static Part limbAt(double mx, double my) {
        if (!OiConfig.limbs.get()) {
            return null;
        }
        Part part = Figure.at(figDrawX, figDrawY, mx, my);
        if (part != null) {
            return part;
        }
        if (mx >= bodyPanelX + 4 && mx < bodyPanelX + bodyPanelW - 4) {
            for (var row : ROWS.entrySet()) {
                if (my >= row.getValue()[0] && my < row.getValue()[1]) {
                    return row.getKey();
                }
            }
        }
        return null;
    }

    static void drawTab(Canvas canvas, int x, int y, int areaW, int areaH, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        Screen screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null) {
            return;
        }
        if (dragScreen != null && dragScreen != screen) {
            cancelDrag();
        }
        var slots = window.getMenu().slots;
        if (picked >= slots.size() || (picked >= 0 && (!(slots.get(picked).getItem().getItem() instanceof OiItem) || OiItem.empty(slots.get(picked).getItem())))) {
            picked = -1;
        }
        if (dragSlot >= slots.size() || (dragSlot >= 0 && (!(slots.get(dragSlot).getItem().getItem() instanceof OiItem) || OiItem.empty(slots.get(dragSlot).getItem())))) {
            cancelDrag();
        }
        if (dragSlot >= 0 && !dragActive) {
            double dx = mouseX - dragStartX;
            double dy = mouseY - dragStartY;
            if (dx * dx + dy * dy >= DRAG_THRESHOLD_SQ) {
                dragActive = true;
                setCursorHidden(true);
            }
        }

        Health health = Medical.health(player);
        boolean limbs = OiConfig.limbs.get();
        boolean needs = OiConfig.needs.get();
        boolean healable = !health.unhurt();

        // Active item is the dragged item while dragging, otherwise the picked item
        int activeSlot = dragActive && dragSlot >= 0 ? dragSlot : picked;
        ItemStack activeStack = activeSlot >= 0 && activeSlot < slots.size() ? slots.get(activeSlot).getItem() : ItemStack.EMPTY;
        boolean busy = !activeStack.isEmpty() && (running(screen, activeStack) || runningSlot(screen, activeSlot));
        boolean holding = activeStack.getItem() instanceof OiItem && !OiItem.empty(activeStack) && !busy;
        boolean wholeBody = holding && Treatment.fits(activeStack, health, null, healable);
        Set<Part> marked = EnumSet.noneOf(Part.class);
        if (holding && limbs) {
            for (Part part : Part.values()) {
                if (Treatment.fits(activeStack, health, part, healable)) {
                    marked.add(part);
                }
            }
        }

        // Hover target while dragging/holding
        Part hoveredLimb = holding ? limbAt(mouseX, mouseY) : null;
        boolean overBody = holding && (inFigureWell(mouseX, mouseY) || hoveredLimb != null);
        boolean validHover = holding && (wholeBody ? overBody : (hoveredLimb != null && marked.contains(hoveredLimb)));

        // Layout: Left body column (~276px) | 4px gap | Right gear & supplies column (~240px)
        bodyPanelX = x + 2;
        bodyPanelW = Math.min(276, Math.max(228, areaW - 246));
        gearPanelX = bodyPanelX + bodyPanelW + 4;
        gearPanelW = Math.max(180, x + areaW - 2 - gearPanelX);
        int panelTop = y + 2;
        int panelH = Math.max(230, areaH - 4);

        // ---- Left column: Body Diagram + Vitals + Limbs ----
        drawBox(canvas, bodyPanelX, panelTop, bodyPanelW, panelH, BG_HEADER, BORDER);

        figWellX = bodyPanelX + 5;
        figWellY = panelTop + 5;
        figWellW = 62;
        figWellH = 110;
        figDrawX = figWellX + 5;
        figDrawY = figWellY + 4;

        int figBorder = wholeBody ? (overBody ? AMBER : AMBER_DIM) : BORDER;
        drawBox(canvas, figWellX, figWellY, figWellW, figWellH, BG_WELL, figBorder);
        if (wholeBody && overBody) {
            canvas.fill(figWellX + 1, figWellY + 1, figWellX + figWellW - 1, figWellY + figWellH - 1, AMBER & 0xFFFFFF | 0x22000000);
        }
        if (limbs) {
            Figure.draw(canvas, figDrawX, figDrawY, health, TEXT_BRIGHT, false, false, wholeBody ? EnumSet.noneOf(Part.class) : marked);
            if (!wholeBody && hoveredLimb != null && marked.contains(hoveredLimb)) {
                canvas.fill(figWellX + 1, figWellY + 1, figWellX + figWellW - 1, figWellY + 2, AMBER);
            }
        }

        // Vitals & active statuses next to the figure
        int infoX = figWellX + figWellW + 7;
        int infoEdge = bodyPanelX + bodyPanelW - 6;
        int infoY = panelTop + 6;
        if (needs) {
            need(canvas, Glyph.ENERGY, 0xFFFFD246, "oi.hud.energy", health.energy(), infoX, infoEdge, infoY, BG_WELL, TEXT_BRIGHT);
            infoY += 12;
            need(canvas, Glyph.FLUID, 0xFF50AAFF, "oi.hud.hydration", health.hydration(), infoX, infoEdge, infoY, BG_WELL, TEXT_BRIGHT);
            infoY += 12;
        }
        canvas.fill(infoX, infoY, infoEdge, infoY + 1, BORDER_SOFT);
        infoY += 4;
        List<Status> statuses = Status.of(player, health);
        int statusLimit = figWellY + figWellH - 2;
        for (Status status : statuses) {
            if (infoY + 9 > statusLimit) {
                break;
            }
            canvas.glyphIn(status.icon(), infoX, infoY - 1, 9, 9, status.color());
            String name = canvas.font().plainSubstrByWidth(status.name().getString(), Math.max(20, infoEdge - infoX - 38));
            canvas.text(Component.literal(name), infoX + 12, infoY, TEXT_BRIGHT);
            if (status.ticks() >= 0) {
                writeRight(canvas, clock(status.ticks()), infoEdge, infoY, TEXT_MUTED);
            }
            infoY += 10;
            for (Component value : status.values()) {
                if (infoY + 8 > statusLimit) {
                    break;
                }
                String vText = canvas.font().plainSubstrByWidth(value.getString(), Math.max(20, infoEdge - infoX - 14));
                canvas.text(Component.literal(vText), infoX + 12, infoY - 1, TEXT_MUTED);
                infoY += 9;
            }
        }

        // Divider between upper body/vitals and limb rows
        int sepY = figWellY + figWellH + 3;
        canvas.fill(bodyPanelX + 5, sepY, bodyPanelX + bodyPanelW - 5, sepY + 1, BORDER_SOFT);

        // 7 compact limb rows
        ROWS.clear();
        List<Component> hoverTooltip = null;
        int rowY = sepY + 4;
        int rowH = 15;
        int rowLeft = bodyPanelX + 5;
        int rowRight = bodyPanelX + bodyPanelW - 5;
        int rowW = rowRight - rowLeft;
        if (limbs) {
            for (Part part : Part.values()) {
                boolean isMarked = marked.contains(part);
                boolean isHover = mouseX >= rowLeft && mouseX < rowRight && mouseY >= rowY && mouseY < rowY + rowH - 1;
                boolean isTargetHover = holding && ((wholeBody && isHover) || (isMarked && hoveredLimb == part));

                int bg = isTargetHover ? (AMBER & 0xFFFFFF | 0x45000000) : isMarked ? (AMBER & 0xFFFFFF | 0x24000000) : isHover ? BG_ROW_HOVER : BG_ROW;
                canvas.fill(rowLeft, rowY, rowRight, rowY + rowH - 1, bg);
                if (isTargetHover) {
                    canvas.outline(rowLeft, rowY, rowW, rowH - 1, AMBER);
                } else if (isMarked) {
                    canvas.fill(rowLeft, rowY, rowLeft + 2, rowY + rowH - 1, AMBER);
                } else {
                    canvas.fill(rowLeft, rowY, rowRight, rowY + 1, BORDER_SOFT);
                }

                // Part label
                Component partName = Component.translatable("oi.part." + part.key());
                int textColor = isTargetHover ? TEXT_BRIGHT : (holding && !wholeBody && !isMarked ? TEXT_MUTED : TEXT_BRIGHT);
                canvas.text(partName, rowLeft + 5, rowY + 3, textColor);

                // Inline injury glyphs (right of the part name, before the bar)
                int gx = rowLeft + 62;
                if (health.bleeding(part) == Health.HEAVY) {
                    canvas.glyphIn(Figure.HEAVY, gx, rowY + 3, 8, 8, 0xFFFF382C);
                    gx += 9;
                }
                if (health.broken(part)) {
                    canvas.glyphIn(Figure.FRACTURE, gx, rowY + 3, 8, 8, 0xFFFFBE50);
                    gx += 9;
                }
                if (health.bleeding(part) == Health.LIGHT) {
                    canvas.glyphIn(Figure.LIGHT, gx, rowY + 3, 8, 8, 0xFFFF745C);
                }

                // Health bar
                int barFrom = rowLeft + 92;
                int barTo = rowRight - 36;
                double lost = health.lost(part);
                canvas.fill(barFrom, rowY + 5, barTo, rowY + 9, BG_WELL);
                if (lost < 1) {
                    int fillW = (int) Math.round((barTo - barFrom) * (1 - lost));
                    canvas.fill(barFrom, rowY + 5, barFrom + fillW, rowY + 9, lost <= 0 ? 0xFF788490 : Figure.healthColor(lost));
                }

                // HP numbers
                double max = player.getMaxHealth() * part.share();
                long now = lost >= 1 ? 0 : Math.max(1, (long) Math.ceil(max * (1 - lost) - 1e-6));
                int hpColor = lost >= 1 ? 0xFFDE2E24 : lost >= .65 ? 0xFFFF5247 : textColor;
                writeRight(canvas, Component.literal(now + "/" + Math.round(max)), rowRight - 4, rowY + 3, hpColor);

                // Active treatment bar on this limb
                if (busy && usingPart == part) {
                    double done = Math.min(1, (player.level().getGameTime() - from) / (double) Math.max(1, lasts));
                    canvas.fill(rowLeft + 1, rowY + rowH - 3, rowLeft + 1 + (int) ((rowW - 2) * done), rowY + rowH - 1, AMBER);
                }

                if (isHover && !dragActive) {
                    List<Component> lines = new ArrayList<>();
                    lines.add(Component.literal(partName.getString() + " (" + now + "/" + Math.round(max) + ")"));
                    if (health.bleeding(part) == Health.HEAVY) {
                        lines.add(Component.literal("§c" + Component.translatable("oi.status.heavy_bleed").getString() + " — " + Component.translatable("oi.value.heavy_bleed").getString()));
                    }
                    if (health.broken(part)) {
                        lines.add(Component.literal("§e" + Component.translatable("oi.status.fracture").getString() + " — " + Component.translatable("oi.value." + (part.leg() ? "leg" : "arm")).getString()));
                    }
                    if (health.bleeding(part) == Health.LIGHT) {
                        lines.add(Component.literal("§c" + Component.translatable("oi.status.light_bleed").getString() + " " + clock((int) health.get("bleed_ticks." + part.key())).getString()));
                    }
                    hoverTooltip = lines;
                }

                ROWS.put(part, new int[] {rowY, rowY + rowH});
                rowY += rowH;
            }
        }

        // Bottom status/hint strip inside left column
        int hintY = panelTop + panelH - 15;
        int hintH = 12;
        canvas.fill(rowLeft, hintY, rowRight, hintY + hintH, BG_WELL);
        if (holding) {
            Component hint;
            int borderColor;
            if (validHover) {
                hint = wholeBody
                        ? Component.translatable("oi.health.hint.use", activeStack.getHoverName())
                        : Component.translatable("oi.health.hint.use_on", activeStack.getHoverName(), Component.translatable("oi.part." + hoveredLimb.key()));
                borderColor = AMBER;
            } else if (wholeBody) {
                hint = Component.translatable("oi.health.hint.body");
                borderColor = AMBER_DIM;
            } else if (!marked.isEmpty()) {
                hint = Component.translatable("oi.health.hint.drag");
                borderColor = AMBER_DIM;
            } else {
                hint = Component.translatable("oi.health.hint.none");
                borderColor = BORDER;
            }
            canvas.outline(rowLeft, hintY, rowW, hintH, borderColor);
            String shown = canvas.font().plainSubstrByWidth(hint.getString(), rowW - 8);
            canvas.text(Component.literal(shown), rowLeft + 4, hintY + 2, validHover ? AMBER : TEXT_MUTED);
        } else if (busy) {
            double done = Math.min(1, (player.level().getGameTime() - from) / (double) Math.max(1, lasts));
            canvas.outline(rowLeft, hintY, rowW, hintH, AMBER_DIM);
            canvas.fill(rowLeft + 1, hintY + 1, rowLeft + 1 + (int) ((rowW - 2) * done), hintY + hintH - 1, AMBER & 0xFFFFFF | 0x45000000);
            String shown = canvas.font().plainSubstrByWidth(using.getHoverName().getString(), rowW - 8);
            canvas.text(Component.literal(shown), rowLeft + 4, hintY + 2, TEXT_BRIGHT);
        } else {
            double totalMax = player.getMaxHealth();
            double totalNow = Math.max(0, Math.round(health.vital() * totalMax));
            canvas.outline(rowLeft, hintY, rowW, hintH, BORDER_SOFT);
            canvas.text(Component.literal("HP " + (int) totalNow + "/" + (int) Math.round(totalMax)), rowLeft + 4, hintY + 2, TEXT_MUTED);
            writeRight(canvas, Component.literal(health.injuries() == 0 ? "OK" : health.injuries() + " INJ"), rowRight - 4, hintY + 2,
                    health.injuries() == 0 ? 0xFF78C884 : 0xFFFF745C);
        }

        // ---- Right column: Gear & Supplies panel ----
        drawBox(canvas, gearPanelX, panelTop, gearPanelW, panelH, BG_HEADER, BORDER);
        int headerY = panelTop + 2;
        int headerH = 13;
        canvas.fill(gearPanelX + 1, headerY, gearPanelX + gearPanelW - 1, headerY + headerH, BG_WELL);
        canvas.fill(gearPanelX + 1, headerY, gearPanelX + 3, headerY + headerH, AMBER);
        canvas.text(Component.translatable("oi.health.gear"), gearPanelX + 7, headerY + 3, TEXT_BRIGHT);

        // Filter toggle pill: [ALL] / [MEDS]
        Component filterLabel = Component.translatable(medsOnly ? "oi.health.filter.meds" : "oi.health.filter.all");
        filterBtnW = Math.max(30, canvas.textWidth(filterLabel) + 8);
        filterBtnH = 11;
        filterBtnX = gearPanelX + gearPanelW - filterBtnW - 3;
        filterBtnY = headerY + 1;
        boolean filterHover = mouseX >= filterBtnX && mouseX < filterBtnX + filterBtnW && mouseY >= filterBtnY && mouseY < filterBtnY + filterBtnH;
        canvas.fill(filterBtnX, filterBtnY, filterBtnX + filterBtnW, filterBtnY + filterBtnH, medsOnly ? (AMBER & 0xFFFFFF | 0x35000000) : (filterHover ? BG_ROW_HOVER : BG_ROW));
        canvas.outline(filterBtnX, filterBtnY, filterBtnW, filterBtnH, medsOnly ? AMBER : (filterHover ? AMBER_DIM : BORDER));
        canvas.text(filterLabel, filterBtnX + (filterBtnW - canvas.textWidth(filterLabel)) / 2, filterBtnY + 2, medsOnly ? AMBER : TEXT_MUTED);

        gearListTop = headerY + headerH + 3;
        gearListBottom = panelTop + panelH - 3;
        gearViewH = Math.max(18, gearListBottom - gearListTop);

        List<SlotGroup> groups = collectGroups(window.getMenu(), medsOnly);
        int innerLeft = gearPanelX + 5;
        int cols = Math.max(9, (gearPanelW - 13) / CELL);
        int gridW = cols * CELL;

        // Calculate total height for scrolling
        int contentH = 0;
        for (SlotGroup group : groups) {
            int rows = (group.slots().size() + cols - 1) / cols;
            contentH += 11 + rows * CELL + 3;
        }
        gearContentH = contentH;
        int maxScroll = Math.max(0, gearContentH - gearViewH);
        if (gearScroll > maxScroll) {
            gearScroll = maxScroll;
        }
        if (gearScroll < 0) {
            gearScroll = 0;
        }

        DRAWN_SLOTS.clear();
        int curY = gearListTop - gearScroll;
        for (SlotGroup group : groups) {
            // Group header strip
            if (curY >= gearListTop && curY + 10 <= gearListBottom) {
                canvas.fill(innerLeft, curY, innerLeft + gridW, curY + 10, BG_ROW);
                canvas.fill(innerLeft, curY, innerLeft + 2, curY + 10, AMBER_DIM);
                Component gLabel = Component.translatable(group.labelKey());
                canvas.text(gLabel, innerLeft + 5, curY + 1, TEXT_BRIGHT);
                long usedCount = group.slots().stream().filter(s -> !slots.get(s).getItem().isEmpty()).count();
                writeRight(canvas, Component.literal(usedCount + "/" + group.slots().size()), innerLeft + gridW - 3, curY + 1, TEXT_MUTED);
            }
            curY += 11;

            int rowCount = (group.slots().size() + cols - 1) / cols;
            for (int r = 0; r < rowCount; r++) {
                if (curY >= gearListTop && curY + CELL <= gearListBottom) {
                    for (int c = 0; c < cols; c++) {
                        int idx = r * cols + c;
                        if (idx >= group.slots().size()) {
                            break;
                        }
                        int menuSlot = group.slots().get(idx);
                        int cellX = innerLeft + c * CELL;
                        int cellY = curY;
                        ItemStack stack = slots.get(menuSlot).getItem();
                        boolean isMed = stack.getItem() instanceof OiItem && !OiItem.empty(stack);
                        boolean usableNow = isMed && canFitAny(stack, health);
                        boolean isPicked = menuSlot == picked;
                        boolean isDraggingThis = dragActive && menuSlot == dragSlot;
                        boolean isHover = mouseX >= cellX && mouseX < cellX + CELL && mouseY >= cellY && mouseY < cellY + CELL;

                        // Slot background and border
                        canvas.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, BG_WELL);
                        int sBorder = isPicked || isDraggingThis ? AMBER : usableNow ? AMBER : isMed ? AMBER_DIM : (isHover ? BORDER : BORDER_SOFT);
                        canvas.outline(cellX, cellY, CELL - 1, CELL - 1, sBorder);

                        if (!stack.isEmpty()) {
                            canvas.item(stack, cellX + 1, cellY + 1);
                            canvas.itemDecorations(stack, cellX + 1, cellY + 1);
                            if (isDraggingThis) {
                                canvas.nextLayer();
                                canvas.fill(cellX + 1, cellY + 1, cellX + CELL - 2, cellY + CELL - 2, SCRIM_DRAG);
                            } else if (!isMed) {
                                canvas.nextLayer();
                                canvas.fill(cellX + 1, cellY + 1, cellX + CELL - 2, cellY + CELL - 2, SCRIM_DIM);
                            } else if (usableNow) {
                                // Tiny amber corner pip showing this item can be used right now
                                canvas.nextLayer();
                                canvas.fill(cellX + CELL - 4, cellY + 2, cellX + CELL - 2, cellY + 4, AMBER);
                            }
                            if (runningSlot(screen, menuSlot)) {
                                double done = Math.min(1, (player.level().getGameTime() - from) / (double) Math.max(1, lasts));
                                canvas.nextLayer();
                                canvas.fill(cellX + 1, cellY + CELL - 3, cellX + 1 + (int) ((CELL - 3) * done), cellY + CELL - 1, AMBER);
                            }
                        }

                        DRAWN_SLOTS.add(new SlotBox(menuSlot, cellX, cellY, usableNow, isMed));
                        if (isHover && !dragActive && !stack.isEmpty()) {
                            hoverTooltip = List.of(stack.getHoverName());
                        }
                    }
                }
                curY += CELL;
            }
            curY += 3;
        }

        // Scrollbar when content overflows
        if (maxScroll > 0) {
            int trackX = gearPanelX + gearPanelW - 5;
            int trackH = gearViewH;
            canvas.fill(trackX, gearListTop, trackX + 3, gearListTop + trackH, BG_WELL);
            int thumbH = Math.max(14, trackH * gearViewH / Math.max(1, gearContentH));
            int thumbY = gearListTop + (int) ((trackH - thumbH) * (gearScroll / (double) maxScroll));
            canvas.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, AMBER);
        }

        // Dragged item floating under cursor
        if (dragActive && dragSlot >= 0 && dragSlot < slots.size()) {
            ItemStack dragged = slots.get(dragSlot).getItem();
            if (!dragged.isEmpty()) {
                canvas.nextLayer();
                int ix = mouseX - 8;
                int iy = mouseY - 8;
                canvas.fill(ix - 2, iy - 2, ix + 18, iy + 18, BG_WELL & 0xFFFFFF | 0xD0000000);
                canvas.outline(ix - 2, iy - 2, 20, 20, validHover ? 0xFF78E08F : AMBER);
                canvas.item(dragged, ix, iy);
                canvas.itemDecorations(dragged, ix, iy);
            }
        } else if (hoverTooltip != null) {
            canvas.tooltip(hoverTooltip, mouseX, mouseY);
        }
    }

    /** Scroll handler for Gear & Supplies panel inside Armory's Health tab. */
    static void scrollTab(int x, int y, int areaW, int areaH, double mouseX, double mouseY, double amount) {
        if (mouseX < gearPanelX || mouseX >= gearPanelX + gearPanelW || mouseY < gearListTop || mouseY >= gearListBottom) {
            return;
        }
        int maxScroll = Math.max(0, gearContentH - gearViewH);
        if (maxScroll <= 0) {
            return;
        }
        int step = amount > 0 ? -CELL : CELL;
        gearScroll = Math.clamp(gearScroll + step, 0, maxScroll);
    }

    /** Left press inside Armory's Health tab: toggle filter, begin drag on a med slot, or apply picked med to a limb. */
    static void clickTab(int x, int y, int areaW, int areaH, double mouseX, double mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        Screen screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null) {
            return;
        }
        // Filter toggle button
        if (mouseX >= filterBtnX && mouseX < filterBtnX + filterBtnW && mouseY >= filterBtnY && mouseY < filterBtnY + filterBtnH) {
            medsOnly = !medsOnly;
            gearScroll = 0;
            return;
        }
        // Check if pressed on a drawn gear slot
        for (SlotBox box : DRAWN_SLOTS) {
            if (mouseX >= box.x() && mouseX < box.x() + CELL && mouseY >= box.y() && mouseY < box.y() + CELL) {
                if (box.isMed()) {
                    dragSlot = box.menuSlot();
                    dragStartX = mouseX;
                    dragStartY = mouseY;
                    dragActive = false;
                    dragScreen = screen;
                } else {
                    picked = -1;
                }
                return;
            }
        }
        // Otherwise, click-to-heal using already picked item
        var slots = window.getMenu().slots;
        if (picked < 0 || picked >= slots.size()) {
            return;
        }
        ItemStack held = slots.get(picked).getItem();
        if (!(held.getItem() instanceof OiItem) || OiItem.empty(held) || running(screen, held) || runningSlot(screen, picked)) {
            return;
        }
        Health health = Medical.health(player);
        boolean healable = !health.unhurt();
        boolean wholeBody = Treatment.fits(held, health, null, healable);
        Part part = limbAt(mouseX, mouseY);
        if (wholeBody && (inFigureWell(mouseX, mouseY) || part != null)) {
            startTreatment(screen, held, null, picked);
        } else if (part != null && Treatment.fits(held, health, part, healable)) {
            startTreatment(screen, held, part, picked);
        }
    }

    /** Global release hook to complete a drag-and-drop (or short click) started on Armory's Health tab. */
    private static boolean releaseTab(Screen screen, double mouseX, double mouseY, int button) {
        if (dragSlot < 0 || dragScreen != screen) {
            return false;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            cancelDrag();
            return true;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int slot = dragSlot;
        boolean wasDrag = dragActive;
        cancelDrag();

        LocalPlayer player = Minecraft.getInstance().player;
        if (!(screen instanceof AbstractContainerScreen<?> window) || player == null) {
            return true;
        }
        var slots = window.getMenu().slots;
        if (slot < 0 || slot >= slots.size()) {
            return true;
        }
        ItemStack stack = slots.get(slot).getItem();
        if (!(stack.getItem() instanceof OiItem) || OiItem.empty(stack)) {
            return true;
        }
        Health health = Medical.health(player);
        boolean healable = !health.unhurt();
        boolean wholeBody = Treatment.fits(stack, health, null, healable);

        if (!wasDrag) {
            // Short click without dragging: keep click-to-heal behavior
            if (slot == picked && wholeBody && !running(screen, stack) && !runningSlot(screen, slot)) {
                startTreatment(screen, stack, null, slot);
            } else {
                picked = slot;
            }
            return true;
        }

        // Drag release: drop onto body well or limb row to heal!
        if (running(screen, stack) || runningSlot(screen, slot)) {
            return true;
        }
        Part part = limbAt(mouseX, mouseY);
        if (wholeBody && (inFigureWell(mouseX, mouseY) || part != null)) {
            startTreatment(screen, stack, null, slot);
            picked = slot;
        } else if (part != null && Treatment.fits(stack, health, part, healable)) {
            startTreatment(screen, stack, part, slot);
            picked = slot;
        }
        return true;
    }

    private static void drawBox(Canvas canvas, int x, int y, int w, int h, int fill, int border) {
        canvas.fill(x, y, x + w, y + h, fill);
        canvas.outline(x, y, w, h, border);
    }

    private static int drawerRow(Canvas canvas, LocalPlayer player, Health health, Part part, int y, Set<Part> marked, boolean holding,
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
