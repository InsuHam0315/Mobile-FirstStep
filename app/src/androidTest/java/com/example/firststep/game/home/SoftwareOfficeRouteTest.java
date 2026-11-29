package com.example.firststep.game.home;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.SoftwareOfficeActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SoftwareOfficeRouteTest {
    @Test
    public void officialDetailsAndMapAreReachableAndBackReturnsToOffice() {
        try (ActivityScenario<SoftwareOfficeActivity> office = ActivityScenario.launch(
                SoftwareOfficeActivity.createIntent(
                        InstrumentationRegistry.getInstrumentation().getTargetContext()))) {
            onView(withId(R.id.software_office_title)).check(matches(isDisplayed()));
            onView(withText("디지털정보관 1층 151-104호")).perform(scrollTo())
                    .check(matches(isDisplayed()));
            onView(withText("학과 사무실 전화 063-469-8911")).perform(scrollTo())
                    .check(matches(isDisplayed()));
            onView(withId(R.id.software_office_source_location)).perform(scrollTo())
                    .check(matches(isDisplayed()));
            onView(withId(R.id.software_office_source_room)).perform(scrollTo())
                    .check(matches(isDisplayed()));

            onView(withId(R.id.software_office_map)).perform(scrollTo(), click());
            onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
            onView(withId(R.id.map_building_selection))
                    .check(matches(withText(containsString("디지털정보관"))));
            pressBack();
            onView(withId(R.id.software_office_map)).check(matches(isDisplayed()));
        }
    }
}
