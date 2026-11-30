package com.example.firststep.game.composition.identity;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static com.example.firststep.game.tours.TourViewActions.reveal;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.SystemClock;
import android.util.Base64;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.BuildConfig;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.auth.ConfirmedOwnerObserver;
import com.example.firststep.game.auth.ProfilePort;
import com.example.firststep.game.composition.identity.StudentLearningHistory.VisitStatus;
import com.example.firststep.game.ui.identity.IdentityActivity;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import com.example.firststep.game.ui.tours.SoftwareFieldJourney;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.Source;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.json.JSONObject;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class StudentLearningHistoryEmulatorTest {
  private static final String PROJECT = "demo-firststep-h07";
  private static final String HOST = "10.0.2.2";
  private static final int AUTH_PORT = 19094, FIRESTORE_PORT = 18084, TIMEOUT_SECONDS = 30;
  private static final String VERSION = "student_tours_v1";
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();

  @Test public void offlineOutboxSurvivesReopenAndRestoresUnderTheSameOwner() throws Exception {
    assumeTrue("Requires dedicated history emulator configuration",
        "true".equals(InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    assertTrue(BuildConfig.DEBUG);
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    String writerDb = "history-sdk-" + run + "-one.db";
    String readerDb = "history-sdk-" + run + "-two.db";

    try (Client writer = new Client(context, run + "-writer");
        Client reader = new Client(context, run + "-reader")) {
      StudentLearningHistory original = writer.history(writerDb);
      assertNull(original.begin());
      String uid = writer.signIn(run + "-owner");
      confirm(original, uid);
      awaitState(original, ready(0));
      StudentLearningHistory.Recording launch = original.begin();
      assertNotNull(launch);

      await(writer.db.disableNetwork());
      assertTrue(complete(launch, "software", 2));
      awaitState(original, state -> state.syncPending && state.entries.size() == 1);
      confirm(original, null);
      assertFalse(complete(launch, "korean", 3));

      StudentLearningHistory reopened = writer.history(writerDb);
      confirm(reopened, uid);
      assertEquals(2, awaitState(reopened, state -> state.syncPending && state.entries.size() == 1)
          .entries.get(0).score);
      assertNotNull(reopened.begin(launch.sessionKey()));
      await(writer.db.enableNetwork());
      instrumentation.runOnMainSync(reopened::refresh);
      StudentLearningHistory.Entry first = awaitState(reopened, ready(1)).entries.get(0);
      assertEquals("software", first.tourId);
      assertEquals(2, first.score);

      StudentLearningHistory remote = reader.history(readerDb);
      assertEquals(uid, reader.signIn(run + "-owner"));
      confirm(remote, uid);
      StudentLearningHistory.Entry copy = awaitState(remote, ready(1)).entries.get(0);
      assertEquals(first.completedAtMillis, copy.completedAtMillis);
      assertEquals(2, copy.score);
      assertTrue(complete(remote.begin(), "software", 3));
      assertEquals(2, awaitState(remote, ready(1)).entries.get(0).score);

      StudentLearningHistory.Recording oldOwner = remote.begin();
      reader.auth.signOut();
      awaitState(remote, state -> state.status == StudentLearningHistory.Status.NO_ACCOUNT);
      String other = reader.signIn(run + "-other");
      assertNotEquals(uid, other);
      confirm(remote, other);
      awaitState(remote, ready(0));
      assertNull(remote.begin(oldOwner.sessionKey()));
      assertFalse(complete(oldOwner, "korean", 3));
      assertTrue(complete(remote.begin(), "korean", 1));
      assertEquals("korean", awaitState(remote, ready(1)).entries.get(0).tourId);
      instrumentation.runOnMainSync(reopened::refresh);
      assertEquals("software", awaitState(reopened, ready(1)).entries.get(0).tourId);
      confirm(reopened, null);
      confirm(remote, null);
    } finally {
      context.deleteDatabase(writerDb);
      context.deleteDatabase(readerDb);
    }
  }

  @Test public void officeVisitUploadsAfterMigrationAndRestoresOnAnotherDevice() throws Exception {
    assumeTrue("Requires dedicated history emulator configuration",
        "true".equals(InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    assertTrue(BuildConfig.DEBUG);
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    String writerDatabase = "history-office-" + run + "-writer.db";
    String readerDatabase = "history-office-" + run + "-reader.db";

    try (Client writer = new Client(context, run + "-office-writer");
        Client reader = new Client(context, run + "-office-reader")) {
      String uid = writer.signIn(run + "-owner");
      seedVersionOneQuiz(context, writerDatabase, uid);
      await(writer.db.disableNetwork());

      StudentLearningHistory original = writer.history(writerDatabase);
      confirm(original, uid);
      StudentLearningHistory.State migrated = awaitState(original, state -> state.entries.size() == 1);
      assertEquals(2, migrated.entries.get(0).score);
      assertEquals(0, migrated.softwareOfficeVisitedAtMillis);
      StudentLearningHistory.Recording launch = original.begin();
      assertNotNull(launch);
      assertTrue(completeOffice(launch));
      long firstVisit = awaitState(original,
          state -> state.softwareOfficeVisitStatus == VisitStatus.PENDING
              && state.softwareOfficeVisitedAtMillis > 0)
          .softwareOfficeVisitedAtMillis;
      assertTrue(completeOffice(launch));
      assertEquals(firstVisit, awaitState(original, state -> true).softwareOfficeVisitedAtMillis);
      confirm(original, null);
      assertEquals(0, awaitState(original, state -> true).softwareOfficeVisitedAtMillis);
      assertFalse(completeOffice(launch));

      StudentLearningHistory reopened = writer.history(writerDatabase);
      confirm(reopened, uid);
      assertEquals(firstVisit, awaitState(reopened, state -> state.softwareOfficeVisitStatus == VisitStatus.PENDING
          && state.entries.size() == 1 && state.softwareOfficeVisitedAtMillis > 0)
          .softwareOfficeVisitedAtMillis);
      await(writer.db.enableNetwork());
      instrumentation.runOnMainSync(reopened::refresh);
      assertEquals(firstVisit, awaitState(reopened, state -> ready(0).test(state)
          && state.softwareOfficeVisitStatus == VisitStatus.SYNCED).softwareOfficeVisitedAtMillis);
      assertTrue(await(writer.db.collection("users").document(uid)
          .collection("studentLearningHistory").get(Source.SERVER)).isEmpty());
      var visitDocument = writer.db.collection("users").document(uid)
          .collection("fieldVisits").document("software-office");
      var savedVisit = await(visitDocument.get(Source.SERVER));
      assertTrue(savedVisit.exists());
      assertEquals(2, savedVisit.getData().size());
      assertEquals(Long.valueOf(1), savedVisit.getLong("schemaVersion"));
      assertEquals(Long.valueOf(firstVisit), savedVisit.getLong("visitedAtMillis"));

      assertFalse(context.getDatabasePath(readerDatabase).exists());
      StudentLearningHistory remote = reader.history(readerDatabase);
      assertEquals(StudentLearningHistory.Status.NO_ACCOUNT, awaitState(remote, state -> true).status);
      assertEquals(uid, reader.signIn(run + "-owner"));
      StudentLearningHistory.Recording oldOwner;
      instrumentation.runOnMainSync(
          () -> H07VariantFactory.setTestFactory(() -> new LocalOfficeIdentity(reader, remote)));
      try (ActivityScenario<IdentityActivity> ignored =
               ActivityScenario.launch(IdentityActivity.tabIntent(context, true))) {
        awaitState(remote, state -> state.softwareOfficeVisitStatus == VisitStatus.SYNCED
            && state.softwareOfficeVisitedAtMillis == firstVisit);
        assertVisitMapRoundTrip(context, firstVisit);

        long earlierVisit = firstVisit - TimeUnit.DAYS.toMillis(1);
        await(visitDocument.update("visitedAtMillis", earlierVisit));
        instrumentation.runOnMainSync(remote::refresh);
        awaitState(remote, state -> state.softwareOfficeVisitStatus == VisitStatus.SYNCED
            && state.softwareOfficeVisitedAtMillis == earlierVisit);
        oldOwner = remote.begin();
        assertNotNull(oldOwner);
      } finally {
        instrumentation.runOnMainSync(() -> H07VariantFactory.setTestFactory(null));
      }

      reader.auth.signOut();
      assertEquals(0, awaitState(remote, state -> state.status == StudentLearningHistory.Status.NO_ACCOUNT)
          .softwareOfficeVisitedAtMillis);
      String other = reader.signIn(run + "-other");
      assertNotEquals(uid, other);
      confirm(remote, other);
      assertEquals(0, awaitState(remote, state -> state.softwareOfficeVisitStatus == VisitStatus.EMPTY)
          .softwareOfficeVisitedAtMillis);
      assertFalse(await(reader.db.collection("users").document(other)
          .collection("fieldVisits").document("software-office").get(Source.SERVER)).exists());
      assertFalse(completeOffice(oldOwner));
      assertEquals(0, awaitState(remote, state -> true).softwareOfficeVisitedAtMillis);
      confirm(remote, null);
      confirm(reopened, null);
    } finally {
      context.deleteDatabase(writerDatabase);
      context.deleteDatabase(readerDatabase);
    }
  }

  @Test public void profilePhotoReplicatesReplacementAndDeletionBetweenSameOwnerClients() throws Exception {
    assumeTrue("Requires dedicated local Auth and Firestore",
        "true".equals(InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    assertTrue(BuildConfig.DEBUG);
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    try (Client first = new Client(context, run + "-photo-a");
         Client second = new Client(context, run + "-photo-b")) {
      String uid = first.signIn(run);
      assertEquals(uid, second.signIn(run));
      ProfilePhotoStore firstStore = new ProfilePhotoStore(first.db, first.auth, uid::equals);
      ProfilePhotoStore secondStore = new ProfilePhotoStore(second.db, second.auth, uid::equals);
      var remotePhoto = second.db.collection("users").document(uid)
          .collection("privateProfile").document("avatar");
      assertFalse(await(remotePhoto.get(Source.SERVER)).exists());
      byte[] blue = makeThumbnail(Color.BLUE);
      byte[] yellow = makeThumbnail(Color.YELLOW);
      assertFalse(Arrays.equals(blue, yellow));

      await(firstStore.save(uid, blue));
      expectPhoto(secondStore, uid, blue);
      await(secondStore.save(uid, yellow));
      expectPhoto(firstStore, uid, yellow);
      // Seed B's listener with the replacement before deletion so a cache miss cannot pass.
      expectPhoto(secondStore, uid, yellow);
      await(firstStore.save(uid, null));
      expectPhoto(secondStore, uid, null);
      assertFalse(await(remotePhoto.get(Source.SERVER)).exists());
    }
  }

  private static byte[] makeThumbnail(int color) {
    Bitmap bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
    try {
      bitmap.eraseColor(color);
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, output));
      assertTrue(output.size() > 0 && output.size() <= ProfilePhotoStore.MAX_BYTES);
      return output.toByteArray();
    } finally {
      bitmap.recycle();
    }
  }

  private static void expectPhoto(ProfilePhotoStore store, String uid, byte[] expected)
      throws Exception {
    CompletableFuture<Void> observed = new CompletableFuture<>();
    Runnable unsubscribe = store.observe(uid, bytes -> {
      if (Arrays.equals(expected, bytes)) observed.complete(null);
    }, () -> observed.completeExceptionally(new AssertionError("Profile photo listener failed")));
    try {
      observed.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } finally {
      unsubscribe.run();
    }
  }
  @Test public void archivedVersionTwoVisitReplacesLaterServerTimestamp() throws Exception {
    assumeTrue("Requires dedicated history emulator configuration",
        "true".equals(InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    assertTrue(BuildConfig.DEBUG);
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    String databaseName = "history-office-v2-" + run + ".db";
    long laterVisit = System.currentTimeMillis();
    long earlierVisit = laterVisit - TimeUnit.DAYS.toMillis(1);

    try (Client client = new Client(context, run + "-office-v2")) {
      String uid = client.signIn(run + "-owner");
      var visitDocument = client.db.collection("users").document(uid)
          .collection("fieldVisits").document("software-office");
      Map<String, Object> serverVisit = new HashMap<>();
      serverVisit.put("schemaVersion", 1L);
      serverVisit.put("visitedAtMillis", laterVisit);
      await(visitDocument.set(serverVisit));
      seedVersionTwoVisit(context, databaseName, uid, earlierVisit);

      await(client.db.disableNetwork());
      StudentLearningHistory history = client.history(databaseName);
      confirm(history, uid);
      assertEquals(earlierVisit, awaitState(history,
          state -> state.softwareOfficeVisitStatus == VisitStatus.PENDING)
          .softwareOfficeVisitedAtMillis);
      await(client.db.enableNetwork());
      instrumentation.runOnMainSync(history::refresh);
      assertEquals(earlierVisit, awaitState(history,
          state -> state.softwareOfficeVisitStatus == VisitStatus.SYNCED)
          .softwareOfficeVisitedAtMillis);
      assertEquals(Long.valueOf(earlierVisit),
          await(visitDocument.get(Source.SERVER)).getLong("visitedAtMillis"));
      confirm(history, null);
    } finally {
      context.deleteDatabase(databaseName);
    }
  }

  @Test public void softwareReplayAndResetKeepTheFirstPostResetVisit() throws Exception {
    android.os.Bundle args = InstrumentationRegistry.getArguments();
    assumeTrue("Requires local Firebase emulators", "true".equals(args.getString("firststepStudentHistorySdk")));
    int authPort = Integer.parseInt(args.getString("firststepAuthPort", Integer.toString(AUTH_PORT)));
    int storePort = Integer.parseInt(args.getString("firststepFirestorePort", Integer.toString(FIRESTORE_PORT)));
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    String database = "software-replay-" + run + ".db";
    try (Client client = new Client(context, run, authPort, storePort)) {
      String uid = client.signIn(run);
      StudentLearningHistory history = client.history(database);
      confirm(history, uid);
      awaitState(history, s -> s.softwareOfficeVisitStatus == VisitStatus.EMPTY);
      var record = history.begin();
      assertTrue(completeOffice(record));
      long first = awaitState(history, s -> s.softwareOfficeVisitStatus == VisitStatus.SYNCED).softwareOfficeVisitedAtMillis;
      var doc = client.db.collection("users").document(uid).collection("fieldVisits").document("software-office");
      IdentityRuntime runtime = new LocalOfficeIdentity(client, history);
      instrumentation.runOnMainSync(() -> H07VariantFactory.setTestFactory(() -> runtime));
      try {
        assertEquals(SoftwareFieldJourney.Stage.COMPLETE, SoftwareFieldJourney.stage(context));
        var stampPage = SoftwareFieldJourney.resumeIntent(context);
        var replayMap = SoftwareFieldJourney.replayIntent(context);
        assertEquals(RouteMapActivity.class.getName(), replayMap.getComponent().getClassName());
        assertFalse(SoftwareFieldJourney.bind(context, stampPage).isCurrent());
        assertTrue(SoftwareFieldJourney.hasStamp(context));
        assertEquals(SoftwareFieldJourney.Stage.WALKING, SoftwareFieldJourney.stage(context));
        var replay = SoftwareFieldJourney.bind(context, replayMap);
        replay.reached(SoftwareFieldJourney.Stage.ARRIVED);
        assertEquals(com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity.class.getName(),
            SoftwareFieldJourney.resumeIntent(context).getComponent().getClassName());
        replay.reached(SoftwareFieldJourney.Stage.INTRODUCTION);
        try (ActivityScenario<StudentTourActivity> intro = ActivityScenario.launch(SoftwareFieldJourney.resumeIntent(context))) {
          awaitView(withText(R.string.software_office_mission_start));
          onView(withText(R.string.software_office_mission_start)).perform(reveal(), click());
          onView(withId(R.id.software_office_answer))
              .perform(reveal(), replaceText("151-104"), closeSoftKeyboard());
          onView(withId(R.id.software_office_submit)).perform(reveal(), click());
          awaitView(withText(R.string.software_replay_finished));
          intro.recreate();
          awaitView(withText(R.string.software_replay_finished));
        }
        assertEquals(SoftwareFieldJourney.Stage.COMPLETE, SoftwareFieldJourney.stage(context));
        assertEquals(first, (long) await(doc.get(Source.SERVER)).getLong("visitedAtMillis"));
        var staleMap = SoftwareFieldJourney.replayIntent(context);
        var stale = SoftwareFieldJourney.bind(context, staleMap);
        stale.reached(SoftwareFieldJourney.Stage.ARRIVED);

        await(client.db.disableNetwork());
        long cutoff = System.currentTimeMillis();
        com.example.firststep.game.tours.CampusJourneyRestoreEmulatorTest.resetEmulatedAccount(uid, cutoff, storePort);
        await(client.db.enableNetwork());
        instrumentation.runOnMainSync(history::refresh);
        awaitState(history, s -> s.softwareOfficeVisitStatus == VisitStatus.EMPTY);
        assertEquals(SoftwareFieldJourney.Stage.NONE, SoftwareFieldJourney.stage(context));
        assertFalse(SoftwareFieldJourney.hasStamp(context));
        assertFalse(stale.isCurrent());
        assertFalse(SoftwareFieldJourney.bind(context, staleMap).isCurrent());
        stale.reached(SoftwareFieldJourney.Stage.OFFICE);
        assertEquals(SoftwareFieldJourney.Stage.NONE, SoftwareFieldJourney.stage(context));
        assertFalse(await(doc.get(Source.SERVER)).exists());

        // A different reset may have occurred before this new offline visit. Its original timestamp survives.
        await(client.db.disableNetwork());
        assertTrue(completeOffice(history.begin()));
        long post = awaitState(history, s -> s.softwareOfficeVisitedAtMillis > cutoff + 1).softwareOfficeVisitedAtMillis;
        com.example.firststep.game.tours.CampusJourneyRestoreEmulatorTest.resetEmulatedAccount(uid, cutoff + 1, storePort);
        await(client.db.enableNetwork());
        instrumentation.runOnMainSync(history::refresh);
        assertEquals(post, awaitState(history, s -> s.softwareOfficeVisitStatus == VisitStatus.SYNCED).softwareOfficeVisitedAtMillis);
        assertEquals(post, (long) await(doc.get(Source.SERVER)).getLong("visitedAtMillis"));
      } finally {
        instrumentation.runOnMainSync(() -> { H07VariantFactory.setTestFactory(null); history.confirm(null); });
      }
    } finally {
      context.deleteDatabase(database);
    }
  }

  @Test public void signedInOfficeMissionShowsSavedVisitAndBrowseMapFromMyPage() throws Exception {
    assumeTrue("Requires dedicated history emulator configuration",
        "true".equals(InstrumentationRegistry.getArguments().getString("firststepStudentHistorySdk")));
    assertTrue(BuildConfig.DEBUG);
    Context context = instrumentation.getTargetContext();
    String run = UUID.randomUUID().toString();
    String localDatabase = "history-office-ui-" + run + ".db";

    android.os.Bundle args = InstrumentationRegistry.getArguments();
    int authPort = Integer.parseInt(args.getString("firststepAuthPort", Integer.toString(AUTH_PORT)));
    int storePort = Integer.parseInt(args.getString("firststepFirestorePort", Integer.toString(FIRESTORE_PORT)));
    try (Client client = new Client(context, run + "-office-ui", authPort, storePort)) {
      String uid = client.signIn(run + "-owner");
      await(client.db.collection("users").document(uid).update("department", "소프트웨어학과",
          "updatedAt", FieldValue.serverTimestamp()));
      StudentLearningHistory history = client.history(localDatabase);
      confirm(history, uid);
      assertEquals(0, awaitState(history, state -> state.softwareOfficeVisitStatus == VisitStatus.EMPTY)
          .softwareOfficeVisitedAtMillis);
      IdentityRuntime runtime = new LocalOfficeIdentity(client, history);
      instrumentation.runOnMainSync(() -> H07VariantFactory.setTestFactory(() -> runtime));
      SoftwareFieldJourney draft = SoftwareFieldJourney.bind(context, new android.content.Intent());
      android.content.Intent previousOwner = SoftwareFieldJourney.resumeIntent(context);
      draft.reached(SoftwareFieldJourney.Stage.WALKING);
      draft.reached(SoftwareFieldJourney.Stage.ARRIVED);
      confirm(history, null);
      assertFalse(draft.isCurrent());
      assertEquals(SoftwareFieldJourney.Stage.NONE, SoftwareFieldJourney.stage(context));
      client.auth.signOut();
      String other = client.signIn(run + "-other");
      confirm(history, other);
      assertEquals(SoftwareFieldJourney.Stage.NONE, SoftwareFieldJourney.stage(context));
      assertFalse(SoftwareFieldJourney.bind(context, previousOwner).isCurrent());
      draft.reached(SoftwareFieldJourney.Stage.OFFICE);
      assertEquals(SoftwareFieldJourney.Stage.NONE, SoftwareFieldJourney.stage(context));
      confirm(history, null);
      client.auth.signOut();
      assertEquals(uid, client.signIn(run + "-owner"));
      confirm(history, uid);
      assertEquals(SoftwareFieldJourney.Stage.ARRIVED, SoftwareFieldJourney.stage(context));
      assertFalse(draft.isCurrent());
      SoftwareFieldJourney.bind(context, new android.content.Intent()).reached(SoftwareFieldJourney.Stage.INTRODUCTION);
      try (ActivityScenario<StudentTourActivity> intro =
               ActivityScenario.launch(SoftwareFieldJourney.resumeIntent(context))) {
        awaitView(withText("사무실 찾기"));
        onView(withText("사무실 찾기")).perform(reveal(), click());
        awaitView(withId(R.id.software_office_answer));
        assertEquals(SoftwareFieldJourney.Stage.OFFICE, SoftwareFieldJourney.stage(context));
      }
      try (ActivityScenario<StudentTourActivity> ignored =
               ActivityScenario.launch(SoftwareFieldJourney.resumeIntent(context))) {
        awaitView(withId(R.id.software_office_answer));
        onView(withId(R.id.software_office_answer))
            .perform(reveal(), replaceText("151-104"), closeSoftKeyboard());
        onView(withId(R.id.software_office_submit)).perform(reveal(), click());
        awaitView(withId(R.id.software_office_my_page));
        assertEquals(SoftwareFieldJourney.Stage.COMPLETE, SoftwareFieldJourney.stage(context));
        onView(withText("소프트웨어학과 사무실 방문 확인")).perform(reveal())
            .check(matches(isDisplayed()));
        StudentLearningHistory.State saved = awaitState(history,
            state -> ready(0).test(state) && state.softwareOfficeVisitStatus == VisitStatus.SYNCED
                && state.softwareOfficeVisitedAtMillis > 0);
        assertTrue(saved.entries.isEmpty());
        assertFalse(saved.syncPending);

        onView(withId(R.id.software_office_my_page)).perform(reveal(), click());
        assertVisitMapRoundTrip(context, saved.softwareOfficeVisitedAtMillis);
        onView(withId(R.id.game_nav_tour)).perform(reveal(), click());
        awaitView(withId(R.id.journey_software_history));
        onView(withId(R.id.student_explore_destination)).check(matches(withText(R.string.journey_replay)));
        onView(withId(R.id.journey_dept_detail)).check(matches(withText(R.string.journey_software_recap)));
        onView(withId(R.id.journey_software_history)).perform(reveal(), click());
        awaitView(withId(R.id.software_office_my_page));
        pressBack();
        awaitView(withId(R.id.student_explore_destination));
        // Walking opens the location permission prompt on a fresh installation.
        // Grant it in this isolated SDK fixture so the map remains the resumed activity.
        instrumentation.getUiAutomation().grantRuntimePermission(context.getPackageName(),
            android.Manifest.permission.ACCESS_COARSE_LOCATION);
        instrumentation.getUiAutomation().grantRuntimePermission(context.getPackageName(),
            android.Manifest.permission.ACCESS_FINE_LOCATION);
        onView(withId(R.id.student_explore_destination)).perform(reveal(), click());
        awaitView(withId(R.id.campus_map));
        assertEquals(SoftwareFieldJourney.Stage.WALKING, SoftwareFieldJourney.stage(context));
        assertTrue(SoftwareFieldJourney.hasStamp(context));
      } finally {
        instrumentation.runOnMainSync(() -> {
          var monitor = ActivityLifecycleMonitorRegistry.getInstance();
          for (Stage stage : new Stage[]{Stage.RESUMED, Stage.PAUSED, Stage.STOPPED}) {
            for (Activity activity : monitor.getActivitiesInStage(stage)) {
              if (activity instanceof IdentityActivity || activity instanceof RouteMapActivity) {
                activity.finish();
              }
            }
          }
          H07VariantFactory.setTestFactory(null);
          history.confirm(null);
        });
      }
    } finally {
      context.deleteDatabase(localDatabase);
    }
  }

  private void assertVisitMapRoundTrip(Context context, long visitedAtMillis) {
    String date = android.text.format.DateFormat.getDateFormat(context)
        .format(new java.util.Date(visitedAtMillis));
    awaitView(withId(R.id.student_visit_map));
    assertVisitHistory(date);
    onView(withId(R.id.student_visit_map)).perform(reveal(), click());

    onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
    instrumentation.runOnMainSync(() -> assertTrue(ActivityLifecycleMonitorRegistry.getInstance()
        .getActivitiesInStage(Stage.RESUMED).stream().anyMatch(RouteMapActivity.class::isInstance)));
    onView(withId(R.id.map_building_selection))
        .check(matches(withText(containsString("151-104호"))));
    onView(withId(R.id.map_building_lookup)).check(matches(isDisplayed()));
    onView(withId(R.id.map_facility_lookup)).check(matches(isDisplayed()));
    onView(withId(R.id.map_route)).check(matches(withEffectiveVisibility(GONE)));

    pressBack();
    awaitView(withId(R.id.student_visit_map));
    assertVisitHistory(date);
    onView(withId(R.id.student_visit_map)).perform(reveal()).check(matches(isDisplayed()));
  }

  private static void assertVisitHistory(String date) {
    onView(withId(R.id.student_visit_history)).perform(reveal())
        .check(matches(withText(containsString("소프트웨어학과"))))
        .check(matches(withText(containsString("151-104호"))))
        .check(matches(withText(containsString("첫 방문"))))
        .check(matches(withText(containsString(date))))
        .check(matches(isDisplayed()));
  }

  private static void awaitView(Matcher<View> view) {
    long deadline = SystemClock.uptimeMillis() + TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS);
    while (true) {
      try {
        onView(view).check(matches(withEffectiveVisibility(VISIBLE)));
        return;
      } catch (NoMatchingViewException | AssertionError unavailable) {
        if (SystemClock.uptimeMillis() >= deadline) throw unavailable;
        SystemClock.sleep(50);
      }
    }
  }

  private static final class LocalOfficeIdentity implements IdentityRuntime {
    private final StudentLearningHistory history;
    private final ProfilePort profiles;
    private final AuthPort auth;

    LocalOfficeIdentity(Client client, StudentLearningHistory history) {
      this.history = history;
      profiles = new FirestoreProfilePort(client.db, client.auth);
      auth = new AuthPort() {
        public boolean isConfigured() { return true; }
        public String currentUid() {
          FirebaseUser user = client.auth.getCurrentUser();
          return user == null ? null : user.getUid();
        }
        public Subscription observe(AuthObserver observer) {
          FirebaseAuth.AuthStateListener listener = changed -> observer.onChanged(currentUid());
          client.auth.addAuthStateListener(listener);
          return () -> client.auth.removeAuthStateListener(listener);
        }
        public void signIn(boolean reselect, Completion callback) {
          throw new AssertionError("Unexpected sign-in");
        }
        public void signOut(Completion callback) { throw new AssertionError("Unexpected sign-out"); }
      };
    }

    public AuthPort auth() { return auth; }
    public ProfilePort profiles() { return profiles; }
    public Optional<StudentLearningHistory> learningHistory() { return Optional.of(history); }
    public ConfirmedOwnerObserver confirmedOwnerObserver() {
      return history::confirm;
    }
    public Kind kind() { return Kind.LOCAL_EMULATOR; }
    public void attach(Activity activity) {}
    public void detach(Activity activity) {}
    public void close() {}
  }

  private static void seedVersionTwoVisit(Context context, String databaseName, String uid,
      long visitedAtMillis) throws Exception {
    try (SQLiteDatabase database = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)) {
      database.execSQL("CREATE TABLE history (owner TEXT PRIMARY KEY NOT NULL, rows TEXT NOT NULL)");
      database.execSQL("CREATE TABLE software_office_visit "
          + "(owner TEXT PRIMARY KEY NOT NULL, visited_at_millis INTEGER NOT NULL)");
      database.execSQL("INSERT INTO software_office_visit(owner, visited_at_millis) VALUES (?, ?)",
          new Object[]{ownerKey(uid), visitedAtMillis});
      database.setVersion(2);
    }
  }

  private static String ownerKey(String uid) throws Exception {
    return Base64.encodeToString(MessageDigest.getInstance("SHA-256")
        .digest((PROJECT + "/" + uid).getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
  }

  private static void seedVersionOneQuiz(Context context, String databaseName, String uid) throws Exception {
    JSONObject entry = new JSONObject().put("schemaVersion", 1).put("tourId", "software")
        .put("contentVersion", VERSION).put("score", 2).put("total", 3).put("completedAtMillis", 1000L);
    JSONObject rows = new JSONObject().put("software_" + VERSION,
        new JSONObject().put("entry", entry).put("pending", false));
    try (SQLiteDatabase database = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)) {
      database.execSQL("CREATE TABLE history (owner TEXT PRIMARY KEY NOT NULL, rows TEXT NOT NULL)");
      database.execSQL("INSERT INTO history(owner, rows) VALUES (?, ?)",
          new Object[]{ownerKey(uid), rows.toString()});
      database.setVersion(1);
    }
  }

  private boolean completeOffice(StudentLearningHistory.Recording recording) throws Exception {
    CompletableFuture<Boolean> acknowledgement = new CompletableFuture<>();
    instrumentation.runOnMainSync(() -> recording.completeSoftwareOfficeVisit(acknowledgement::complete));
    return acknowledgement.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
  }

  private void confirm(StudentLearningHistory history, String uid) {
    instrumentation.runOnMainSync(() -> history.confirm(uid));
  }

  private static Predicate<StudentLearningHistory.State> ready(int size) {
    return state -> state.status == StudentLearningHistory.Status.READY && !state.syncPending
        && state.entries.size() == size;
  }

  private StudentLearningHistory.State awaitState(StudentLearningHistory history,
      Predicate<StudentLearningHistory.State> expected) throws Exception {
    CompletableFuture<StudentLearningHistory.State> future = new CompletableFuture<>();
    Runnable[] unsubscribe = new Runnable[1];
    instrumentation.runOnMainSync(() -> unsubscribe[0] = history.observe(state -> {
      if (expected.test(state)) future.complete(state);
    }));
    try {
      return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } finally {
      instrumentation.runOnMainSync(unsubscribe[0]);
    }
  }

  private boolean complete(StudentLearningHistory.Recording recording, String id, int score)
      throws Exception {
    CompletableFuture<Boolean> acknowledgement = new CompletableFuture<>();
    instrumentation.runOnMainSync(() ->
        recording.complete(id, VERSION, score, 3, acknowledgement::complete));
    return acknowledgement.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
  }

  private static <T> T await(Task<T> task) throws Exception {
    return Tasks.await(task, TIMEOUT_SECONDS, TimeUnit.SECONDS);
  }

  public static final class Client implements AutoCloseable {
    final Context context;
    public final FirebaseApp app;
    final FirebaseAuth auth;
    public final FirebaseFirestore db;

    Client(Context context, String label) {
      this(context, label, AUTH_PORT, FIRESTORE_PORT);
    }

    public Client(Context context, String label, int authPort, int storePort) {
      this.context = context;
      app = FirebaseApp.initializeApp(context, new FirebaseOptions.Builder().setProjectId(PROJECT)
          .setApplicationId("1:1234567890:android:" + label).setApiKey("local-history-" + label)
          .build(), "StudentHistorySdk-" + label);
      auth = FirebaseAuth.getInstance(app);
      auth.useEmulator(HOST, authPort);
      db = FirebaseFirestore.getInstance(app);
      db.useEmulator(HOST, storePort);
      db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder(db.getFirestoreSettings())
          .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build());
    }

    StudentLearningHistory history(String localDatabase) {
      return new StudentLearningHistory(context, auth, db, PROJECT, localDatabase);
    }

    public String signIn(String subject) throws Exception {
      String mockCredential = new JSONObject().put("sub", subject)
          .put("email", subject + "@example.invalid").put("email_verified", true).toString();
      FirebaseUser user = await(auth.signInWithCredential(GoogleAuthProvider.getCredential(
          mockCredential, null))).getUser();
      assertNotNull(user);
      assertEquals("google.com", await(user.getIdToken(false)).getSignInProvider());
      String uid = user.getUid();
      var document = db.collection("users").document(uid);
      if (!await(document.get(Source.SERVER)).exists()) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("schemaVersion", 1);
        fields.put("uid", uid);
        fields.put("name", "테스트 이름");
        fields.put("studentNumber", "00123");
        fields.put("department", "테스트 학과");
        fields.put("createdAt", FieldValue.serverTimestamp());
        fields.put("updatedAt", FieldValue.serverTimestamp());
        await(document.set(fields));
      }
      assertTrue(await(document.get(Source.SERVER)).exists());
      return uid;
    }

    @Override public void close() throws Exception {
      try {
        await(db.terminate());
      } finally {
        auth.signOut();
        app.delete();
      }
    }
  }
}
