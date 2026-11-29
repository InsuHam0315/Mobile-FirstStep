package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.View;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.R;
import com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity;

/** Use only controls that a student can reach, including the camera-free path. */
public final class FieldLookControls {
  private FieldLookControls() {}

  public static void startManualSearch() {
    int ready = await(R.id.field_discovery_alternative, R.id.field_look_right, R.id.field_look_manual);
    if (ready == R.id.field_discovery_alternative) {
      onView(withId(ready)).perform(click());
      ready = await(R.id.field_look_right, R.id.field_look_manual);
    }
    onView(withId(R.id.field_discovery_kangrin)).check(matches(not(isDisplayed())));
    if (ready == R.id.field_look_manual) onView(withId(ready)).perform(click());
    await(R.id.field_look_right);
  }

  public static void turnTowardKangrin() {
    for (int i = 0; i < 24; i++) {
      onView(withId(R.id.field_look_right)).perform(click());
      boolean[] seen = {false};
      InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
        for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
          if (a instanceof SoftwareFieldDiscoveryActivity) {
            seen[0] = a.findViewById(R.id.field_discovery_kangrin).isShown();
          }
        }
      });
      if (seen[0]) break;
    }
    onView(withId(R.id.field_discovery_kangrin)).check(matches(isDisplayed()));
  }

  public static int await(int... ids) {
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    long deadline = SystemClock.elapsedRealtime() + 20000;
    int[] ready = {View.NO_ID};
    do {
      instrumentation.runOnMainSync(() -> {
        for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
          if (!(activity instanceof SoftwareFieldDiscoveryActivity) || !activity.hasWindowFocus()) continue;
          for (int id : ids) {
            View control = activity.findViewById(id);
            if (control != null && control.isShown() && control.isEnabled()) {
              ready[0] = id;
              return;
            }
          }
        }
      });
      if (ready[0] != View.NO_ID) return ready[0];
      SystemClock.sleep(60);
    } while (SystemClock.elapsedRealtime() < deadline);
    throw new AssertionError("Timed out waiting for discovery controls");
  }
}
