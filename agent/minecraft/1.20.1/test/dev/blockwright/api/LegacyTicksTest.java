package dev.blockwright.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LegacyTicksTest {
    private final LegacyTicks clock = new LegacyTicks();

    @Test
    void frozenWorldCanStepThenSprintWithoutAnExtraSimulationTick() {
        clock.setFrozen(true);
        assertEquals(150, clock.beginTick(150, 100));
        assertFalse(clock.runsNormally());

        assertTrue(clock.stepGameIfPaused(2));
        assertEquals(200, clock.beginTick(200, 150));
        assertTrue(clock.runsNormally());
        assertTrue(clock.isSteppingForward());
        assertEquals(250, clock.beginTick(250, 200));
        assertTrue(clock.runsNormally());
        assertFalse(clock.isSteppingForward());
        clock.beginTick(300, 250);
        assertFalse(clock.runsNormally());

        assertFalse(clock.requestGameToSprint(2));
        assertEquals(350, clock.beginTick(350, 300));
        assertEquals(300, clock.finishTick(350));
        assertTrue(clock.runsNormally());
        assertTrue(clock.isSprinting());
        assertEquals(355, clock.beginTick(350, 305));
        assertEquals(305, clock.finishTick(355));
        assertTrue(clock.runsNormally());
        assertFalse(clock.isSprinting());
        assertEquals(355, clock.beginTick(355, 310));
        assertFalse(clock.runsNormally());
        assertTrue(clock.isFrozen());
    }

    @Test
    void sprintPreservesTheSimulationBudgetWithoutSleepingOrChangingTheNextNormalTick() {
        clock.setTickRate(40);
        clock.requestGameToSprint(1);
        long deadline = clock.beginTick(150, 100);
        assertEquals(125, deadline);
        assertFalse(clock.isSprinting());
        assertEquals(100, clock.finishTick(deadline));

        long normal = clock.beginTick(150, 103);
        assertEquals(125, normal);
        assertEquals(normal, clock.finishTick(normal));
    }

    @Test
    void cancellationPreservesTheOriginalFreezeState() {
        for (boolean frozen : new boolean[]{false, true}) {
            clock.setFrozen(frozen);
            assertFalse(clock.requestGameToSprint(5));
            assertTrue(clock.requestGameToSprint(3));
            clock.stopSprinting();
            assertEquals(150, clock.beginTick(150, 100));
            assertEquals(!frozen, clock.runsNormally());
        }
    }

    @Test
    void accumulatesFractionalDelaysAndResetsRate() {
        clock.setTickRate(80);
        assertEquals(112, clock.beginTick(150, 100));
        assertEquals(125, clock.beginTick(162, 112));
        clock.setTickRate(20);
        assertEquals(175, clock.beginTick(175, 125));
        assertThrows(IllegalArgumentException.class, () -> clock.setTickRate(Float.NaN));
    }
}
