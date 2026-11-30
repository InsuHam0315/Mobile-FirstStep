package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.widget.Button;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.firststep.R;
import com.example.firststep.game.ui.tours.CampusPairsActivity;
import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CampusPairsActivityTest {
    @Test public void restoresSelectedCardAndReturnsPostcardOnlyAfterThreeMatches() {
        Context context = ApplicationProvider.getApplicationContext();
        int[] names = {R.id.pairs_name_0, R.id.pairs_name_1, R.id.pairs_name_2};
        String[] buildings = context.getResources().getStringArray(R.array.pairs_buildings);
        String[] facilities = context.getResources().getStringArray(R.array.pairs_facilities);
        try (ActivityScenario<CampusPairsActivity> game = ActivityScenario.launchActivityForResult(
                new Intent(context, CampusPairsActivity.class))) {
            onView(withId(R.id.pairs_postcard)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            for (int i = 0; i < names.length; i++) {
                int id = names[i];
                String[] name = new String[1];
                game.onActivity(a -> name[0] = ((Button) a.findViewById(id)).getText().toString());
                int pair = Arrays.asList(buildings).indexOf(name[0]);
                onView(withId(id)).perform(scrollTo(), click());
                if (i == 0) {
                    onView(withId(id)).check(matches(isSelected()));
                    game.recreate();
                    onView(withId(id)).check(matches(isSelected()));
                }
                onView(withText(facilities[pair])).perform(scrollTo(), click());
            }
            onView(withId(R.id.pairs_again)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.pairs_postcard)).perform(scrollTo(), click());
            assertEquals(Activity.RESULT_OK, game.getResult().getResultCode());
            assertNotNull(game.getResult().getResultData().getStringExtra("arcade.postcard"));
        }
    }
}
