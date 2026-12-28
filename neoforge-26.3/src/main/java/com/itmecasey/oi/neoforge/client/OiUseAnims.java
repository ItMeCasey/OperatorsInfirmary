package com.itmecasey.oi.neoforge.client;

import com.itmecasey.oi.client.UseAnimMath;
import com.itmecasey.oi.client.UseAnimMath.ArmTarget;
import com.itmecasey.oi.client.UseAnimMath.Kind;
import com.itmecasey.oi.client.UseAnimMath.Pose;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.neoforge.Content;
import com.itmecasey.oi.neoforge.OiItem;
import com.itmecasey.oi.neoforge.Specs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus; // core-bypass: RegisterClientExtensionsEvent lives on the mod event bus
import net.neoforged.neoforge.client.ClientHooks; // core-bypass: matches vanilla first-person arm render hook
import net.neoforged.neoforge.client.event.RenderHandEvent; // core-bypass: Core has no first-person arm render hook
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions; // core-bypass: Core has no hand/arm pose hook
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent; // core-bypass: Core has no hand/arm pose hook
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core has no first-person arm render hook
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Hooks distinct first-person hand curves, first-person player arms, and third-person arm poses
 * for every {@code oi:} item.
 */
final class OiUseAnims {
    private static final Vector3f UNIT_Y = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Vector3f SCRATCH_DIR = new Vector3f();
    private static final Quaternionf SCRATCH_ROT = new Quaternionf();
    private static final float ARM_HAND_Y_BLOCKS = 10.0F / 16.0F;
    private static final float ARM_PIVOT_X_BLOCKS = 5.0F / 16.0F;
    private static final float ARM_PIVOT_Y_BLOCKS = 2.0F / 16.0F;
    private static final float ARM_BASE_Z_ROT_DEG = (float) Math.toDegrees(0.1);
    private static final float WIDE_ARM_CENTER_BLOCKS = 1.0F / 16.0F;
    private static final float SLIM_ARM_CENTER_BLOCKS = 0.5F / 16.0F;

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
            float progress = useProgress(hands, hand, partialTick);
            if (progress < 0.0F) {
                return false;
            }
            Kind kind = classify(item.key());
            float rightSign = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
            applyPose(poseStack, UseAnimMath.firstPerson(kind, progress, rightSign));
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
        // core-bypass: Core has no first-person arm render hook
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, OiUseAnims::onRenderHand);
    }

    private static void onRenderHand(RenderHandEvent event) {
        PlayerRenderState playerState = event.getPlayerState();
        AvatarRenderState avatar = playerState.avatarRenderState;
        FirstPersonHandsAndItemsRenderState hands = playerState.firstPersonHandsAndItems;
        if (avatar == null || avatar.isInvisible || !avatar.isUsingItem || hands.useItemRemainingTicks <= 0) {
            return;
        }
        InteractionHand hand = event.getHand();
        InteractionHand useHand = avatar.useItemHand;
        if (useHand != hand) {
            // While actively using a two-handed oi: medical item, hide any held item in the opposite hand
            // so it doesn't clip through the support forearm.
            ItemStack activeStack = useHand == InteractionHand.MAIN_HAND ? hands.mainHandItem : hands.offHandItem;
            if (activeStack.getItem() instanceof OiItem activeItem
                    && !event.getItemStack().isEmpty()
                    && UseAnimMath.isTwoHanded(classify(activeItem.key()))) {
                event.setCanceled(true);
            }
            return;
        }
        if (!(event.getItemStack().getItem() instanceof OiItem item)) {
            return;
        }
        float progress = useProgress(hands, hand, event.getPartialTick());
        if (progress < 0.0F) {
            return;
        }
        HumanoidArm primaryArm = hand == InteractionHand.MAIN_HAND ? avatar.mainArm : avatar.mainArm.getOpposite();
        float rightSign = primaryArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        Kind kind = classify(item.key());

        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int lightCoords = event.getPackedLight();

        // Primary (using) arm follows the exact item animation curve so the hand stays attached to the item.
        poseStack.pushPose();
        applyPose(poseStack, UseAnimMath.firstPerson(kind, progress, rightSign));
        renderArmSegment(poseStack, collector, lightCoords, playerState, avatar, primaryArm,
                UseAnimMath.firstPersonPrimaryArm(kind, progress, rightSign));
        poseStack.popPose();

        // Two-handed medical items also bring up the opposite forearm as the treatment target.
        if (UseAnimMath.isTwoHanded(kind)) {
            poseStack.pushPose();
            renderArmSegment(poseStack, collector, lightCoords, playerState, avatar, primaryArm.getOpposite(),
                    UseAnimMath.firstPersonSupportArm(kind, progress, rightSign));
            poseStack.popPose();
        }
    }

    private static void renderArmSegment(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int lightCoords,
            PlayerRenderState playerState,
            AvatarRenderState avatar,
            HumanoidArm arm,
            ArmTarget target
    ) {
        if (!target.isFinite() || !target.hasLength()) {
            return;
        }
        AvatarRenderer<?> avatarRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(avatar);
        Identifier skinTexture = avatar.skin.body().texturePath();
        boolean isRight = arm == HumanoidArm.RIGHT;
        float armSign = isRight ? 1.0F : -1.0F;
        boolean hasSleeve = isRight ? avatar.showRightSleeve : avatar.showLeftSleeve;
        boolean slim = avatar.skin.model() == PlayerModelType.SLIM;

        Vector3f dir = SCRATCH_DIR.set(target.hx() - target.sx(), target.hy() - target.sy(), target.hz() - target.sz()).normalize();
        Quaternionf rot = SCRATCH_ROT.rotationTo(UNIT_Y, dir);
        float baseX = target.hx() - dir.x * ARM_HAND_Y_BLOCKS;
        float baseY = target.hy() - dir.y * ARM_HAND_Y_BLOCKS;
        float baseZ = target.hz() - dir.z * ARM_HAND_Y_BLOCKS;

        poseStack.translate(baseX, baseY, baseZ);
        poseStack.rotate(rot);
        if (target.rollDeg() != 0.0F) {
            poseStack.rotateDegrees(Axis.YP, target.rollDeg());
        }
        // Cancel AvatarRenderer.renderHand's built-in shoulder pivot (-armSign*5/16, +2/16, 0) and zRot (armSign*0.1 rad)
        // and shift the arm box X center to 0 so the wrist lands exactly on target (hx, hy, hz).
        poseStack.rotateDegrees(Axis.ZP, -armSign * ARM_BASE_Z_ROT_DEG);
        poseStack.translate(armSign * ARM_PIVOT_X_BLOCKS, -ARM_PIVOT_Y_BLOCKS, 0.0F);
        poseStack.translate(armSign * (slim ? SLIM_ARM_CENTER_BLOCKS : WIDE_ARM_CENTER_BLOCKS), 0.0F, 0.0F);

        if (isRight) {
            if (!ClientHooks.renderSpecificFirstPersonArm(poseStack, collector, lightCoords, skinTexture, hasSleeve, playerState, HumanoidArm.RIGHT, avatarRenderer.getModel().rightArm)) {
                avatarRenderer.renderRightHand(poseStack, collector, lightCoords, skinTexture, hasSleeve);
            }
        } else {
            if (!ClientHooks.renderSpecificFirstPersonArm(poseStack, collector, lightCoords, skinTexture, hasSleeve, playerState, HumanoidArm.LEFT, avatarRenderer.getModel().leftArm)) {
                avatarRenderer.renderLeftHand(poseStack, collector, lightCoords, skinTexture, hasSleeve);
            }
        }
    }

    private static void applyPose(PoseStack poseStack, Pose pose) {
        poseStack.translate(pose.tx(), pose.ty(), pose.tz());
        poseStack.rotateDegrees(Axis.XP, pose.rx());
        poseStack.rotateDegrees(Axis.YP, pose.ry());
        poseStack.rotateDegrees(Axis.ZP, pose.rz());
    }

    private static float useProgress(FirstPersonHandsAndItemsRenderState hands, InteractionHand hand, float partialTick) {
        int duration = hand == InteractionHand.MAIN_HAND ? hands.mainHandUseDuration : hands.offHandUseDuration;
        if (duration <= 0) {
            return -1.0F;
        }
        float remaining = Math.max(0.0F, hands.useItemRemainingTicks - partialTick + 1.0F);
        return Math.clamp(1.0F - remaining / duration, 0.0F, 1.0F);
    }

    private static Kind classify(String key) {
        ItemSpec spec = Specs.get(key);
        return UseAnimMath.classify(key, spec == null ? "" : spec.kind());
    }
}
