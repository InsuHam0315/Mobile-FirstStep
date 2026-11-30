package com.example.firststep.map;

import android.content.Context;
import com.example.firststep.R;
import com.example.firststep.game.device.authored.ArrivalRegion;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/** Only the bundled, reviewed survey can configure the Hwangryong Library arrival gate. */
public final class LibraryFieldEntrance {
    public static final String BUILDING_ID = "hwangryong-library";

    private LibraryFieldEntrance() {}

    public static ArrivalRegion verifiedRegion(Context context) {
        try (InputStream data = context.getResources().openRawResource(R.raw.library_field_entrance)) {
            return readSurvey(data);
        } catch (IOException unreadable) {
            return null;
        }
    }

    static ArrivalRegion readSurvey(InputStream data) throws IOException {
        Properties survey = new Properties();
        try {
            survey.load(data);
            if (!BUILDING_ID.equals(survey.getProperty("buildingId"))
                    || !Boolean.parseBoolean(survey.getProperty("verified"))
                    || survey.getProperty("surveyReference", "").trim().isEmpty()) return null;
            double latitude = Double.parseDouble(survey.getProperty("latitude", ""));
            double longitude = Double.parseDouble(survey.getProperty("longitude", ""));
            double radius = Double.parseDouble(survey.getProperty("radiusMeters", ""));
            return new ArrivalRegion(latitude, longitude, radius, 15f, TimeUnit.SECONDS.toNanos(10));
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
