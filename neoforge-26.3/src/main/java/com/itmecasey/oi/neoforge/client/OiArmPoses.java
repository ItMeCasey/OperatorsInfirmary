package com.itmecasey.oi.neoforge.client;

import com.itmecasey.oi.client.UseAnimMath;
import com.itmecasey.oi.client.UseAnimMath.ArmPose;
import com.itmecasey.oi.client.UseAnimMath.Kind;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy; // core-bypass: NeoForge extensible enum proxy for third-person arm poses
import net.neoforged.neoforge.client.IArmPoseTransformer; // core-bypass: third-person arm pose transformer

/**
 * Custom {@link HumanoidModel.ArmPose} enum extensions registered via {@code META-INF/enumextensions.json}.
 * Only referenced on the client when {@link HumanoidModel.ArmPose} is loaded.
 */
public final class OiArmPoses {
    public static final EnumProxy<HumanoidModel.ArmPose> EAT = proxy(Kind.EAT, false);
    public static final EnumProxy<HumanoidModel.ArmPose> DRINK = proxy(Kind.DRINK, false);
    public static final EnumProxy<HumanoidModel.ArmPose> BANDAGE = proxy(Kind.BANDAGE, true);
    public static final EnumProxy<HumanoidModel.ArmPose> SPLINT = proxy(Kind.SPLINT, true);
    public static final EnumProxy<HumanoidModel.ArmPose> PILLS = proxy(Kind.PILLS, false);
    public static final EnumProxy<HumanoidModel.ArmPose> INJECT = proxy(Kind.INJECT, false);
    public static final EnumProxy<HumanoidModel.ArmPose> SURGERY = proxy(Kind.SURGERY, true);
    public static final EnumProxy<HumanoidModel.ArmPose> MEDKIT = proxy(Kind.MEDKIT, true);

    private OiArmPoses() {
    }

    public static HumanoidModel.ArmPose forKind(Kind kind) {
        return switch (kind) {
            case EAT -> EAT.getValue();
            case DRINK -> DRINK.getValue();
            case BANDAGE -> BANDAGE.getValue();
            case SPLINT -> SPLINT.getValue();
            case PILLS -> PILLS.getValue();
            case INJECT -> INJECT.getValue();
            case SURGERY -> SURGERY.getValue();
            case MEDKIT -> MEDKIT.getValue();
        };
    }

    private static EnumProxy<HumanoidModel.ArmPose> proxy(Kind kind, boolean affectsOffhand) {
        IArmPoseTransformer transformer = (model, state, arm) -> apply(model, state, arm, kind);
        return new EnumProxy<>(HumanoidModel.ArmPose.class, false, affectsOffhand, transformer);
    }

    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm, Kind kind) {
        float rightSign = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        ArmPose pose = UseAnimMath.thirdPerson(kind, state.ticksUsingItem, rightSign);
        ModelPart active = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        active.xRot = pose.xRot() + model.head.xRot * 0.25F;
        active.yRot = pose.yRot() + model.head.yRot * 0.35F;
        active.zRot = pose.zRot();
        if (pose.bothArms()) {
            ModelPart other = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
            other.xRot = pose.otherXRot() + model.head.xRot * 0.20F;
            other.yRot = pose.otherYRot() + model.head.yRot * 0.30F;
            other.zRot = pose.otherZRot();
        }
    }
}
