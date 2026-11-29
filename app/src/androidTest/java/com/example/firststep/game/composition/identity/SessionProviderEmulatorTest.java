package com.example.firststep.game.composition.identity;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.SoftwareOfficeActivity;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.auth.Failure;
import com.example.firststep.game.auth.SessionInactivity;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Real SDK credentials and Android tasks, restricted to the local Auth emulator. */
@RunWith(AndroidJUnit4.class)
public final class SessionProviderEmulatorTest {
  @Test public void signInExpiresOnIdleAndAgainOnRemovingTheAndroidTask() throws Exception {
    assumeTrue("Requires local Auth emulator", "true".equals(
        InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    String subject = "lease-" + UUID.randomUUID();
    String credential = new JSONObject().put("sub", subject)
        .put("email", subject + "@example.invalid").put("email_verified", true).toString();
    FirebaseApp app = FirebaseApp.initializeApp(context, new FirebaseOptions.Builder()
        .setProjectId("demo-firststep-h07").setApiKey("local-lease-only")
        .setApplicationId("1:1234567890:android:1234567890").build(), subject);
    FirebaseAuth sdk = FirebaseAuth.getInstance(app);
    sdk.useEmulator("10.0.2.2", 19094);
    AtomicLong elapsed = new AtomicLong(SystemClock.elapsedRealtime());
    AtomicReference<FirebaseAuthPort> port = new AtomicReference<>();
    AndroidSessionInactivity gate = new AndroidSessionInactivity(context);
    CredentialSource provider = new CredentialSource() {
      public void attach(Activity host) {}
      public void detach(Activity host) {}
      public void cancel() {}
      public void clear(AuthPort.Completion callback) { callback.onResult(null); }
      public void request(Callback callback) {
        callback.complete(GoogleAuthProvider.getCredential(credential, null), null);
      }
    };
    try (ActivityScenario<SoftwareOfficeActivity> screen =
             ActivityScenario.launch(SoftwareOfficeActivity.createIntent(context))) {
      screen.onActivity(host -> {
        gate.lease().clear();
        gate.useClockForTest(elapsed::get);
        port.set(new FirebaseAuthPort(sdk, provider, gate));
        port.get().attach(host);
      });
      String owner = login(screen, port.get(), sdk);
      screen.recreate();
      screen.onActivity(host -> {
        port.get().attach(host);
        assertEquals(owner, port.get().currentUid());
        elapsed.addAndGet(SessionInactivity.TIMEOUT_MILLIS);
        gate.check(false);
        assertNull(port.get().currentUid());
        assertNull(sdk.getCurrentUser());
      });
      assertEquals(owner, login(screen, port.get(), sdk));
      screen.onActivity(Activity::finishAndRemoveTask);
      long deadline = SystemClock.elapsedRealtime() + 5000;
      while (gate.lease().allowsOwner(owner) && SystemClock.elapsedRealtime() < deadline) {
        SystemClock.sleep(50);
      }
      assertFalse("Removed Android task cannot authorize the old UID", gate.lease().allowsOwner(owner));
      InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
        port.get().close();
        port.set(new FirebaseAuthPort(sdk, provider, gate));
        assertNull(port.get().currentUid());
        assertNull(sdk.getCurrentUser());
      });
    } finally {
      InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
        if (port.get() != null) port.get().close();
        gate.lease().clear();
        gate.changed();
        sdk.signOut();
      });
      app.delete();
    }
  }

  private static String login(ActivityScenario<SoftwareOfficeActivity> screen, FirebaseAuthPort port,
      FirebaseAuth sdk) throws InterruptedException {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Failure> failure = new AtomicReference<>();
    screen.onActivity(host -> port.signIn(false, error -> {
      failure.set(error);
      done.countDown();
    }));
    assertTrue("Credential callback", done.await(20, TimeUnit.SECONDS));
    assertNull(failure.get());
    assertNotNull(sdk.getCurrentUser());
    String owner = sdk.getCurrentUser().getUid();
    screen.onActivity(host -> assertEquals(owner, port.currentUid()));
    return owner;
  }
}
