package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;

import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeLeft;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.firststep.BuildConfig;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.naver.maps.geometry.LatLng;
import com.naver.maps.map.MapView;
import com.naver.maps.map.NaverMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class MapTouchRegionsTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Test public void informationButtonOpensWithoutSelectingBuildingUnderneath() {
        try (ActivityScenario<RouteMapActivity> screen =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            onView(withId(R.id.map_info_button)).perform(click());
            onView(withText(R.string.map_information)).check(matches(isDisplayed()));
            onView(withText(android.R.string.ok)).perform(click());
            onView(withId(R.id.map_place_card)).check(matches(not(isDisplayed())));
        }
    }

    @Test public void renderingErrorOffersRetryAndClearsOnRetry() {
        assumeTrue(BuildConfig.NAVER_MAP_CONFIGURED);
        try (ActivityScenario<RouteMapActivity> screen =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            onView(withText(R.string.game_campus_map_retry)).check(matches(not(isDisplayed())));
            screen.onActivity(a -> com.naver.maps.map.NaverMapSdk.getInstance(a)
                    .getOnAuthFailedListener().onAuthFailed(null));
            onView(withText(R.string.map_provider_auth_failed)).check(matches(isDisplayed()));
            onView(withText(R.string.game_campus_map_retry)).perform(click());
            onView(withText(R.string.game_campus_map_retry)).check(matches(not(isDisplayed())));
        }
    }

    @Test public void nativeMapDragChangesCameraWithoutSelectingBuilding() throws Exception {
        assumeTrue("Panning requires the configured NAVER Maps SDK", BuildConfig.NAVER_MAP_CONFIGURED);
        try (ActivityScenario<RouteMapActivity> screen =
                     ActivityScenario.launch(RouteMapActivity.mainBrowseIntent(context))) {
            AtomicReference<NaverMap> map = new AtomicReference<>();
            CountDownLatch ready = new CountDownLatch(1);
            screen.onActivity(a -> {
                MapView view = a.findViewById(R.id.naver_map_view);
                view.getMapAsync(loaded -> {
                    map.set(loaded);
                    ready.countDown();
                });
            });
            assertTrue("Native map initialized", ready.await(10, TimeUnit.SECONDS));
            AtomicReference<LatLng> before = new AtomicReference<>();
            screen.onActivity(a -> before.set(map.get().getCameraPosition().target));
            onView(withId(R.id.naver_map_view)).perform(swipeLeft());
            long deadline = SystemClock.uptimeMillis() + 5000;
            AtomicReference<LatLng> after = new AtomicReference<>(before.get());
            do {
                screen.onActivity(a -> after.set(map.get().getCameraPosition().target));
                if (!before.get().equals(after.get())) break;
                SystemClock.sleep(50);
            } while (SystemClock.uptimeMillis() < deadline);
            assertTrue("Dragging moves the camera", !before.get().equals(after.get()));
            onView(withId(R.id.map_place_card)).check(matches(not(isDisplayed())));
        }
    }
}
