package com.itmecasey.oi.neoforge.dev;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Content;
import com.itmecasey.oi.neoforge.Medical;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * Development only. In a new flat world: hurts the player in real ways, uses items with the use key, looks at an enemy with
 * limbs and opens the recipe viewer's pages. Logs OI-TOUR lines, saves frames and quits.
 */
public final class Tour {
    private static final String WORLD = "oi_tour";
    private static final String MODE = System.getenv("OI_TOUR");

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean loading;
    private static boolean planned;
    private static int idle;
    private static int wait;
    private static int g;

    private Tour() {
    }

    public static void install() {
        BarelyCoreClient.tick(Tour::tick);
    }

    private static void tick(Minecraft minecraft) {
        if (minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (!loading) {
            createWorld(minecraft);
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && ++idle > 60) {
                planned = true;
                g = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                plan();
                wait = 5;
            }
        } else if (wait > 0) {
            wait--;
        } else {
            Step step = STEPS.poll();
            if (step != null) {
                step.action().run();
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void createWorld(Minecraft minecraft) {
        if (minecraft.gui.overlay() != null || minecraft.level != null || minecraft.gui.screen() == null || ++idle < 20) {
            return;
        }
        minecraft.options.pauseOnLostFocus = false;
        LevelStorageSource source = minecraft.getLevelSource();
        if (source.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
                access.deleteLevel();
            } catch (IOException e) {
                System.out.println("OI-TOUR could not delete the old world: " + e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL,
                new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
        loading = true;
        idle = 0;
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            Screenshot.grab(minecraft.gameDirectory, "oi_" + MODE + "_" + name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {
            });
            System.out.println("OI-TOUR shot " + name);
        });
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void command(int delay, String text) {
        then(delay, () -> onServer(player -> {
            MinecraftServer server = player.level().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withEntity(player), text);
        }));
    }

    private static String body(LivingEntity entity) {
        Health health = Medical.health(entity);
        StringBuilder out = new StringBuilder("hp=" + Math.round(entity.getHealth() * 10) / 10.0 + "/" + Math.round(entity.getMaxHealth()));
        for (Part part : Part.values()) {
            if (health.lost(part) > 0 || health.bleeding(part) > 0 || health.broken(part)) {
                out.append(' ').append(part.key()).append('=').append(Math.round(health.lost(part) * 100)).append('%')
                        .append(health.bleeding(part) > 0 ? " bleed" + health.bleeding(part) : "").append(health.broken(part) ? " broken" : "");
            }
        }
        return out.append(" energy=").append(Math.round(health.energy())).append(" water=").append(Math.round(health.hydration())).toString();
    }

    private static void log(int delay, String label) {
        then(delay, () -> onServer(player -> {
            System.out.println("OI-TOUR " + label + ": " + body(player) + " speed=" + player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
        }));
    }

    /** Puts an item in hand and holds the use key, as a player would. */
    private static void use(String name, int ticks) {
        then(5, () -> onServer(player -> player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Content.ITEMS.get(name)))));
        then(10, () -> Minecraft.getInstance().options.keyUse.setDown(true));
        then(ticks, () -> Minecraft.getInstance().options.keyUse.setDown(false));
        log(8, "after " + name);
    }

    private static void view(String category) {
        then(5, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        then(10, () -> {
            try {
                Class.forName("com.itmecasey.bei.client.ViewerFacade").getMethod("showCategories", List.class).invoke(null, List.of(category));
            } catch (ReflectiveOperationException e) {
                System.out.println("OI-TOUR viewer failed " + e);
            }
        });
        shot(20, category.replace(':', '_'));
        then(2, () -> Minecraft.getInstance().gui.setScreen(null));
    }

    private static void viewOther(String viewer) {
        for (boolean chests : new boolean[] {true, false}) {
            then(5, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
            then(10, () -> {
                if (viewer.equals("rei")) {
                    ReiOpen.open(chests);
                } else {
                    JeiOpen.open(chests);
                }
            });
            shot(30, viewer + (chests ? "_chests" : "_info"));
            then(2, () -> Minecraft.getInstance().gui.setScreen(null));
        }
    }

    private static void finish() {
        then(10, () -> {
            System.out.println("OI-TOUR done");
            Minecraft.getInstance().stop();
        });
    }

    /** The HUD and the Health tab: hurt, photographed, and a bandage put on the left arm. */
    private static void hud() {
        then(1, () -> {
            Minecraft.getInstance().getWindow().setWindowed(1920, 1080);
            Minecraft.getInstance().options.guiScale().set(2);
        });
        command(1, "time set noon");
        command(1, "gamerule spawn_mobs false");
        command(1, "tp @s 0.5 " + g + " 0.5 0 10");
        shot(30, "healthy");
        command(1, "oi heavybleed left_arm");
        command(1, "oi bleed head");
        command(1, "oi fracture left_leg");
        command(1, "oi hurt chest 6");
        command(1, "oi hurt right_arm 12");
        command(1, "oi needs 62 18");
        command(1, "effect give @s minecraft:poison 30");
        shot(10, "injured");
        if (net.neoforged.fml.ModList.get().isLoaded("oa")) {
            then(2, () -> onServer(player -> {
                try {
                    Class.forName("com.itmecasey.oa.bench.GearMenu").getMethod("open", ServerPlayer.class).invoke(null, player);
                } catch (ReflectiveOperationException e) {
                    System.out.println("OI-TOUR no gear window " + e);
                }
            }));
        } else {
            then(2, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        }
        shot(20, "closed_tab");
        then(2, () -> tab("open", true));
        shot(10, "tab");
        then(2, () -> onServer(player -> {
            player.containerMenu.setCarried(new ItemStack(Content.ITEMS.get("pressure_bandage")));
            player.containerMenu.broadcastChanges();
        }));
        shot(10, "drag");
        then(2, () -> {
            try {
                var screen = Minecraft.getInstance().gui.screen();
                System.out.println("OI-TOUR screen " + screen.getClass().getName() + " holding " + Minecraft.getInstance().player.containerMenu.getCarried());
                var click = Class.forName("com.itmecasey.oi.neoforge.client.HealthTab").getDeclaredMethod("click",
                        net.minecraft.client.gui.screens.Screen.class, double.class, double.class, int.class, boolean.class);
                click.setAccessible(true);
                click.invoke(null, screen, (double) ((int) tab("left", null) + 9 + 45), (double) ((int) tab("top", null) + 21 + 40), 0, false);
            } catch (ReflectiveOperationException e) {
                System.out.println("OI-TOUR click failed " + e);
            }
        });
        shot(20, "using");
        log(200, "after the drag");
        shot(2, "treated");
        then(2, () -> Minecraft.getInstance().gui.setScreen(null));
        finish();
    }

    /** Reads, or with a value sets, one of the Health tab's own fields. */
    private static Object tab(String name, Object value) {
        try {
            var field = Class.forName("com.itmecasey.oi.neoforge.client.HealthTab").getDeclaredField(name);
            field.setAccessible(true);
            if (value != null) {
                field.set(null, value);
            }
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void plan() {
        if ("hud".equals(MODE)) {
            hud();
            return;
        }
        command(1, "time set noon");
        command(1, "gamerule spawn_mobs false");
        command(1, "tp @s 0.5 " + g + " 0.5 0 10");
        command(1, "give @s minecraft:cobblestone");
        log(20, "start");
        shot(5, "start");
        // a fall
        command(5, "tp @s 0.5 " + (g + 9) + " 0.5");
        log(60, "after a 9 block fall");
        command(1, "oi reset");
        // a zombie's blows
        command(5, "summon minecraft:zombie 0.5 " + g + " 2");
        log(100, "after a zombie");
        command(1, "kill @e[type=minecraft:zombie]");
        command(1, "oi reset");
        command(5, "damage @s 6 minecraft:magic");
        log(10, "after 6 magic");
        command(1, "oi reset");
        command(30, "damage @s 8 minecraft:explosion");
        log(10, "after 8 explosion");
        command(1, "oi reset");
        // items with the use key
        command(5, "oi heavybleed left_arm");
        command(1, "oi fracture left_leg");
        command(1, "oi hurt chest 6");
        log(10, "injured");
        shot(2, "injured");
        use("pressure_bandage", 110);
        use("splint", 160);
        command(1, "oi hurt right_arm 12");
        log(5, "arm destroyed");
        use("surgery_kit", 420);
        use("recovery_pen", 70);
        log(200, "ten seconds after the pen");
        command(1, "oi reset");
        command(5, "oi needs 30 30");
        use("canned_stew", 100);
        use("water_bottle", 70);
        use("morphine_pen", 40);
        // death
        command(10, "damage @s 100 minecraft:magic");
        then(40, () -> Minecraft.getInstance().player.respawn());
        log(40, "after respawn");
        command(1, "tp @s 0.5 " + g + " 0.5 0 5");
        if ("kill".equals(MODE)) {
            STEPS.clear();
            kill();
            finish();
            return;
        }
        if (net.neoforged.fml.ModList.get().isLoaded("ot")) {
            command(10, "effect give @s minecraft:resistance 60 1 true");
            command(1, "summon ot:stray 0.5 " + g + " 8");
            log(100, "stray fire, early");
            log(200, "stray fire, later");
            log(200, "after a stray's fire");
            shot(1, "stray");
            command(1, "damage @e[type=ot:stray,limit=1] 5 minecraft:player_attack by @s");
            command(12, "damage @e[type=ot:stray,limit=1] 5 minecraft:player_attack by @s");
            command(12, "damage @e[type=ot:stray,limit=1] 5 minecraft:player_attack by @s");
            then(12, () -> onServer(player -> player.level().getEntities(player, player.getBoundingBox().inflate(40), e -> e instanceof LivingEntity)
                    .forEach(e -> System.out.println("OI-TOUR enemy " + e.getType() + " limbs=" + Medical.counts((LivingEntity) e) + " " + body((LivingEntity) e)))));
            command(1, "kill @e[type=ot:stray]");
            command(1, "effect clear @s");
            command(1, "oi reset");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("bei")) {
            view("oi:chest_loot");
            view("oi:info");
        } else if (net.neoforged.fml.ModList.get().isLoaded("roughlyenoughitems")) {
            viewOther("rei");
        } else if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            viewOther("jei");
        }
        finish();
    }

    /** One rifle shot that kills a weakened Stray, for Armory's kill marker. */
    private static void kill() {
        command(1, "tp @s 0.5 " + g + " 0.5 0 4");
        command(5, "summon ot:stray 0.5 " + g + " 6.5 {NoAI:1b}");
        command(5, "damage @e[type=ot:stray,limit=1] 17 minecraft:magic");
        then(5, () -> onServer(player -> {
            try {
                Object builds = Class.forName("com.itmecasey.oa.gun.GunParts").getMethod("builds").invoke(null);
                var build = (java.util.Map.Entry<?, ?>) ((java.util.Map<?, ?>) builds).entrySet().iterator().next();
                for (var method : Class.forName("com.itmecasey.oa.GunItem").getMethods()) {
                    if (method.getName().equals("loaded") && method.getParameterCount() == 1) {
                        player.getInventory().setItem(player.getInventory().getSelectedSlot(), (ItemStack) method.invoke(null, build.getValue()));
                        System.out.println("OI-TOUR holding " + build.getKey());
                    }
                }
            } catch (ReflectiveOperationException e) {
                System.out.println("OI-TOUR no gun " + e);
            }
        }));
        then(60, () -> Minecraft.getInstance().options.keyAttack.setDown(true));
        then(2, () -> Minecraft.getInstance().options.keyAttack.setDown(false));
        shot(4, "kill_marker");
        then(20, () -> onServer(player -> System.out.println("OI-TOUR strays alive: "
                + player.level().getEntities(player, player.getBoundingBox().inflate(40), e -> e.isAlive() && e.getType().toString().contains("stray")).size())));
    }
}
