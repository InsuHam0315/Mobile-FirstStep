package com.example.firststep;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.game.device.authored.ArrivalPolicy;
import com.example.firststep.game.tours.FieldLookControls;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import java.util.concurrent.atomic.AtomicReference;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Synthetic foreground fixes test navigation, not physical reception at the entrance. */
@RunWith(AndroidJUnit4.class)
public final class SoftwareFieldJourneyTest {
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();

  @Test public void softwareVisitFromDepartmentFindsKangrinThenTheOffice() {
    Context context = instrumentation.getTargetContext();
    try (ActivityScenario<StudentTourActivity> overview =
             ActivityScenario.launch(StudentTourActivity.intent(context, "소프트웨어학과"))) {
      waitForView(StudentTourActivity.class, R.id.game_student_tour_title, "소프트웨어학과");
      onView(withText(R.string.student_tour_visit)).perform(reveal(), click());
      RouteMapActivity map = waitForView(RouteMapActivity.class, R.id.campus_map);
      instrumentation.runOnMainSync(() -> {
        assertFalse(map.findViewById(R.id.map_official_tour).isShown());
        assertFalse(map.findViewById(R.id.map_building_lookup).isShown());
        long now = SystemClock.elapsedRealtimeNanos();
        map.acceptFieldFix(new ArrivalPolicy.Fix(35.946430, 126.682754, 6f, now, false), now);
        assertFalse(map.isFinishing());
        map.acceptFieldFix(new ArrivalPolicy.Fix(35.945430, 126.682754, 6f, now, true), now);
        assertFalse(map.isFinishing());
        map.acceptFieldFix(new ArrivalPolicy.Fix(35.945430, 126.682754, 6f, now, false), now);
      });

      FieldLookControls.await(R.id.field_discovery_alternative);
      onView(withText(R.string.field_arrival_title)).check(matches(isDisplayed()));
      onView(withText(R.string.field_arrival_camera)).check(matches(isDisplayed()));
      if ("true".equals(InstrumentationRegistry.getArguments().getString("externalFieldRotation"))) {
        onView(withId(R.id.field_discovery_retry)).perform(click());
        FieldLookControls.await(R.id.field_look_manual);
        onView(withId(R.id.field_discovery_kangrin)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
        android.util.Log.i("FieldLookJourney", "Waiting for virtual device to turn");
        FieldLookControls.await(R.id.field_discovery_kangrin);
      } else {
        FieldLookControls.startManualSearch();
        onView(withId(R.id.field_more_hint)).perform(click());
        onView(withText(R.string.field_next_hint)).perform(click());
        FieldLookControls.turnTowardKangrin();
      }
      onView(withId(R.id.field_discovery_kangrin)).perform(reveal(), click());
      waitForView(StudentTourActivity.class, R.id.game_student_tour_title,
          context.getString(R.string.student_tour_field_intro_title));
      onView(withText(R.string.student_tour_open_quiz)).check(doesNotExist());
      onView(withText("사무실 찾기")).perform(reveal(), click());
      onView(withId(R.id.office_notes_toggle)).perform(reveal(), click());
      onView(withId(R.id.office_notes_option_a)).perform(reveal(), click());
      onView(withText(R.string.office_notes_wrong_building)).perform(reveal()).check(matches(isDisplayed()));
      onView(withId(R.id.office_notes_option_b)).perform(reveal(), click());
      onView(withId(R.id.office_notes_option_a)).perform(reveal(), click());
      onView(withText(R.string.office_notes_plaque)).perform(reveal()).check(matches(isDisplayed()));
      onView(withId(R.id.software_office_answer)).check(matches(withText("")));
      onView(withId(R.id.office_notes_toggle)).perform(reveal(), click());
      onView(withId(R.id.field_office_hints)).perform(reveal(), click());
      onView(withText(R.string.field_office_hint_one)).perform(reveal()).check(matches(isDisplayed()));
      onView(withId(R.id.field_office_hints)).perform(reveal(), click());
      onView(withText(R.string.field_office_hint_two)).perform(reveal()).check(matches(isDisplayed()));
      onView(withId(R.id.software_office_answer)).perform(reveal(), replaceText("151-104"), closeSoftKeyboard());
      onView(withId(R.id.software_office_submit)).perform(reveal(), click());
      onView(withText("소프트웨어학과 사무실 방문 확인")).perform(reveal()).check(matches(isDisplayed()));
    }
  }

  /** Centre the real control within the padded viewport before the Espresso tap. */
  private static ViewAction reveal() {
    return new ViewAction() {
      @Override public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
      @Override public String getDescription() { return "reveal the field journey control"; }
      @Override public void perform(UiController ui, View view) {
        ViewParent parent = view.getParent();
        while (parent != null && !(parent instanceof ScrollView)) parent = parent.getParent();
        if (parent instanceof ScrollView) {
          ScrollView scroll = (ScrollView) parent;
          long deadline = SystemClock.elapsedRealtime() + 2000;
          do {
            Rect bounds = new Rect();
            view.getDrawingRect(bounds);
            scroll.offsetDescendantRectToMyCoords(view, bounds);
            int viewportHeight = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
            scroll.scrollTo(0, Math.max(0, bounds.centerY() - viewportHeight / 2 - scroll.getPaddingTop()));
            ui.loopMainThreadForAtLeast(100);
          } while (!isDisplayingAtLeast(90).matches(view) && SystemClock.elapsedRealtime() < deadline);
        }
        assertTrue("The field journey control must be reachable", isDisplayingAtLeast(90).matches(view));
      }
    };
  }

  private <T extends Activity> T waitForView(Class<T> type, int viewId) {
    return waitForView(type, viewId, null);
  }

  private <T extends Activity> T waitForView(Class<T> type, int viewId, String expectedText) {
    AtomicReference<T> result = new AtomicReference<>();
    long end = SystemClock.elapsedRealtime() + 10000;
    do {
      instrumentation.runOnMainSync(() -> {
        for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
          if (!type.isInstance(activity) || activity.isFinishing()) continue;
          View view = activity.findViewById(viewId);
          if (view == null || !view.isShown() || !view.hasWindowFocus()) continue;
          if (expectedText == null || (view instanceof TextView && expectedText.contentEquals(((TextView) view).getText()))) {
            result.set(type.cast(activity));
          }
        }
      });
      if (result.get() != null) return result.get();
      SystemClock.sleep(60);
    } while (SystemClock.elapsedRealtime() < end);
    throw new AssertionError("Missing " + type.getSimpleName() + " view " + viewId);
  }
}
