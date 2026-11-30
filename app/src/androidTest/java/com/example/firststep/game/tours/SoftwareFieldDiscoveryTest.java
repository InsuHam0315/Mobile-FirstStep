package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;

import android.Manifest;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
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
      onView(withText(R.string.field_arrival_camera)).perform(click());
      FieldLookControls.startManualSearch();
      FieldLookControls.turnTowardKangrin();
      camera.moveToState(Lifecycle.State.CREATED);
      camera.moveToState(Lifecycle.State.RESUMED);
      camera.recreate();
      FieldLookControls.await(R.id.field_look_right);
      onView(withId(R.id.field_discovery_kangrin)).check(matches(isDisplayed()));
      for (int i = 0; i < 6; i++) onView(withId(R.id.field_look_left)).perform(click());
      onView(withId(R.id.field_discovery_kangrin)).check(matches(not(isDisplayed())));
      FieldLookControls.turnTowardKangrin();
      assertEquals("Finding the correct direction alone must not open the intro", 0, intro.getHits());
      onView(withId(R.id.field_discovery_kangrin)).perform(click());
      instrumentation.waitForIdleSync();
      assertEquals(1, intro.getHits());
    } finally {
      instrumentation.removeMonitor(intro);
    }
  }

}
