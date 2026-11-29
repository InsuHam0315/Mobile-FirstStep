package com.example.firststep.map;

import static org.junit.Assert.assertEquals;

import com.example.firststep.game.device.authored.ArrivalPolicy;
import com.example.firststep.game.device.authored.ArrivalPolicy.Verdict;
import org.junit.Test;

public final class SoftwareFieldEntranceTest {
    private static final long NOW = 30_000_000_000L;

    // The student's measured location at the glass entrance, independent of the production constant.
    private static final double ENTRANCE_LAT = 35.945430;
    private static final double ENTRANCE_LON = 126.682754;

    @Test public void surveyedFixOpensWhileRoadAndUncertainBoundaryDoNot() {
        assertEquals(Verdict.ADMITTED, evaluate(ENTRANCE_LAT, 6, NOW, false));
        assertEquals(Verdict.ADMITTED, evaluate(ENTRANCE_LAT + 0.0001, 6, NOW, false));
        assertEquals(Verdict.NOT_ARRIVED, evaluate(ENTRANCE_LAT + 0.0002, 6, NOW, false));
        assertEquals(Verdict.NOT_ARRIVED, evaluate(ENTRANCE_LAT + 0.0004, 6, NOW, false));
    }

    @Test public void centerStillRequiresTrustworthyLiveEvidence() {
        assertEquals(Verdict.STALE, evaluate(ENTRANCE_LAT, 6, NOW - 10_000_000_001L, false));
        assertEquals(Verdict.STALE, evaluate(ENTRANCE_LAT, 6, NOW + 1, false));
        assertEquals(Verdict.LOW_ACCURACY, evaluate(ENTRANCE_LAT, 16, NOW, false));
        assertEquals(Verdict.MOCK, evaluate(ENTRANCE_LAT, 6, NOW, true));
    }

    private Verdict evaluate(double latitude, float accuracy, long time, boolean mock) {
        ArrivalPolicy.Fix fix = new ArrivalPolicy.Fix(latitude, ENTRANCE_LON, accuracy, time, mock);
        return ArrivalPolicy.evaluate(SoftwareFieldEntrance.REGION, fix, NOW);
    }
}
