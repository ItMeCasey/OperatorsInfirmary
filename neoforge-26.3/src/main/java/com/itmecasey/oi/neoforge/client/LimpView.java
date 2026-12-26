package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.oi.client.LimpMath;
import com.itmecasey.oi.client.LimpMath.Limp;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Medical;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus; // core-bypass: RegisterRenderStateModifiersEvent lives on the mod event bus
import net.neoforged.neoforge.client.event.ViewportEvent; // core-bypass: Core cannot move the camera
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier; // core-bypass: Core has no hook for render state data
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent; // core-bypass: Core has no hook for render state data
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core cannot move the camera

/**
 * First-person camera limp bob/tilt and third-person {@link AvatarRenderState} hurt-leg bitmask.
 */
public final class LimpView {
    public static final ContextKey<Integer> LIMP_MASK = new ContextKey<>(Ids.id("limp_mask"));

    private static float smoothedSpeed;

    private LimpView() {
    }

    static void install(IEventBus modBus) {
        BarelyCoreClient.tick(LimpView::tick);
        // core-bypass: Core has no hook for render state data
        modBus.addListener(RegisterRenderStateModifiersEvent.class, event -> event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & net.minecraft.client.entity.ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                int mask = (avatar instanceof Player player && Medical.counts(player))
                        ? LimpMath.hurtLegMask(Medical.health(player))
                        : LimpMath.NONE;
                state.setRenderData(LIMP_MASK, mask);
            }
        }));
        // core-bypass: Core cannot move the camera
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, LimpView::camera);
    }

    private static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) {
            if (player == null) {
                smoothedSpeed = 0.0F;
            }
            return;
        }
        boolean active = player.onGround() && Medical.counts(player) && LimpMath.hurtLegMask(Medical.health(player)) != LimpMath.NONE;
        float horizSpeed = (float) Math.sqrt(player.getDeltaMovement().horizontalDistanceSqr());
        float target = active ? Math.min(1.0F, horizSpeed / 0.18F) : 0.0F;
        smoothedSpeed += (target - smoothedSpeed) * 0.25F;
        if (smoothedSpeed < 0.01F) {
            smoothedSpeed = 0.0F;
        }
    }

    private static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused() || minecraft.gui.screen() != null || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        if (smoothedSpeed <= 0.0F || !Medical.counts(player)) {
            return;
        }
        int mask = LimpMath.hurtLegMask(Medical.health(player));
        if (mask == LimpMath.NONE) {
            return;
        }
        float phase = player.walkAnimation.position(event.getPartialTick());
        Limp limp = LimpMath.sample(phase, smoothedSpeed, (mask & LimpMath.LEFT) != 0, (mask & LimpMath.RIGHT) != 0);
        event.setRoll(event.getRoll() + limp.cameraRollDeg());
        event.setPitch(event.getPitch() + limp.cameraDip() * 28.0F);
    }
}
