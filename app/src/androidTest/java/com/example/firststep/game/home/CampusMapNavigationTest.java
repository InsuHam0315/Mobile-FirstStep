package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.content.Context;
import android.graphics.Bitmap;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.map.CampusBuildingDirectory;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CampusMapNavigationTest {
    @Test public void roadmapReturnsToMapAndHallSearchOpensPlacePanel() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        try (ActivityScenario<RouteMapActivity> screen =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            onView(withId(R.id.map_building_lookup)).perform(click());
            onView(withId(R.id.building_search_query)).perform(replaceText("보건실"), closeSoftKeyboard());
            onView(withText("보건진료소")).perform(click());
            onView(withText(R.string.map_facility_guide)).check(matches(isDisplayed()));
            onView(withText(android.R.string.ok)).perform(click());
            onView(withId(R.id.map_frame_campus)).perform(click());
            onView(withId(R.id.map_official_tour)).perform(click());
            onView(withId(R.id.campus_web_root)).check(matches(isDisplayed()));
            onView(withId(R.id.campus_web_close)).perform(click());
            onView(withId(R.id.map_building_lookup)).perform(click());
            onView(withId(R.id.building_search_query)).perform(replaceText("자연과학"), closeSoftKeyboard());
            onView(withText(CampusBuildingDirectory.find("natural-science-4").name)).check(matches(isDisplayed()));
            capture(context, "map-search.png");
            onView(withId(R.id.building_search_query)).perform(replaceText("151-101"), closeSoftKeyboard());
            onView(withText("디지털정보관")).perform(click());
            onView(withId(R.id.map_place_card)).check(matches(isDisplayed()));
            onView(withId(R.id.map_building_lookup)).perform(click());
            onView(withId(R.id.building_search_query)).perform(replaceText("디지털정보"), closeSoftKeyboard());
            onView(withText("디지털정보관")).perform(click());
            onView(withId(R.id.map_room_directions)).check(matches(isDisplayed()));
            onView(withId(R.id.map_room_directions)).check(matches(withText(org.hamcrest.Matchers.containsString("3층　컴퓨터정보공학과\n4층　간호학과"))));
            capture(context, "map-place.png");
            onView(withId(R.id.map_place_office)).perform(androidx.test.espresso.action.ViewActions.scrollTo()).check(matches(isDisplayed()));
        }
    }

    private static void capture(Context context, String filename) throws Exception {
        if (!"true".equals(InstrumentationRegistry.getArguments().getString("campusMapScreenshot"))) return;
        Bitmap image = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try (FileOutputStream file = new FileOutputStream(new File(context.getExternalFilesDir(null), filename))) {
            org.junit.Assert.assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, file));
        } finally {
            image.recycle();
        }
    }
}
