package com.example.firststep.game.identity;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.tours.FieldLookControls;
import com.example.firststep.game.ui.tours.CommonLibraryActivity;
import com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class LibraryDiscoveryResultTest {
  private final FakeIdentityRuntime runtime = new FakeIdentityRuntime();
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();

  @Before public void signIn() {
    runtime.uid = "library-encounter-" + java.util.UUID.randomUUID();
    H07VariantFactory.setTestFactory(() -> runtime);
  }

  @After public void clearSession() { H07VariantFactory.setTestFactory(null); }

  /** Start discovery from its real parent so prompts and results share the normal task. */
  private ActivityScenario<CommonLibraryActivity> openDiscovery() {
    Context context = ApplicationProvider.getApplicationContext();
    ActivityScenario<CommonLibraryActivity> scene = ActivityScenario.launch(
        CommonLibraryActivity.intent(context, runtime.uid));
    Instrumentation.ActivityMonitor map = instrumentation.addMonitor(RouteMapActivity.class.getName(),
        new Instrumentation.ActivityResult(Activity.RESULT_OK, null), true);
    try {
      onView(withId(R.id.library_primary)).perform(scrollTo(), click());
      assertEquals(1, map.getHits());
    } finally {
      instrumentation.removeMonitor(map);
    }
    onView(withId(R.id.library_primary)).check(matches(withText(R.string.library_discovery_action)))
        .perform(scrollTo(), click());
    return scene;
  }

  @Test public void touchingVisibleKangrinReturnsSuccess() {
    try (ActivityScenario<CommonLibraryActivity> scene = openDiscovery()) {
      FieldLookControls.startManualSearch();
      FieldLookControls.summonKangrin();
      onView(withId(R.id.field_discovery_kangrin)).perform(click());
      FieldLookControls.finishDialogue();
      onView(withId(R.id.library_task_title)).check(matches(withText(R.string.library_intro_title)));
    }
  }

  @Test public void leavingReturnsCanceled() {
    try (ActivityScenario<CommonLibraryActivity> scene = openDiscovery()) {
      onView(withId(R.id.field_discovery_back)).perform(click());
      onView(withId(R.id.library_primary)).check(matches(withText(R.string.library_discovery_action)));
      onView(withId(R.id.library_answers)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }
  }

  @Test public void losingTheOwnerCancelsDiscovery() {
    try (ActivityScenario<CommonLibraryActivity> scene = openDiscovery()) {
      onView(withId(R.id.field_discovery_back)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      instrumentation.runOnMainSync(() -> runtime.switchTo("another-student"));
      long deadline = SystemClock.uptimeMillis() + 5000;
      boolean[] closed = {false};
      do {
        instrumentation.runOnMainSync(() -> closed[0] = ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(Stage.RESUMED).stream().noneMatch(a ->
                a instanceof SoftwareFieldDiscoveryActivity || a instanceof CommonLibraryActivity));
        if (closed[0]) return;
        SystemClock.sleep(50);
      } while (SystemClock.uptimeMillis() < deadline);
      fail("Previous owner's discovery or library mission remained active after account switch");
    }
  }
}
