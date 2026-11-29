package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.view.View;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Exercise real CameraX teardown/rebind on a QA device with CAMERA pre-granted. */
@RunWith(AndroidJUnit4.class)
public final class SoftwareFieldDiscoveryTest {
  @Test public void resumeAndRecreateRequireNewUserInputBeforeIntroduction() {
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    Context context = instrumentation.getTargetContext();
    assertEquals("Prepare the QA device with CAMERA granted",
        PackageManager.PERMISSION_GRANTED, context.checkSelfPermission(Manifest.permission.CAMERA));
    Instrumentation.ActivityMonitor intro = instrumentation.addMonitor(
        StudentTourActivity.class.getName(), null, true);
    try (ActivityScenario<SoftwareFieldDiscoveryActivity> camera = ActivityScenario.launch(
        new Intent(context, SoftwareFieldDiscoveryActivity.class))) {
      boolean fallbackSelected = awaitAvailableAction(camera) == R.id.field_discovery_alternative;
      if (fallbackSelected) {
        onView(withId(R.id.field_discovery_alternative)).perform(scrollTo(), click());
      }
      camera.moveToState(Lifecycle.State.CREATED);
      camera.moveToState(Lifecycle.State.RESUMED);
      camera.recreate();
      int action = awaitAvailableAction(camera);
      if (fallbackSelected) {
        assertEquals("A deliberate camera-free selection survives recreation",
            R.id.field_discovery_kangrin, action);
      } else if (action == R.id.field_discovery_alternative) {
        onView(withId(action)).perform(scrollTo(), click());
      }
      assertEquals("A preview or lifecycle callback alone cannot find Kangrin", 0, intro.getHits());
      onView(withId(R.id.field_discovery_kangrin)).perform(scrollTo(), click());
      instrumentation.waitForIdleSync();
      assertEquals(1, intro.getHits());
    } finally {
      instrumentation.removeMonitor(intro);
    }
  }

  private int awaitAvailableAction(ActivityScenario<SoftwareFieldDiscoveryActivity> scenario) {
    long deadline = SystemClock.elapsedRealtime() + 15000;
    int[] action = {View.NO_ID};
    while (action[0] == View.NO_ID && SystemClock.elapsedRealtime() < deadline) {
      scenario.onActivity(activity -> {
        if (activity.findViewById(R.id.field_discovery_kangrin).isShown()) {
          action[0] = R.id.field_discovery_kangrin;
        } else if (activity.findViewById(R.id.field_discovery_alternative).isShown()) {
          action[0] = R.id.field_discovery_alternative;
        }
      });
      if (action[0] == View.NO_ID) SystemClock.sleep(50);
    }
    assertTrue("A live preview or explicit camera-free option must become available",
        action[0] != View.NO_ID);
    return action[0];
  }
}
