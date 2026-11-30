package com.example.firststep.game.ui.identity;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class VisitPassportTest {
    @Test public void firstDatesFillTwelvePlacesInOrderAndNextCardStartsAtThirteen() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = ApplicationProvider.getApplicationContext();
            View card = LayoutInflater.from(context).inflate(R.layout.visit_stamp_album, null);
            VisitPassport passport = new VisitPassport(card);
            LinearLayout grid = card.findViewById(R.id.album_grid);
            assertEquals(4, grid.getChildCount());
            assertEquals(context.getString(R.string.stamp_album_blank, 12), slot(grid, 11).getContentDescription());

            List<VisitPassport.Stamp> visits = new ArrayList<>();
            visits.add(stamp("return", 20 * 86_400_000L));
            visits.add(stamp("return", 2_000L));
            visits.add(stamp("no-completion", 0));
            for (int i = 12; i > 0; i--) visits.add(stamp("venue-" + i, (i + 2) * 86_400_000L));
            assertEquals(13, passport.bind(visits.toArray(new VisitPassport.Stamp[0])));
            String firstDate = android.text.format.DateFormat.getDateFormat(context).format(new java.util.Date(2_000L));
            assertEquals(firstDate, ((TextView) slot(grid, 0).findViewById(R.id.album_date)).getText().toString());
            String secondDate = android.text.format.DateFormat.getDateFormat(context).format(new java.util.Date(3 * 86_400_000L));
            assertEquals(secondDate, ((TextView) slot(grid, 1).findViewById(R.id.album_date)).getText().toString());
            card.findViewById(R.id.album_next).performClick();
            assertTrue(slot(grid, 0).getContentDescription().toString().startsWith("13번째 발자국, "));
            assertEquals(context.getString(R.string.stamp_album_blank, 14), slot(grid, 1).getContentDescription());
            card.findViewById(R.id.album_previous).performClick();
            assertTrue(slot(grid, 0).getContentDescription().toString().startsWith("1번째 발자국, "));
            passport.bind();
            assertEquals(context.getString(R.string.stamp_album_blank, 1), slot(grid, 0).getContentDescription());
            assertEquals("", ((TextView) slot(grid, 0).findViewById(R.id.album_date)).getText().toString());
        });
    }

    private static VisitPassport.Stamp stamp(String venue, long time) {
        return new VisitPassport.Stamp(venue, R.string.stamp_album_library, R.drawable.album_stamp_library, time);
    }

    private static View slot(LinearLayout grid, int position) {
        return ((LinearLayout) grid.getChildAt(position / 3)).getChildAt(position % 3);
    }
}
