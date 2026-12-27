package com.itmecasey.oi.neoforge.dev;

import com.itmecasey.oi.ModInfo;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.neoforge.Content;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Medical;
import com.itmecasey.oi.neoforge.Specs;
import com.itmecasey.oi.neoforge.compat.ViewerPages;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import net.minecraft.server.MinecraftServer;

/** Headless self test: runs on a real server at startup, prints SELFTEST lines and stops the server. Add a check per feature. */
public final class SelfTest {
    private static int failures;

    private SelfTest() {
    }

    public static void install() {
        BarelyCoreEvents.serverStarted(SelfTest::run);
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static void run(MinecraftServer server) {
        failures = 0;
        try {
            check("server started with " + ModInfo.ID + " loaded", server.overworld() != null);
            check("58 items are registered", Content.ITEMS.size() == 58);
            check("all meds are non-stackable multi-use and single-use food/drinks stack 3-5", Content.ITEMS.entrySet().stream().allMatch(e -> {
                var spec = Specs.raw(e.getKey());
                int max = e.getValue().getDefaultMaxStackSize();
                if (!spec.food()) {
                    return max == 1 && spec.uses() > 1;
                }
                return spec.uses() > 1 ? max == 1 : (max >= 3 && max <= 5);
            }));
            check("every item has a recipe", Content.ITEMS.keySet().stream().allMatch(name -> server.getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, Ids.id(name))).isPresent()));
            check("every chest table loads", Specs.read("/oi_chests.json").getAsJsonArray().asList().stream().allMatch(chest -> server.reloadableRegistries()
                    .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Ids.id("extra/" + chest.getAsString()))) != net.minecraft.world.level.storage.loot.LootTable.EMPTY));
            check("every chest has a viewer page", !ViewerPages.chests().isEmpty()
                    && ViewerPages.chests().stream().allMatch(c -> !c.items().isEmpty()));
            check("every item has information lines", ViewerPages.names().stream().allMatch(n -> !ViewerPages.lines(n).isEmpty()));
            var api = new com.itmecasey.oi.neoforge.script.OiApi("SERVER");
            check("the script API reads items", api.items().size() == 58 && api.item("oi:bandage") != null && api.body("nobody") == null);
            if (net.neoforged.fml.ModList.get().isLoaded("oa")) {
                Class<?> armory = Class.forName("com.itmecasey.oa.api.Armory");
                double weight = (double) armory.getMethod("weight", net.minecraft.world.item.ItemStack.class)
                        .invoke(null, new net.minecraft.world.item.ItemStack(Content.ITEMS.get("splint_kit")));
                check("Armory weighs a splint kit at 1.1 kg, got " + weight, Math.abs(weight - 1.1) < 1e-6);
                var linked = Class.forName("com.itmecasey.oi.neoforge.ArmoryLink").getDeclaredMethod("active");
                linked.setAccessible(true);
                check("Armory's calls are connected", (boolean) linked.invoke(null));
            }
            var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(server.overworld(), EntitySpawnReason.COMMAND);
            check("a zombie has no body parts", !Medical.counts(zombie));
            Health health = Medical.health(zombie);
            health.fracture(Part.LEFT_LEG);
            Medical.send(zombie);
            check("a body is saved on the entity", new Health(health.save()).broken(Part.LEFT_LEG));
        } catch (Throwable t) {
            t.printStackTrace();
            check("self test threw " + t, false);
        }
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }
}
