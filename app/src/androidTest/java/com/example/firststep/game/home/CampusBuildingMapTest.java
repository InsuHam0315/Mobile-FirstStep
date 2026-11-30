package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.allOf;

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
            onView(withHint(R.string.map_building_query)).inRoot(isDialog())
                    .perform(replaceText("0 unavailable"), closeSoftKeyboard());
            onView(withText(R.string.map_building_empty)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withHint(R.string.map_building_query)).inRoot(isDialog())
                    .perform(replaceText("151-104"), closeSoftKeyboard());
            onView(withText("디지털정보관")).inRoot(isDialog()).perform(click());
            assertPublishedDetails();

            onView(withText(R.string.map_building_office)).check(matches(isDisplayed()));

            scenario.recreate();
            assertPublishedDetails();
            onView(withText(R.string.map_dialog_close)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.map_building_selection)).check(matches(isDisplayed()));
            onView(withId(R.id.map_official_tour)).check(matches(isDisplayed()));
            onView(withId(R.id.map_facility_lookup)).check(matches(isDisplayed()));
        }
    }

    @Test public void campusTourOpensInsideAppAndClosesBackToMap() {
        try (ActivityScenario<RouteMapActivity> ignored =
                     ActivityScenario.launch(RouteMapActivity.browseIntent(context))) {
            onView(withId(R.id.map_official_tour)).perform(click());
            onView(withId(R.id.campus_web_root)).check(matches(isDisplayed()));
            onView(withId(R.id.campus_web_close)).perform(click());
            onView(withId(R.id.map_official_tour)).check(matches(isDisplayed()));
        }
    }

    @Test public void officeShortcutOpensThePublishedBuildingDirectly() {
        try (ActivityScenario<RouteMapActivity> ignored =
                     ActivityScenario.launch(RouteMapActivity.digitalInformationHallIntent(context))) {
            onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
            onView(withId(R.id.map_location)).check(matches(isDisplayed()));
            onView(withId(R.id.map_official_tour)).check(matches(isDisplayed()));
            onView(withId(R.id.map_building_selection))
                    .check(matches(withText(containsString("1층 151-104호"))))
                    .perform(click());
            assertPublishedDetails();
            onView(withText(R.string.map_building_office)).check(doesNotExist());
        }
    }

    @Test public void classroomSearchAndTimetableLinkKeepRoomSeparateFromOffice() {
        try (ActivityScenario<RouteMapActivity> scenario =
                     ActivityScenario.launch(RouteMapActivity.buildingSearchIntent(context))) {
            onView(withHint(R.string.map_building_query)).inRoot(isDialog()).perform(replaceText("151-102호실"), closeSoftKeyboard());
            onView(withText("디지털정보관")).inRoot(isDialog()).perform(click());
            assertClassroomCard();
            scenario.recreate();
            assertClassroomCard();
            onView(withId(R.id.map_place_dismiss)).perform(click());
            onView(withId(R.id.map_building_lookup)).check(matches(isDisplayed()));
        }
        try (ActivityScenario<RouteMapActivity> ignored =
                     ActivityScenario.launch(RouteMapActivity.mobileProgrammingRoomIntent(context))) {
            assertClassroomCard();
            ignored.onActivity(activity -> {
                int mapHeight = activity.findViewById(R.id.campus_map).getHeight();
                int cardHeight = activity.findViewById(R.id.map_place_card).getHeight();
                org.junit.Assert.assertTrue(Math.abs(mapHeight - cardHeight) <= 1);
            });
            if (InstrumentationRegistry.getArguments().containsKey("roomScreenshot")) {
                android.graphics.Bitmap shot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                        new java.io.File(context.getExternalFilesDir(null), "room-guide.png"))) {
                    shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                } catch (java.io.IOException e) { throw new AssertionError(e); }
                finally { shot.recycle(); }
            }
            onView(withId(R.id.map_building_selection)).perform(click());
            onView(withId(android.R.id.message)).inRoot(isDialog()).check(matches(withText(containsString("151-102호"))));
            onView(withText(R.string.map_building_office)).check(doesNotExist());
        }
    }

    @Test public void tappingPublicBuildingPinOpensItsPlaceCard() {
        try (ActivityScenario<RouteMapActivity> ignored =
                     ActivityScenario.launch(RouteMapActivity.buildingIntent(context, "central-library"))) {
            onView(withId(R.id.map_place_dismiss)).perform(click());
            onView(withId(R.id.campus_map)).perform(click());
            onView(withId(R.id.map_building_selection)).check(matches(withText(containsString("중앙도서관"))));
        }
    }

    private static void assertClassroomCard() {
        onView(withId(R.id.map_building_selection)).check(matches(withText(containsString("AI기반모바일프로그래밍 · 151-102호"))));
        onView(withId(R.id.map_room_directions)).check(matches(withText(containsString("1층 · 151-102호"))));
        onView(withId(R.id.map_room_entrance)).check(matches(isDisplayed()));
    }

    private static void assertPublishedDetails() {
        onView(allOf(withId(android.R.id.message), withText(containsString("1층 151-104호")))).inRoot(isDialog())
                .check(matches(isDisplayed()));
        onView(withText(R.string.map_building_source)).inRoot(isDialog()).check(matches(isDisplayed()));
    }

    @Test public void searchShortcutRetainsCategoryAndFindsDining() {
        try (ActivityScenario<RouteMapActivity> scenario =
                     ActivityScenario.launch(RouteMapActivity.buildingSearchIntent(context))) {
            onView(withHint(R.string.map_building_query)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText("식당")).inRoot(isDialog()).perform(click());
            scenario.recreate();
            onView(withText("제1학생회관")).inRoot(isDialog()).perform(click());
            onView(withId(R.id.map_building_selection)).perform(click());
            onView(allOf(withId(android.R.id.message), withText(containsString("학생식당"))))
                    .check(matches(isDisplayed()));
            onView(withText(R.string.map_dialog_close)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.game_main_navigation)).check(matches(isDisplayed()));
        }
    }
}
