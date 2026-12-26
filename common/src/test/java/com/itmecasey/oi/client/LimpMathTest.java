package com.itmecasey.oi.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.oi.client.LimpMath.Limp;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Part;
import org.junit.jupiter.api.Test;

final class LimpMathTest {
    @Test
    void healthyOrStationaryReturnsZero() {
        assertEquals(Limp.ZERO, LimpMath.sample(1.2F, 1.0F, false, false));
        assertEquals(Limp.ZERO, LimpMath.sample(1.2F, 0.0F, true, false));
        assertEquals(Limp.ZERO, LimpMath.sample(1.2F, 0.0F, false, true));
        assertEquals(Limp.ZERO, LimpMath.sample(1.2F, 0.0F, true, true));
    }

    @Test
    void nonFiniteInputsAreHandledSafely() {
        assertTrue(LimpMath.sample(Float.NaN, 0.8F, true, false).isFinite());
        assertTrue(LimpMath.sample(Float.POSITIVE_INFINITY, Float.NaN, true, true).isFinite());
        assertEquals(Limp.ZERO, LimpMath.sample(1.0F, -2.0F, true, false));
        assertEquals(LimpMath.sample(1.0F, 1.0F, true, false), LimpMath.sample(1.0F, 5.0F, true, false));
    }

    @Test
    void leftAndRightLimpsAreExactMirrors() {
        float phase = (float) (Math.PI * 0.5);
        Limp left = LimpMath.sample(phase, 1.0F, true, false);
        Limp right = LimpMath.sample(-phase, 1.0F, false, true);

        assertEquals(left.bodyRoll(), -right.bodyRoll(), 1e-5F);
        assertEquals(left.headDip(), right.headDip(), 1e-5F);
        assertEquals(left.leftLegScale(), right.rightLegScale(), 1e-5F);
        assertEquals(left.rightLegScale(), right.leftLegScale(), 1e-5F);
        assertEquals(left.leftLegBend(), right.rightLegBend(), 1e-5F);
        assertEquals(left.rightLegBend(), right.leftLegBend(), 1e-5F);
        assertEquals(left.cameraRollDeg(), -right.cameraRollDeg(), 1e-5F);
        assertEquals(left.cameraDip(), right.cameraDip(), 1e-5F);
    }

    @Test
    void injuredLegDragsAndBodyLeansAwayFromHurtLeg() {
        float peakPhase = (float) (Math.PI * 0.5);
        Limp left = LimpMath.sample(peakPhase, 1.0F, true, false);
        assertTrue(left.bodyRoll() > 0.0F, "left leg hurt should lean right (+roll)");
        assertTrue(left.cameraRollDeg() > 0.0F && left.cameraRollDeg() <= 3.0F, "gentle positive camera roll");
        assertTrue(left.headDip() > 0.0F, "head should dip on injured step");
        assertTrue(left.cameraDip() > 0.0F && left.cameraDip() <= 0.1F, "gentle camera dip");
        assertTrue(left.leftLegScale() < 0.6F, "injured left leg should drag");
        assertEquals(1.0F, left.rightLegScale(), 1e-5F, "healthy right leg swings normally");
        assertTrue(left.leftLegBend() > 0.0F);
        assertEquals(0.0F, left.rightLegBend(), 1e-5F);
    }

    @Test
    void bothLegsHurtProducesSymmetricShuffleAndRock() {
        float phase = 0.8F;
        Limp pos = LimpMath.sample(phase, 1.0F, true, true);
        Limp neg = LimpMath.sample(-phase, 1.0F, true, true);
        assertEquals(pos.leftLegScale(), pos.rightLegScale(), 1e-5F);
        assertTrue(pos.leftLegScale() < 0.7F);
        assertEquals(pos.leftLegBend(), pos.rightLegBend(), 1e-5F);
        assertEquals(pos.bodyRoll(), -neg.bodyRoll(), 1e-5F);
        assertEquals(pos.cameraRollDeg(), -neg.cameraRollDeg(), 1e-5F);
        assertEquals(pos.headDip(), neg.headDip(), 1e-5F);
    }

    @Test
    void hurtLegMaskMatchesPainSoundsAndPainkillersSilenceIt() {
        Health h = new Health();
        assertEquals(LimpMath.NONE, LimpMath.hurtLegMask(h));

        h.fracture(Part.LEFT_LEG);
        assertEquals(LimpMath.LEFT, LimpMath.hurtLegMask(h));

        h.set("lost." + Part.RIGHT_LEG.key(), 0.6);
        assertEquals(LimpMath.BOTH, LimpMath.hurtLegMask(h));

        h.set("painless", 100);
        assertEquals(LimpMath.NONE, LimpMath.hurtLegMask(h), "painkillers silence limp");

        h.set("painless", 0);
        h.set("broken." + Part.LEFT_LEG.key(), 0);
        assertEquals(LimpMath.RIGHT, LimpMath.hurtLegMask(h));

        h.set("lost." + Part.RIGHT_LEG.key(), 0.5);
        assertEquals(LimpMath.NONE, LimpMath.hurtLegMask(h), "lost <= 0.5 does not limp");

        h.set("lost." + Part.RIGHT_LEG.key(), 1.0);
        assertEquals(LimpMath.RIGHT, LimpMath.hurtLegMask(h), "destroyed leg limps");
    }
}
