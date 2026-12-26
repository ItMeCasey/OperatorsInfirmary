package com.itmecasey.oi.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.oi.client.UseAnimMath.ArmPose;
import com.itmecasey.oi.client.UseAnimMath.Kind;
import com.itmecasey.oi.client.UseAnimMath.Pose;
import org.junit.jupiter.api.Test;

final class UseAnimMathTest {
    @Test
    void classifiesAllItemKindsCleanly() {
        assertEquals(Kind.EAT, UseAnimMath.classify("beef_jerky", "food"));
        assertEquals(Kind.EAT, UseAnimMath.classify("field_ration", "food"));
        assertEquals(Kind.DRINK, UseAnimMath.classify("water_bottle", "drink"));
        assertEquals(Kind.DRINK, UseAnimMath.classify("hot_coffee", "drink"));
        assertEquals(Kind.BANDAGE, UseAnimMath.classify("bandage", "bandage"));
        assertEquals(Kind.BANDAGE, UseAnimMath.classify("clotting_gauze", "bandage"));
        assertEquals(Kind.BANDAGE, UseAnimMath.classify("pressure_bandage", "bandage"));
        assertEquals(Kind.BANDAGE, UseAnimMath.classify("tourniquet", "unknown"));
        assertEquals(Kind.SPLINT, UseAnimMath.classify("splint", "splint"));
        assertEquals(Kind.SPLINT, UseAnimMath.classify("splint_kit", "splint"));
        assertEquals(Kind.PILLS, UseAnimMath.classify("painkillers", "painkiller"));
        assertEquals(Kind.PILLS, UseAnimMath.classify("strong_painkillers", "painkiller"));
        assertEquals(Kind.MEDKIT, UseAnimMath.classify("salve", "painkiller"));
        assertEquals(Kind.MEDKIT, UseAnimMath.classify("ifak", "medkit"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("adrenaline_pen", "pen"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("morphine_pen", "pen"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("focus_pen", "pen"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("clotting_pen", "pen"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("antidote_pen", "pen"));
        assertEquals(Kind.INJECT, UseAnimMath.classify("recovery_pen", "pen"));
        assertEquals(Kind.SURGERY, UseAnimMath.classify("surgery_kit", "surgery"));
    }

    @Test
    void firstPersonCurvesAreFiniteDeterministicAndMirrored() {
        for (Kind kind : Kind.values()) {
            for (int i = 0; i <= 40; i++) {
                float p = i / 40.0F;
                Pose right = UseAnimMath.firstPerson(kind, p, 1.0F);
                Pose left = UseAnimMath.firstPerson(kind, p, -1.0F);
                assertTrue(right.isFinite(), "non-finite right pose for " + kind + " at " + p);
                assertTrue(left.isFinite(), "non-finite left pose for " + kind + " at " + p);
                assertEquals(right, UseAnimMath.firstPerson(kind, p, 1.0F), "deterministic");
                assertEquals(right.tx(), -left.tx(), 1e-5F, "tx mirrored for " + kind);
                assertEquals(right.ty(), left.ty(), 1e-5F, "ty symmetric for " + kind);
                assertEquals(right.tz(), left.tz(), 1e-5F, "tz symmetric for " + kind);
                assertEquals(right.rx(), left.rx(), 1e-5F, "rx symmetric for " + kind);
                assertEquals(right.ry(), -left.ry(), 1e-5F, "ry mirrored for " + kind);
                assertEquals(right.rz(), -left.rz(), 1e-5F, "rz mirrored for " + kind);
            }
        }
    }

    @Test
    void nonFiniteProgressAndBoundsAreHandledSafely() {
        for (Kind kind : Kind.values()) {
            assertTrue(UseAnimMath.firstPerson(kind, Float.NaN, 1.0F).isFinite());
            assertTrue(UseAnimMath.firstPerson(kind, Float.POSITIVE_INFINITY, 1.0F).isFinite());
            assertTrue(UseAnimMath.firstPerson(kind, Float.NEGATIVE_INFINITY, 1.0F).isFinite());
            assertEquals(UseAnimMath.firstPerson(kind, 0.0F, 1.0F), UseAnimMath.firstPerson(kind, -2.0F, 1.0F));
            assertEquals(UseAnimMath.firstPerson(kind, 1.0F, 1.0F), UseAnimMath.firstPerson(kind, 5.0F, 1.0F));
            assertTrue(UseAnimMath.thirdPerson(kind, Float.NaN, 1.0F).isFinite());
            assertTrue(UseAnimMath.thirdPerson(kind, -10.0F, 1.0F).isFinite());
        }
    }

    @Test
    void midUsePosesAreDistinctPerKind() {
        Kind[] kinds = Kind.values();
        for (int i = 0; i < kinds.length; i++) {
            Pose a = UseAnimMath.firstPerson(kinds[i], 0.45F, 1.0F);
            for (int j = i + 1; j < kinds.length; j++) {
                Pose b = UseAnimMath.firstPerson(kinds[j], 0.45F, 1.0F);
                float diff = Math.abs(a.tx() - b.tx()) + Math.abs(a.ty() - b.ty()) + Math.abs(a.tz() - b.tz())
                        + Math.abs(a.rx() - b.rx()) + Math.abs(a.ry() - b.ry()) + Math.abs(a.rz() - b.rz());
                assertTrue(diff > 1.0F, kinds[i] + " and " + kinds[j] + " too similar at mid-use: diff=" + diff);
            }
        }
    }

    @Test
    void startsAndEndsCloseToNeutralRestPose() {
        for (Kind kind : Kind.values()) {
            Pose start = UseAnimMath.firstPerson(kind, 0.0F, 1.0F);
            Pose end = UseAnimMath.firstPerson(kind, 1.0F, 1.0F);
            assertEquals(0.56F, start.tx(), 1e-4F, kind + " start tx");
            assertEquals(-0.52F, start.ty(), 1e-4F, kind + " start ty");
            assertEquals(-0.72F, start.tz(), 1e-4F, kind + " start tz");
            assertEquals(0.56F, end.tx(), 1e-4F, kind + " end tx");
            assertEquals(-0.52F, end.ty(), 1e-4F, kind + " end ty");
            assertEquals(-0.72F, end.tz(), 1e-4F, kind + " end tz");
            assertNotEquals(start, UseAnimMath.firstPerson(kind, 0.5F, 1.0F), kind + " must animate");
        }
    }

    @Test
    void thirdPersonArmPosesAreFiniteAndTwoHandedFlagsMatch() {
        for (Kind kind : Kind.values()) {
            ArmPose pose = UseAnimMath.thirdPerson(kind, 20.0F, 1.0F);
            assertTrue(pose.isFinite(), "non-finite third-person pose for " + kind);
        }
        assertTrue(UseAnimMath.thirdPerson(Kind.BANDAGE, 15.0F, 1.0F).bothArms());
        assertTrue(UseAnimMath.thirdPerson(Kind.SPLINT, 15.0F, 1.0F).bothArms());
        assertTrue(UseAnimMath.thirdPerson(Kind.SURGERY, 15.0F, 1.0F).bothArms());
        assertTrue(UseAnimMath.thirdPerson(Kind.MEDKIT, 15.0F, 1.0F).bothArms());
        assertFalse(UseAnimMath.thirdPerson(Kind.EAT, 15.0F, 1.0F).bothArms());
        assertFalse(UseAnimMath.thirdPerson(Kind.DRINK, 15.0F, 1.0F).bothArms());
        assertFalse(UseAnimMath.thirdPerson(Kind.PILLS, 15.0F, 1.0F).bothArms());
        assertFalse(UseAnimMath.thirdPerson(Kind.INJECT, 15.0F, 1.0F).bothArms());
    }
}
