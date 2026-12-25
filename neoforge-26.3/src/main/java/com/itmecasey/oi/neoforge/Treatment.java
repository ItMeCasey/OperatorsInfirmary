package com.itmecasey.oi.neoforge;

import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.script.ScriptEvents;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Medicine dragged onto a part in the Health tab: the stack stays on the cursor for its use time, then does its work. */
public final class Treatment {
    private record Pending(AbstractContainerMenu menu, Item item, Part part, int left) {
    }

    private static final Map<ServerPlayer, Pending> RUNNING = new HashMap<>();

    private Treatment() {
    }

    /** Whether this stack can be put on this part; a null part is the tab as a whole. The client asks the same. */
    public static boolean fits(ItemStack stack, Health health, Part part, boolean healable) {
        if (!(stack.getItem() instanceof OiItem item) || OiItem.empty(stack)) {
            return false;
        }
        ItemSpec spec = Specs.get(item.key());
        if (!health.helps(spec, healable)) {
            return false;
        }
        return part == null ? Health.anywhere(spec) : health.treats(spec, part);
    }

    public static int ticks(ItemStack stack, Health health) {
        return (int) Math.max(1, Math.round(Specs.get(((OiItem) stack.getItem()).key()).get("use_ticks") * health.useFactor()));
    }

    static void start(TreatPayload payload, ServerPlayer player) {
        Part part = payload.part() >= 0 && payload.part() < Part.values().length ? Part.values()[payload.part()] : null;
        ItemStack stack = player.containerMenu.getCarried();
        if (RUNNING.containsKey(player) || !player.isAlive() || !Medical.counts(player)
                || !fits(stack, Medical.health(player), part, Medical.healable(player))) {
            return;
        }
        String name = ((OiItem) stack.getItem()).key();
        if (ScriptEvents.fire("itemUse", "player", player.getGameProfile().name(), "item", "oi:" + name)) {
            RUNNING.put(player, new Pending(player.containerMenu, stack.getItem(), part, ticks(stack, Medical.health(player))));
        }
    }

    static void tick(MinecraftServer server) {
        for (var entry : Map.copyOf(RUNNING).entrySet()) {
            ServerPlayer player = entry.getKey();
            Pending pending = entry.getValue();
            ItemStack stack = player.containerMenu.getCarried();
            // a closed window, or anything else on the cursor, stops it with nothing used up
            if (player.isRemoved() || !player.isAlive() || player.containerMenu != pending.menu() || stack.getItem() != pending.item()
                    || !Medical.counts(player) || !fits(stack, Medical.health(player), pending.part(), Medical.healable(player))) {
                RUNNING.remove(player);
            } else if (pending.left() > 1) {
                RUNNING.put(player, new Pending(pending.menu(), pending.item(), pending.part(), pending.left() - 1));
            } else {
                RUNNING.remove(player);
                ((OiItem) pending.item()).finish(stack, player, pending.part());
                player.containerMenu.setCarried(stack);
                player.containerMenu.broadcastChanges();
            }
        }
    }

    static void clear() {
        RUNNING.clear();
    }
}
