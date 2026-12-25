package com.itmecasey.oi.neoforge;

import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** /oi, for operators: put a body into a state to try things on. */
final class OiCommands {
    private OiCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("oi").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (Part part : Part.values()) {
            root.then(Commands.literal("hurt").then(Commands.literal(part.key()).then(Commands.argument("damage", DoubleArgumentType.doubleArg(0))
                    .executes(c -> change(c.getSource(), (player, health) -> {
                        double max = player.getMaxHealth();
                        health.damage(part, DoubleArgumentType.getDouble(c, "damage"), max);
                        player.setHealth((float) Math.max(1, health.vital() * max));
                    })))));
            root.then(Commands.literal("bleed").then(Commands.literal(part.key()).executes(c -> change(c.getSource(), (player, health) -> health.bleed(part, Health.LIGHT)))));
            root.then(Commands.literal("heavybleed").then(Commands.literal(part.key()).executes(c -> change(c.getSource(), (player, health) -> health.bleed(part, Health.HEAVY)))));
            root.then(Commands.literal("fracture").then(Commands.literal(part.key()).executes(c -> change(c.getSource(), (player, health) -> health.fracture(part)))));
        }
        root.then(Commands.literal("needs").then(Commands.argument("energy", DoubleArgumentType.doubleArg(0, 100)).then(Commands.argument("hydration", DoubleArgumentType.doubleArg(0, 100))
                .executes(c -> change(c.getSource(), (player, health) -> {
                    health.energy(DoubleArgumentType.getDouble(c, "energy") - health.energy());
                    health.hydration(DoubleArgumentType.getDouble(c, "hydration") - health.hydration());
                })))));
        root.then(Commands.literal("reset").executes(c -> change(c.getSource(), (player, health) -> {
            for (String key : health.save().keySet()) {
                health.set(key, 0);
            }
            player.setHealth(player.getMaxHealth());
        })));
        dispatcher.register(root);
    }

    private static int change(CommandSourceStack source, BiConsumer<ServerPlayer, Health> what) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        what.accept(player, Medical.health(player));
        Medical.send(player);
        return 1;
    }
}
