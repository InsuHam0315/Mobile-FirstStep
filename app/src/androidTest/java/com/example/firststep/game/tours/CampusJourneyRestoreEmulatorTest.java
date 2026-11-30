package com.example.firststep.game.tours;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.composition.identity.StudentLearningHistoryEmulatorTest.Client;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Source;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CampusJourneyRestoreEmulatorTest {
    private static final String COURSE = CampusJourneyStore.LIBRARY;
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();

    private CampusJourneyStore device(Client client, String uid, String localPrefix) {
        Context context = new ContextWrapper(runner.getTargetContext()) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return getBaseContext().getSharedPreferences(localPrefix + name, mode);
            }
        };
        FirebaseAuth sdk = FirebaseAuth.getInstance(client.app);
        AuthPort session = new AuthPort() {
            public boolean isConfigured() { return true; }
            public String currentUid() {
                FirebaseUser user = sdk.getCurrentUser();
                return user == null ? null : user.getUid();
            }
            public Subscription observe(AuthObserver observer) {
                FirebaseAuth.AuthStateListener listener = ignored -> observer.onChanged(currentUid());
                sdk.addAuthStateListener(listener);
                return () -> sdk.removeAuthStateListener(listener);
            }
            public void signIn(boolean reselect, Completion callback) { throw new UnsupportedOperationException(); }
            public void signOut(Completion callback) { throw new UnsupportedOperationException(); }
        };
        return new CampusJourneyStore(context, uid, session, client.app);
    }

    private Runnable watch(CampusJourneyStore store) {
        AtomicReference<Runnable> stop = new AtomicReference<>();
        runner.runOnMainSync(() -> stop.set(store.watch(() -> {})));
        return () -> runner.runOnMainSync(stop.get());
    }

    private void expect(CampusJourneyStore store, int step) {
        long deadline = SystemClock.elapsedRealtime() + 30000;
        while (store.step(COURSE) != step && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100);
        assertEquals(step, store.step(COURSE));
    }

    public static void resetEmulatedAccount(String uid, long cutoff, int storePort) throws Exception {
        String docs = "projects/demo-firststep-h07/databases/(default)/documents/users/" + uid;
        org.json.JSONObject marker = new org.json.JSONObject()
                .put("name", docs + "/tourResets/current")
                .put("fields", new org.json.JSONObject().put("cutoffMillis",
                        new org.json.JSONObject().put("integerValue", Long.toString(cutoff))));
        org.json.JSONArray writes = new org.json.JSONArray()
                .put(new org.json.JSONObject().put("delete", docs + "/campusJourneys/" + COURSE))
                .put(new org.json.JSONObject().put("delete", docs + "/fieldVisits/software-office"))
                .put(new org.json.JSONObject().put("update", marker));
        java.net.HttpURLConnection http = (java.net.HttpURLConnection) new java.net.URL(
                "http://10.0.2.2:" + storePort + "/v1/projects/demo-firststep-h07/databases/(default)/documents:commit")
                .openConnection();
        try {
            http.setConnectTimeout(10000);
            http.setReadTimeout(10000);
            http.setRequestMethod("POST");
            http.setRequestProperty("Authorization", "Bearer owner");
            http.setRequestProperty("Content-Type", "application/json");
            http.setDoOutput(true);
            try (java.io.OutputStream stream = http.getOutputStream()) {
                stream.write(new org.json.JSONObject().put("writes", writes).toString()
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            assertEquals(200, http.getResponseCode());
        } finally { http.disconnect(); }
    }

    @Test public void resetDropsStaleOfflineStampBeforeAnyReuploadAndAcceptsANewVisit() throws Exception {
        assumeTrue("Requires isolated Auth and Firestore emulators", "true".equals(
                InstrumentationRegistry.getArguments().getString("librarySdk")));
        String run = UUID.randomUUID().toString();
        try (Client stale = new Client(runner.getTargetContext(), run + "stale", 19178, 18178);
             Client fresh = new Client(runner.getTargetContext(), run + "fresh", 19178, 18178)) {
            String uid = stale.signIn(run);
            assertEquals(uid, fresh.signIn(run));
            CampusJourneyStore original = device(stale, uid, run + "old");
            CampusJourneyStore observer = device(fresh, uid, run + "new");
            Runnable stop = watch(original), stopObserver = watch(observer);
            try {
                original.advance(COURSE, 0);
                expect(observer, 1);
                Tasks.await(stale.db.disableNetwork(), 10, TimeUnit.SECONDS);
                original.advance(COURSE, 1);
                original.advance(COURSE, 2);
                long oldStamp = original.completedAt(COURSE);
                long cutoff = System.currentTimeMillis();
                assertTrue(oldStamp > 0 && oldStamp <= cutoff);
                resetEmulatedAccount(uid, cutoff, 18178);
                expect(observer, 0);
                Tasks.await(stale.db.enableNetwork(), 10, TimeUnit.SECONDS);
                expect(original, 0);
                var ref = fresh.db.collection("users").document(uid).collection("campusJourneys").document(COURSE);
                assertFalse(Tasks.await(ref.get(Source.SERVER), 10, TimeUnit.SECONDS).exists());
                original.advance(COURSE, 0);
                original.advance(COURSE, 1);
                original.advance(COURSE, 2);
                expect(observer, 3);
                assertTrue(observer.completedAt(COURSE) > cutoff);
            } finally { stop.run(); stopObserver.run(); }
        }
    }

    @Test public void legacyLocalStampEarnedAfterResetStillUploads() throws Exception {
        assumeTrue("Requires isolated Auth and Firestore emulators", "true".equals(
                InstrumentationRegistry.getArguments().getString("librarySdk")));
        String run = UUID.randomUUID().toString();
        Context context = runner.getTargetContext();
        try (Client writer = new Client(context, run + "legacy", 19178, 18178);
             Client reader = new Client(context, run + "reader", 19178, 18178)) {
            String uid = writer.signIn(run);
            assertEquals(uid, reader.signIn(run));
            long earned = System.currentTimeMillis();
            resetEmulatedAccount(uid, earned - 1000, 18178);
            String prefix = run + "previous-apk";
            context.getSharedPreferences(prefix + "campus_journeys_v1_" + uid, Context.MODE_PRIVATE)
                    .edit().putInt(COURSE + ".step", 3).putLong(COURSE + ".date", earned).apply();
            CampusJourneyStore legacy = device(writer, uid, prefix);
            CampusJourneyStore recovered = device(reader, uid, run + "clean");
            Runnable stopLegacy = watch(legacy), stopReader = watch(recovered);
            try {
                expect(recovered, 3);
                assertEquals(earned, recovered.completedAt(COURSE));
            } finally { stopLegacy.run(); stopReader.run(); }
        }
    }

    @Test public void offlineVisitRestoresSameFirstStampOnFreshInstallation() throws Exception {
        assumeTrue("Requires isolated Auth and Firestore emulators", "true".equals(
                InstrumentationRegistry.getArguments().getString("librarySdk")));
        String run = UUID.randomUUID().toString();
        try (Client writer = new Client(runner.getTargetContext(), run + "w", 19178, 18178);
             Client reader = new Client(runner.getTargetContext(), run + "r", 19178, 18178)) {
            String uid = writer.signIn(run);
            assertEquals(uid, reader.signIn(run));
            CampusJourneyStore first = device(writer, uid, run + "first");
            CampusJourneyStore second = device(reader, uid, run + "second");
            Runnable firstStop = watch(first), secondStop = watch(second);
            try {
                first.advance(COURSE, 0);
                expect(second, 1);
                Tasks.await(writer.db.disableNetwork(), 10, TimeUnit.SECONDS);
                first.advance(COURSE, 1);
                first.advance(COURSE, 2);
                long earned = first.completedAt(COURSE);
                assertTrue(earned > 0);
                assertEquals(1, second.step(COURSE));
                first.advance(COURSE, 2);
                assertEquals(earned, first.completedAt(COURSE));
                firstStop.run();
                CampusJourneyStore reopened = device(writer, uid, run + "first");
                assertEquals(earned, reopened.completedAt(COURSE));
                firstStop = watch(reopened);
                Tasks.await(writer.db.enableNetwork(), 10, TimeUnit.SECONDS);
                expect(second, 3);
                assertEquals(earned, second.completedAt(COURSE));
                CampusJourneyStore fresh = device(reader, uid, run + "new-install");
                assertEquals(0, fresh.step(COURSE));
                Runnable stopFresh = watch(fresh);
                try {
                    expect(fresh, 3);
                    fresh.advance(COURSE, 2);
                    assertEquals(earned, fresh.completedAt(COURSE));
                    var stored = Tasks.await(reader.db.collection("users").document(uid)
                            .collection("campusJourneys").document(COURSE).get(Source.SERVER), 10, TimeUnit.SECONDS);
                    assertEquals(Long.valueOf(3), stored.getLong("step"));
                    assertEquals(Long.valueOf(earned), stored.getLong("completedAtMillis"));
                } finally { stopFresh.run(); }
            } finally { firstStop.run(); secondStop.run(); }
        }
    }
}
