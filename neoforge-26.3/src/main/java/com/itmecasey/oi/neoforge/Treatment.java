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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Medicine put on a part in the Health tab: the stack stays where it is for its use time, then does its work. */
public final class Treatment {
    private record Pending(AbstractContainerMenu menu, int slot, Item item, Part part, int left) {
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
        ItemSpec spec = Specs.get(((OiItem) stack.getItem()).key());
        return (int) Math.max(1, Math.round(spec.get("use_ticks") * (spec.food() ? health.useFactor() : health.treatFactor())));
    }

    /** The stack in this slot of the window, or on the cursor for -1; empty when the player may not take from there. */
    private static ItemStack at(ServerPlayer player, int slot) {
        AbstractContainerMenu menu = player.containerMenu;
        if (slot < 0) {
            return menu.getCarried();
        }
        return slot < menu.slots.size() && menu.getSlot(slot).mayPickup(player) ? menu.getSlot(slot).getItem() : ItemStack.EMPTY;
    }

    static void start(TreatPayload payload, ServerPlayer player) {
        Part part = payload.part() >= 0 && payload.part() < Part.values().length ? Part.values()[payload.part()] : null;
        ItemStack stack = at(player, payload.slot());
        if (RUNNING.containsKey(player) || !player.isAlive() || !Medical.counts(player)
                || !fits(stack, Medical.health(player), part, Medical.healable(player))) {
            return;
        }
        String name = ((OiItem) stack.getItem()).key();
        if (ScriptEvents.fire("itemUse", "player", player.getGameProfile().name(), "item", "oi:" + name)) {
            RUNNING.put(player, new Pending(player.containerMenu, payload.slot(), stack.getItem(), part, ticks(stack, Medical.health(player))));
        }
    }

    static void tick(MinecraftServer server) {
        for (var entry : Map.copyOf(RUNNING).entrySet()) {
            ServerPlayer player = entry.getKey();
            Pending pending = entry.getValue();
            ItemStack stack = at(player, pending.slot());
            // a closed window, or the medicine moved away, stops it with nothing used up
            if (player.isRemoved() || !player.isAlive() || player.containerMenu != pending.menu() || stack.getItem() != pending.item()
                    || !Medical.counts(player) || !fits(stack, Medical.health(player), pending.part(), Medical.healable(player))) {
                RUNNING.remove(player);
            } else if (pending.left() > 1) {
                RUNNING.put(player, new Pending(pending.menu(), pending.slot(), pending.item(), pending.part(), pending.left() - 1));
            } else {
                RUNNING.remove(player);
                ((OiItem) pending.item()).finish(stack, player, pending.part());
                if (pending.slot() < 0) {
                    player.containerMenu.setCarried(stack);
                } else {
                    Slot slot = player.containerMenu.getSlot(pending.slot());
                    slot.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
                    slot.setChanged();
                }
                player.containerMenu.broadcastChanges();
            }
        }
    }

    static void clear() {
        RUNNING.clear();
    }
}
