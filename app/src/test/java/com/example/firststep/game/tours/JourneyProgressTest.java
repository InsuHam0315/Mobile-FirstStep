package com.example.firststep.game.tours;

import org.junit.Test;
import static org.junit.Assert.*;

public final class JourneyProgressTest {
    @Test public void checkpointsRequirePreviousStepAndCompleteOnlyOnce() {
        JourneyProgress state = JourneyProgress.EMPTY;
        assertSame(state, state.advance(1, 100));
        for (int step = 0; step < 3; step++) {
            state = state.advance(step, 100);
            assertEquals(step + 1, state.step);
            assertEquals(step == 2 ? 100 : 0, state.completedAt);
            assertSame(state, state.advance(step, 101));
        }
        assertSame(state, state.advance(3, 200));
    }

    @Test public void mergesOfflineDevicesWithoutDroppingStepsOrMovingVisitLater() {
        JourneyProgress desk = new JourneyProgress(2, 0);
        JourneyProgress first = new JourneyProgress(3, 40), later = new JourneyProgress(3, 80);
        assertSame(first, desk.merge(first));
        assertSame(first, first.merge(desk));
        assertSame(first, first.merge(later));
        assertSame(first, later.merge(first));
    }

    @Test(expected=IllegalArgumentException.class)
    public void incompleteCheckpointCannotContainAVisitStamp() { new JourneyProgress(2, 40); }
}
