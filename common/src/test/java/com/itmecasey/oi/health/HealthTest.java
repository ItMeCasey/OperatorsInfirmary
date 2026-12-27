package com.itmecasey.oi.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HealthTest {
    @Test
    void damageWithNoPlaceKillsAfterAsMuchAsVanilla() {
        Health health = new Health();
        health.spread(19, 20);
        assertFalse(health.dead());
        health.spread(1, 20);
        assertTrue(health.dead());
    }

    @Test
    void headIsSmallAndALimbSpills() {
        Health health = new Health();
        health.damage(Part.HEAD, 7, 20);
        assertTrue(health.dead());
        health = new Health();
        health.damage(Part.LEFT_LEG, 20, 20);
        assertTrue(health.destroyed(Part.LEFT_LEG));
        assertTrue(health.lost(Part.CHEST) > 0);
        assertFalse(health.dead());
    }

    @Test
    void healingSkipsDestroyedLimbsUntilSurgery() {
        Health health = new Health();
        health.damage(Part.LEFT_ARM, 12, 20);
        health.heal(100, 20);
        assertTrue(health.destroyed(Part.LEFT_ARM));
        assertTrue(health.restore(20));
        assertFalse(health.destroyed(Part.LEFT_ARM));
        health.heal(100, 20);
        assertTrue(health.unhurt());
    }

    @Test
    void lightBleedingStopsByItselfAndASecondStateIsTheSame() {
        Health health = new Health();
        health.bleed(Part.CHEST, Health.LIGHT);
        double taken = 0;
        for (int i = 0; i < 1200; i++) {
            taken += health.tick(id -> null, 20, false, false, 1).parts().getOrDefault(Part.CHEST, 0.0);
        }
        assertEquals(10, taken);
        assertEquals(0, health.bleeding(Part.CHEST));
        health.fracture(Part.LEFT_LEG);
        assertTrue(new Health(health.save()).broken(Part.LEFT_LEG));
        assertTrue(health.pain());
    }

    @Test
    void aPenHasItsPriceLater() {
        ItemSpec pen = new ItemSpec("pen", Map.of("painless", 100.0), Set.of(), false, Set.of(), Set.of(), Map.of("delay", 10.0, "lasts", 10.0, "hydration", -20.0), "");
        Health health = new Health();
        health.use("pen", pen, 20);
        for (int i = 0; i < 40; i++) {
            health.tick(id -> pen, 20, false, false, 1);
        }
        assertEquals(80, health.hydration(), 1e-6);
    }

    @Test
    void anEmptyBodyLosesHealth() {
        Health health = new Health();
        health.energy(-100);
        double taken = 0;
        for (int i = 0; i < 400; i++) {
            taken += health.tick(id -> null, 20, false, true, 1).spread();
        }
        assertEquals(2, taken);
    }

    @Test
    void healsAddUpAndAPreventedDeathLeavesOneHealth() {
        ItemSpec heal = new ItemSpec("bandage", Map.of("heal", 4.0, "heal_ticks", 10.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        Health health = new Health();
        health.damage(Part.CHEST, 10, 20);
        health.use("a", heal, 20);
        health.use("a", heal, 20);
        for (int i = 0; i < 10; i++) {
            health.tick(id -> null, 20, false, false, 1);
        }
        assertEquals(1 - 2.0 / 17, health.left(Part.CHEST), 1e-6);
        health.damage(Part.HEAD, 30, 20);
        health.revive(20);
        assertFalse(health.dead());
        health.damage(Part.LEFT_ARM, 12, 20);
        health.heal(100, 20);
        assertFalse(health.healable());
    }

    @Test
    void painAndPensChangeAim() {
        ItemSpec focus = new ItemSpec("pen", Map.of("lasts", 100.0, "aim_sway", .4, "arms_use", .5), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        Health health = new Health();
        assertTrue(health.aim(id -> focus).none());
        health.fracture(Part.LEFT_ARM);
        health.use("focus", focus, 20);
        assertEquals(1.4 * 2 * .4, health.aim(id -> focus).sway(), 1e-9);
        assertEquals(.5, health.aim(id -> focus).arms(), 1e-9);
    }

    @Test
    void aBandagePutOnAPartTreatsThatPart() {
        ItemSpec bandage = new ItemSpec("bandage", Map.of("heal", 2.0, "heal_ticks", 1.0), Set.of("light_bleed"), false, Set.of(), Set.of(), Map.of(), "");
        Health health = new Health();
        health.bleed(Part.HEAD, Health.LIGHT);
        health.bleed(Part.LEFT_ARM, Health.LIGHT);
        health.damage(Part.CHEST, 10, 20);
        health.damage(Part.LEFT_ARM, 2, 20);
        assertTrue(health.treats(bandage, Part.LEFT_ARM));
        assertFalse(health.treats(bandage, Part.RIGHT_LEG));
        health.use("bandage", bandage, 20, Part.LEFT_ARM);
        assertEquals(0, health.bleeding(Part.LEFT_ARM));
        assertEquals(Health.LIGHT, health.bleeding(Part.HEAD));
        health.tick(name -> null, 20, false, false, 1);
        assertEquals(0, health.lost(Part.LEFT_ARM), 1e-9);
    }

    @Test
    void aSplintAndSurgeryNeedTheRightPart() {
        ItemSpec splint = new ItemSpec("splint", Map.of(), Set.of(), true, Set.of(), Set.of(), Map.of(), "");
        ItemSpec surgery = new ItemSpec("surgery", Map.of(), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        Health health = new Health();
        health.fracture(Part.RIGHT_ARM);
        health.damage(Part.LEFT_LEG, 13, 20);
        assertTrue(health.treats(splint, Part.RIGHT_ARM));
        assertFalse(health.treats(splint, Part.LEFT_LEG));
        assertTrue(health.treats(surgery, Part.LEFT_LEG));
        health.use("surgery_kit", surgery, 20, Part.LEFT_LEG);
        assertFalse(health.destroyed(Part.LEFT_LEG));
    }

    @Test
    void skillsShortenTreatmentAndStrengthenMedicine() {
        Health health = new Health();
        health.treatmentSkill(.3);
        assertEquals(.7, health.treatFactor(), 1e-9);
        assertEquals(1, health.useFactor(), 1e-9);
        ItemSpec pen = new ItemSpec("pen", Map.of("heal", 10.0, "lasts", 100.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        assertEquals(12, pen.stronger(.2).get("heal"), 1e-9);
        assertEquals(120, pen.stronger(.2).get("lasts"), 1e-9);
        health.fracture(Part.LEFT_LEG);
        health.bleed(Part.HEAD, Health.LIGHT);
        assertEquals(2, health.injuries());
    }

    @Test
    void settingsChangeTheRules() {
        ItemSpec item = new ItemSpec("pen", Map.of("heal", 10.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        assertSame(item, item.tuned());
        try {
            Tuning.healingAmount = () -> 2;
            Tuning.armHealth = () -> 1;
            assertEquals(20, item.tuned().get("heal"), 1e-9);
            assertEquals(1, Part.LEFT_ARM.share(), 1e-9);
        } finally {
            Tuning.healingAmount = () -> 1;
            Tuning.armHealth = () -> .6;
        }
    }

    @Test
    void painkillersCanAlwaysBeTakenAndSuppressPain() {
        ItemSpec pills = new ItemSpec("painkiller", Map.of("painless", 3600.0, "hydration", -3.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        ItemSpec strong = new ItemSpec("painkiller", Map.of("painless", 8400.0, "hydration", -10.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
        ItemSpec salve = new ItemSpec("painkiller", Map.of("painless", 2400.0, "heal", 3.0, "heal_ticks", 300.0), Set.of(), false, Set.of(), Set.of(), Map.of(), "");

        Health health = new Health();
        // Pre-medding before an injury is allowed
        assertTrue(health.helps(pills, false));
        assertTrue(health.helps(salve, false));

        // In pain from a fracture (even with no lost HP)
        health.fracture(Part.LEFT_LEG);
        assertTrue(health.pain());
        assertTrue(health.helps(pills, false));
        assertTrue(health.helps(salve, false));
        assertTrue(health.treats(pills, Part.HEAD));
        assertTrue(health.treats(salve, Part.LEFT_LEG));

        // Taking painkillers suppresses pain and still allows re-dosing/upgrading
        health.use("painkillers", pills, 20);
        assertFalse(health.pain());
        assertEquals(3600.0, health.get("painless"), 1e-9);
        assertTrue(health.helps(pills, false));
        assertTrue(health.helps(strong, false));

        // Taking stronger painkillers extends duration instead of shortening it
        health.use("strong_painkillers", strong, 20);
        assertEquals(8400.0, health.get("painless"), 1e-9);
    }

    @Test
    void multiUseMedsReportConfiguredUsesAndAreNotFood() {
        Map<String, Integer> expected = Map.of(
                "adrenaline_pen", 4,
                "antidote_pen", 4,
                "bandage", 5,
                "clotting_gauze", 5,
                "clotting_pen", 4,
                "focus_pen", 4,
                "morphine_pen", 4,
                "pressure_bandage", 4,
                "recovery_pen", 4,
                "splint", 3
        );
        expected.forEach((id, uses) -> {
            ItemSpec spec = new ItemSpec(id.endsWith("_pen") ? "pen" : id.equals("splint") ? "splint" : "bandage",
                    Map.of("uses", uses.doubleValue()), Set.of(), false, Set.of(), Set.of(), Map.of(), "");
            assertFalse(spec.food(), id + " should be categorized as a med");
            assertEquals(uses, spec.uses(), id + " uses mismatch");
        });
    }
}
