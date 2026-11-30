package com.example.firststep.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.example.firststep.game.device.authored.ArrivalPolicy;
import com.example.firststep.game.device.authored.ArrivalPolicy.Verdict;
import com.example.firststep.game.device.authored.ArrivalRegion;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public final class LibraryFieldEntranceTest {
    private static final long NOW = 30_000_000_000L;
    // Deliberately outside the campus; these coordinates exist only in the test fixture.
    private static final String SURVEY = "buildingId=hwangryong-library\nverified=true\nsurveyReference=unit-test\n"
            + "latitude=1.0\nlongitude=2.0\nradiusMeters=25\n";

    @Test public void missingUnverifiedWrongBuildingOrMalformedSurveyNeverOpens() throws IOException {
        assertNull(parse(""));
        assertNull(parse(SURVEY.replace("verified=true", "verified=false")));
        assertNull(parse(SURVEY.replace("unit-test", " ")));
        assertNull(parse(SURVEY.replace("hwangryong-library", "central-library")));
        assertNull(parse(SURVEY.replace("latitude=1.0", "latitude=NaN")));
        assertNull(parse(SURVEY.replace("radiusMeters=25", "radiusMeters=text")));
        assertNull(parse(SURVEY.replace("radiusMeters=25", "radiusMeters=0")));
    }

    @Test public void configuredGateRequiresFreshPreciseRealFixInsideTheWholeRegion() throws IOException {
        ArrivalRegion region = parse(SURVEY);
        assertNotNull(region);
        assertEquals(Verdict.ADMITTED, verdict(region, 1, 6, NOW, false));
        assertEquals(Verdict.NOT_ARRIVED, verdict(region, 1.0002, 6, NOW, false));
        assertEquals(Verdict.LOW_ACCURACY, verdict(region, 1, 16, NOW, false));
        assertEquals(Verdict.MOCK, verdict(region, 1, 1, NOW, true));
        assertEquals(Verdict.STALE, verdict(region, 1, 1, NOW - 10_000_000_001L, false));
        assertEquals(Verdict.INVALID, verdict(null, 1, 1, NOW, false));
    }

    private ArrivalRegion parse(String data) throws IOException {
        return LibraryFieldEntrance.readSurvey(new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));
    }

    private Verdict verdict(ArrivalRegion region, double latitude, float accuracy, long timestamp, boolean mock) {
        return ArrivalPolicy.evaluate(region, new ArrivalPolicy.Fix(latitude, 2, accuracy, timestamp, mock), NOW);
    }
}
