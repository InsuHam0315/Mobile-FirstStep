package com.example.firststep.game.identity;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;

import android.app.Activity;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.tours.FieldLookControls;
import com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class LibraryDiscoveryResultTest {
  private final FakeIdentityRuntime runtime = new FakeIdentityRuntime();

  @Before public void signIn() {
    runtime.uid = "library-encounter-student";
    H07VariantFactory.setTestFactory(() -> runtime);
  }

  @After public void clearSession() { H07VariantFactory.setTestFactory(null); }

  private ActivityScenario<SoftwareFieldDiscoveryActivity> launch() {
    return ActivityScenario.launchActivityForResult(SoftwareFieldDiscoveryActivity.libraryIntent(
        ApplicationProvider.getApplicationContext(), runtime.uid));
  }

  @Test public void touchingVisibleKangrinReturnsSuccess() {
    try (ActivityScenario<SoftwareFieldDiscoveryActivity> screen = launch()) {
      FieldLookControls.startManualSearch();
      screen.recreate();
      FieldLookControls.turnTowardKangrin();
      onView(withId(R.id.field_discovery_kangrin)).perform(click());
      assertEquals(Activity.RESULT_OK, screen.getResult().getResultCode());
    }
  }

  @Test public void leavingOrLosingTheOwnerCancelsDiscovery() {
    try (ActivityScenario<SoftwareFieldDiscoveryActivity> screen = launch()) {
      onView(withId(R.id.field_discovery_back)).perform(click());
      assertEquals(Activity.RESULT_CANCELED, screen.getResult().getResultCode());
    }
    try (ActivityScenario<SoftwareFieldDiscoveryActivity> screen = launch()) {
      FieldLookControls.startManualSearch();
      FieldLookControls.turnTowardKangrin();
      InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> runtime.switchTo("another-student"));
      assertEquals(Activity.RESULT_CANCELED, screen.getResult().getResultCode());
    }
  }
}
