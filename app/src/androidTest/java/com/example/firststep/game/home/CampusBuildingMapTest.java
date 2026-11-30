package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.allOf;

import android.content.Context;
import android.graphics.Bitmap;
import com.example.firststep.BuildConfig;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.FileOutputStream;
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

    @Test public void campusMapExposesProviderAndBuildingInformation() throws Exception {
        try (ActivityScenario<RouteMapActivity> scenario =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
            if (BuildConfig.NAVER_MAP_CONFIGURED) {
                onView(withId(com.naver.maps.map.R.id.navermap_logo)).check(matches(isDisplayed()));
            } else {
                onView(withId(R.id.naver_map_view)).check(doesNotExist());
                onView(withId(R.id.map_provider_status)).check(matches(
                        allOf(isDisplayed(), withText(R.string.map_provider_missing))));
            }
            if ("true".equals(InstrumentationRegistry.getArguments().getString("campusMapScreenshot"))) {
                awaitNativeMapForCapture(scenario);
                Bitmap shot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                org.junit.Assert.assertNotNull(shot);
                try (FileOutputStream out = new FileOutputStream(
                        new File(context.getExternalFilesDir(null), "campus-map.png"))) {
                    org.junit.Assert.assertTrue(shot.compress(Bitmap.CompressFormat.PNG, 100, out));
                } finally {
                    shot.recycle();
                }
            }
            onView(withId(R.id.map_more_actions)).perform(click());
            onView(withText(R.string.map_information)).perform(click());
            onView(withText(R.string.map_information_details)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(android.R.string.ok)).inRoot(isDialog()).perform(click());
        }
    }

    private static void awaitNativeMapForCapture(ActivityScenario<RouteMapActivity> screen) {
        if (!BuildConfig.NAVER_MAP_CONFIGURED) return;
        java.util.concurrent.atomic.AtomicReference<com.naver.maps.map.NaverMap> sdk =
                new java.util.concurrent.atomic.AtomicReference<>();
        screen.onActivity(activity -> {
            com.naver.maps.map.MapView view = activity.findViewById(R.id.naver_map_view);
            view.getMapAsync(sdk::set);
        });
        long deadline = android.os.SystemClock.uptimeMillis() + 20000;
        boolean[] ready = {false};
        do {
            screen.onActivity(activity -> ready[0] = sdk.get() != null && sdk.get().isFullyRendered());
            if (ready[0]) return;
            android.os.SystemClock.sleep(100);
        } while (android.os.SystemClock.uptimeMillis() < deadline);
        org.junit.Assert.fail("NAVER map did not finish rendering before capture");
    }

    private static androidx.test.espresso.ViewAction awaitKeyboard(boolean visible) {
        return new androidx.test.espresso.ViewAction() {
            public org.hamcrest.Matcher<android.view.View> getConstraints() { return hasFocus(); }
            public String getDescription() { return "Wait for the search keyboard visibility: " + visible; }
            public void perform(androidx.test.espresso.UiController ui, android.view.View field) {
                long end = android.os.SystemClock.uptimeMillis() + 5000;
                do {
                    androidx.core.view.WindowInsetsCompat insets =
                            androidx.core.view.ViewCompat.getRootWindowInsets(field);
                    if (insets != null && insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == visible) return;
                    ui.loopMainThreadForAtLeast(50);
                } while (android.os.SystemClock.uptimeMillis() < end);
                org.junit.Assert.fail("Soft keyboard visibility did not become " + visible);
            }
        };
    }

    @Test public void mapTabSearchFocusesInputAndOpensRoom151101() {
        try (ActivityScenario<RouteMapActivity> screen =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            onView(withId(R.id.map_building_lookup)).perform(click());
            onView(withHint(R.string.map_building_query)).inRoot(isDialog())
                    .check(matches(allOf(isDisplayed(), hasFocus())))
                    .perform(awaitKeyboard(true), typeText("151-101"), closeSoftKeyboard(), awaitKeyboard(false));
            androidx.test.espresso.Espresso.onData(org.hamcrest.Matchers.hasToString("디지털정보관"))
                    .inRoot(isDialog()).perform(click());
            onView(withId(R.id.map_place_card)).check(matches(isDisplayed()));
            onView(withId(R.id.map_building_selection)).check(matches(allOf(
                    withText(containsString("디지털정보관")), withText(containsString("151-101")))));
            onView(withId(R.id.map_room_directions)).check(matches(allOf(
                    isDisplayed(), withText(containsString("151-101")))));
        }
    }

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
            onView(withId(R.id.map_place_dismiss)).inRoot(isDialog()).perform(click());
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
                    .check(matches(withText(containsString("학과사무실 151-104호"))))
                    .perform(click());
            assertPublishedDetails();
            onView(withId(R.id.map_place_office)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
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
                awaitNativeMapForCapture(ignored);
                android.graphics.Bitmap shot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                        new java.io.File(context.getExternalFilesDir(null), "room-guide.png"))) {
                    shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                } catch (java.io.IOException e) { throw new AssertionError(e); }
                finally { shot.recycle(); }
            }
            onView(withId(R.id.map_building_selection)).check(matches(org.hamcrest.Matchers.not(
                    androidx.test.espresso.matcher.ViewMatchers.isClickable())));
            onView(withId(R.id.map_class_building_info)).perform(androidx.test.espresso.action.ViewActions.scrollTo())
                    .check(matches(withText(containsString("151-104호"))));
            onView(withId(R.id.map_place_office)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
        }
    }

    @Test public void tappingPublicBuildingPinOpensItsPlaceCard() {
        assumeTrue("Marker picking requires a configured NAVER Maps SDK", BuildConfig.NAVER_MAP_CONFIGURED);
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
        onView(allOf(withId(R.id.map_room_directions), withText(containsString("학과사무실 151-104호")))).inRoot(isDialog())
                .check(matches(isDisplayed()));
        onView(withText("학교 출처 보기")).check(doesNotExist());
    }

    @Test public void searchShortcutRetainsCategoryAndFindsDining() {
        try (ActivityScenario<RouteMapActivity> scenario =
                     ActivityScenario.launch(RouteMapActivity.buildingSearchIntent(context))) {
            onView(withHint(R.string.map_building_query)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText("식당")).inRoot(isDialog()).perform(click());
            scenario.recreate();
            onView(withHint(R.string.map_building_query)).inRoot(isDialog())
                    .perform(awaitKeyboard(true), closeSoftKeyboard(), awaitKeyboard(false));
            onView(withText("제1학생회관")).inRoot(isDialog()).perform(click());
            onView(withId(R.id.map_room_directions)).check(matches(withText(containsString("학생식당"))));
            onView(withId(R.id.map_room_entrance)).check(matches(isDisplayed()));
            onView(withId(R.id.map_place_dismiss)).perform(click());
            onView(withId(R.id.game_main_navigation)).check(matches(isDisplayed()));
        }
    }
}
