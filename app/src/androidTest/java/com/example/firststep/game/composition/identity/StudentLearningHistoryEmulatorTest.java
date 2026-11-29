package com.example.firststep.game.composition.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Instrumentation;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.BuildConfig;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.json.JSONObject;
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

  private static final class Client implements AutoCloseable {
    final Context context;
    final FirebaseApp app;
    final FirebaseAuth auth;
    final FirebaseFirestore db;

    Client(Context context, String label) {
      this.context = context;
      app = FirebaseApp.initializeApp(context, new FirebaseOptions.Builder().setProjectId(PROJECT)
          .setApplicationId("1:1234567890:android:" + label).setApiKey("local-history-only")
          .build(), "StudentHistorySdk-" + label);
      auth = FirebaseAuth.getInstance(app);
      auth.useEmulator(HOST, AUTH_PORT);
      db = FirebaseFirestore.getInstance(app);
      db.useEmulator(HOST, FIRESTORE_PORT);
      db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder(db.getFirestoreSettings())
          .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build());
    }

    StudentLearningHistory history(String localDatabase) {
      return new StudentLearningHistory(context, auth, db, PROJECT, localDatabase);
    }

    String signIn(String subject) throws Exception {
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
