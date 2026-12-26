package com.itmecasey.oi.neoforge.client;

import com.itmecasey.oi.client.UseAnimMath;
import com.itmecasey.oi.client.UseAnimMath.Kind;
import com.itmecasey.oi.client.UseAnimMath.Pose;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.neoforge.Content;
import com.itmecasey.oi.neoforge.OiItem;
import com.itmecasey.oi.neoforge.Specs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus; // core-bypass: RegisterClientExtensionsEvent lives on the mod event bus
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions; // core-bypass: Core has no hand/arm pose hook
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent; // core-bypass: Core has no hand/arm pose hook

/**
 * Hooks distinct first-person hand curves and third-person arm poses for every {@code oi:} item.
 */
final class OiUseAnims {
    private static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
        @Override
        public boolean applyForgeHandTransform(
                PoseStack poseStack,
                PlayerRenderState playerState,
                HumanoidArm arm,
                ItemStack stack,
                float partialTick,
                float equipProcess,
                float swingProcess
        ) {
            if (!(stack.getItem() instanceof OiItem item)) {
                return false;
            }
            AvatarRenderState avatar = playerState.avatarRenderState;
            FirstPersonHandsAndItemsRenderState hands = playerState.firstPersonHandsAndItems;
            if (avatar == null || !avatar.isUsingItem || hands.useItemRemainingTicks <= 0) {
                return false;
            }
            InteractionHand hand = arm == avatar.mainArm ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (avatar.useItemHand != hand) {
                return false;
            }
            int duration = hand == InteractionHand.MAIN_HAND ? hands.mainHandUseDuration : hands.offHandUseDuration;
            if (duration <= 0) {
                return false;
            }
            float remaining = Math.max(0.0F, hands.useItemRemainingTicks - partialTick + 1.0F);
            float progress = Math.clamp(1.0F - remaining / duration, 0.0F, 1.0F);
            Kind kind = classify(item.key());
            float rightSign = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            Pose pose = UseAnimMath.firstPerson(kind, progress, rightSign);
            poseStack.translate(pose.tx(), pose.ty(), pose.tz());
            poseStack.rotateDegrees(Axis.XP, pose.rx());
            poseStack.rotateDegrees(Axis.YP, pose.ry());
            poseStack.rotateDegrees(Axis.ZP, pose.rz());
            return true;
        }

        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            if (!(stack.getItem() instanceof OiItem item)) {
                return null;
            }
            if (!entity.isUsingItem() || entity.getUsedItemHand() != hand || entity.getUseItemRemainingTicks() <= 0) {
                return null;
            }
            return OiArmPoses.forKind(classify(item.key()));
        }
    };

    private OiUseAnims() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterClientExtensionsEvent.class, event -> { // core-bypass: custom item use animations, not a fluid
            Item[] items = Content.ITEMS.values().toArray(Item[]::new);
            if (items.length > 0) {
                event.registerItem(EXTENSIONS, items);
            }
        });
    }

    private static Kind classify(String key) {
        ItemSpec spec = Specs.get(key);
        return UseAnimMath.classify(key, spec == null ? "" : spec.kind());
    }
}
