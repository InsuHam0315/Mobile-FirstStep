package com.example.firststep.game.composition.identity;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.os.SystemClock;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.R;
import com.example.firststep.SoftwareOfficeActivity;
import com.example.firststep.game.auth.SessionInactivity;
import com.example.firststep.game.ui.identity.IdentityActivity;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SessionInactivityRouteTest {
  @Test public void retainedTaskAndChildTouchKeepLeaseUntilForegroundTimerClearsStack() {
    IdentityApplication app = ApplicationProvider.getApplicationContext();
    AndroidSessionInactivity session = app.inactivity();
    assumeTrue("Requires an isolated test process with no active account",
        session.lease().recorded() == null);
    AtomicLong elapsed = new AtomicLong(SystemClock.elapsedRealtime());
    AtomicInteger expirations = new AtomicInteger();
    AtomicReference<Runnable> previous = new AtomicReference<>();
    main(() -> {
      session.useClockForTest(elapsed::get);
      previous.set(session.observeExpiration(expirations::incrementAndGet));
      H07VariantFactory.setTestFactory(UnconfiguredRuntime::new);
    });
    IdentityActivity replacement = null;
    try (ActivityScenario<IdentityActivity> scenario = ActivityScenario.launch(IdentityActivity.class)) {
      AtomicLong startDeadline = new AtomicLong();
      AtomicInteger taskId = new AtomicInteger();
      scenario.onActivity(host -> {
        taskId.set(host.getTaskId());
        assertTrue(session.lease().begin(SessionInactivity.Stage.GOOGLE, taskId.get()));
        assertTrue(session.lease().accept(SessionInactivity.Stage.GOOGLE, "route-test-owner"));
        startDeadline.set(session.lease().current().deadline);
        session.changed();
      });

      scenario.moveToState(Lifecycle.State.CREATED);
      elapsed.addAndGet(300_000L);
      scenario.moveToState(Lifecycle.State.RESUMED);
      scenario.recreate();
      AtomicReference<IdentityActivity> old = new AtomicReference<>();
      scenario.onActivity(host -> {
        old.set(host);
        assertEquals(taskId.get(), host.getTaskId());
        assertEquals(startDeadline.get(), session.lease().current().deadline);
        host.startActivity(SoftwareOfficeActivity.createIntent(host));
      });

      SoftwareOfficeActivity child = awaitResumed(SoftwareOfficeActivity.class);
      onView(withId(R.id.software_office_title)).perform(click());
      main(() -> {
        long refreshed = session.lease().current().deadline;
        assertTrue(refreshed >= startDeadline.get() + 300_000L);
        assertEquals(0, expirations.get());
        long shift = refreshed - SystemClock.elapsedRealtime() - 300L;
        session.useClockForTest(() -> SystemClock.elapsedRealtime() + shift);
        session.changed(); // Schedule the actual foreground timer against the advanced clock.
      });

      replacement = awaitResumed(IdentityActivity.class);
      IdentityActivity root = replacement;
      main(() -> {
        assertNotSame(old.get(), root);
        assertTrue(root.isTaskRoot());
        assertTrue(child.isFinishing());
        assertEquals(1, expirations.get());
        assertNull(root.stateForTest().getUid());
        assertTrue(root.findViewById(R.id.game_identity_welcome).isShown());
        assertNull("The replacement login root consumes the marker", session.lease().recorded());
      });
    } finally {
      IdentityActivity root = replacement;
      main(() -> {
        if (root != null) root.finish();
        H07VariantFactory.setTestFactory(null);
        session.lease().clear();
        session.useClockForTest(SystemClock::elapsedRealtime);
        session.observeExpiration(previous.get());
        session.changed();
      });
    }
  }

  private static void main(Runnable action) {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
  }

  private static <A extends Activity> A awaitResumed(Class<A> type) {
    AtomicReference<A> found = new AtomicReference<>();
    long deadline = SystemClock.elapsedRealtime() + 5000L;
    do {
      main(() -> {
        for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(Stage.RESUMED)) {
          if (type.isInstance(activity) && activity.hasWindowFocus()) {
            found.set(type.cast(activity));
            return;
          }
        }
      });
      if (found.get() != null) return found.get();
      SystemClock.sleep(30L);
    } while (SystemClock.elapsedRealtime() < deadline);
    throw new AssertionError("Expected resumed " + type.getSimpleName());
  }
}
