package com.itmecasey.oi.neoforge;

import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.script.ScriptEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Any medicine, food or drink: held for its use time, then it does what its {@link ItemSpec} says. */
public final class OiItem extends Item {
    private final String name;

    OiItem(String name, Properties properties) {
        super(properties);
        this.name = name;
    }

    public String key() {
        return name;
    }

    public static boolean empty(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemSpec spec = Specs.get(name);
        if (!spec.refill().isEmpty() && stack.getDamageValue() > 0) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            BlockPos pos = hit.getBlockPos();
            if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(pos).is(FluidTags.WATER)) {
                stack.setDamageValue(0);
                level.playSound(player, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 1);
                return InteractionResult.SUCCESS;
            }
        }
        if (empty(stack) || !Medical.health(player).helps(spec, Medical.healable(player))) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide() && !ScriptEvents.fire("itemUse", "player", player.getGameProfile().name(), "item", "oi:" + name)) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        Health health = Medical.health(user);
        return (int) Math.max(1, Math.round(Specs.get(name).get("use_ticks") * (Specs.get(name).food() ? health.useFactor() : health.treatFactor())));
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return switch (Specs.get(name).kind()) {
            case "drink" -> ItemUseAnimation.DRINK;
            case "food" -> ItemUseAnimation.EAT;
            default -> ItemUseAnimation.BRUSH;
        };
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide() || !(entity instanceof Player player)) {
            return stack;
        }
        finish(stack, player, null);
        return stack;
    }

    /** What happens when the use time is over, held in the hand or put on a part in the Health tab. */
    void finish(ItemStack stack, Player player, Part at) {
        Level level = player.level();
        Medical.take(player, name, at);
        level.playSound(null, player.blockPosition(), Specs.get(name).food() ? SoundEvents.PLAYER_BURP : SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, .6F, 1);
        if (player.hasInfiniteMaterials()) {
            return;
        }
        if (stack.isDamageableItem()) {
            stack.setDamageValue(stack.getDamageValue() + 1);
            if (empty(stack) && Specs.get(name).refill().isEmpty()) {
                stack.shrink(1);
            }
        } else {
            stack.shrink(1);
        }
    }
}
