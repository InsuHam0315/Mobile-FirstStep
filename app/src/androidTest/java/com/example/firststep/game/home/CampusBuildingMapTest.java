package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CampusBuildingMapTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test public void searchesPublishedRoomAndRetainsSelectionAcrossRecreation() {
        try (ActivityScenario<RouteMapActivity> scenario =
                     ActivityScenario.launch(RouteMapActivity.browseIntent(context))) {
            onView(withId(R.id.map_building_lookup)).perform(click());
            onView(withHint(R.string.map_building_query))
                    .perform(replaceText("0 unavailable"), closeSoftKeyboard());
            onView(withText(R.string.map_building_empty)).check(matches(isDisplayed()));
            onView(withHint(R.string.map_building_query))
                    .perform(replaceText("151-104"), closeSoftKeyboard());
            onView(withText("디지털정보관")).perform(click());
            assertPublishedDetails();

            onView(withText(R.string.map_building_office)).check(matches(isDisplayed()));

            scenario.recreate();
            assertPublishedDetails();
            onView(withText(R.string.map_dialog_close)).perform(click());
            onView(withId(R.id.map_building_selection)).check(matches(isDisplayed()));
            onView(withId(R.id.map_official_tour)).check(matches(isDisplayed()));
            onView(withId(R.id.map_facility_lookup)).check(matches(isDisplayed()));
        }
    }

    @Test public void officeShortcutOpensThePublishedBuildingDirectly() {
        try (ActivityScenario<RouteMapActivity> ignored =
                     ActivityScenario.launch(RouteMapActivity.digitalInformationHallIntent(context))) {
            assertPublishedDetails();
            onView(withText(R.string.map_building_office)).check(doesNotExist());
        }
    }

    private static void assertPublishedDetails() {
        onView(withText(containsString("1층 151-104호"))).check(matches(isDisplayed()));
        onView(withText(R.string.map_building_source)).check(matches(isDisplayed()));
    }
}
