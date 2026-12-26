package com.itmecasey.oi.neoforge.mixin;

import com.itmecasey.oi.client.LimpMath;
import com.itmecasey.oi.client.LimpMath.Limp;
import com.itmecasey.oi.neoforge.client.LimpView;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a purely additive third-person limp (body tilt, uneven head dip, and injured-leg drag)
 * when a player has a hurt leg and is not on painkillers.
 */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void oi$applyLimp(AvatarRenderState state, CallbackInfo info) {
        int mask = state.getRenderDataOrDefault(LimpView.LIMP_MASK, LimpMath.NONE);
        if (mask == LimpMath.NONE) {
            return;
        }
        float speed = Math.min(1.0F, state.walkAnimationSpeed);
        Limp limp = LimpMath.sample(
                state.walkAnimationPos,
                speed,
                (mask & LimpMath.LEFT) != 0,
                (mask & LimpMath.RIGHT) != 0
        );
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        model.body.zRot += limp.bodyRoll();
        model.head.zRot += limp.bodyRoll() * 0.5F;
        model.head.y += limp.headDip();
        model.body.y += limp.headDip() * 0.7F;
        model.rightArm.y += limp.headDip() * 0.7F;
        model.leftArm.y += limp.headDip() * 0.7F;
        model.leftLeg.xRot = model.leftLeg.xRot * limp.leftLegScale() + limp.leftLegBend();
        model.rightLeg.xRot = model.rightLeg.xRot * limp.rightLegScale() + limp.rightLegBend();
        if (mask == LimpMath.LEFT) {
            model.leftLeg.zRot -= 0.08F * speed;
        } else if (mask == LimpMath.RIGHT) {
            model.rightLeg.zRot += 0.08F * speed;
        }
    }
}
