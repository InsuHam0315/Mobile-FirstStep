package com.example.firststep.game.tours;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.IdentityRuntime;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import java.util.HashMap;
import java.util.Map;

/** Account-local checkpoints survive offline use. Watches reconcile against the same owner's cloud document. */
public final class CampusJourneyStore {
    public static final String LIBRARY = "central-library-v1";
    private static final Object LOCK = new Object();
    private final SharedPreferences prefs;
    private final String uid;
    private final AuthPort auth;
    private final FirebaseApp app;

    public CampusJourneyStore(Context context, String uid) {
        this(context, uid, H07VariantFactory.create(context.getApplicationContext()));
    }

    private CampusJourneyStore(Context context, String uid, IdentityRuntime runtime) {
        this(context, uid, runtime.auth(), namedApp(runtime));
    }

    CampusJourneyStore(Context context, String uid, AuthPort auth, FirebaseApp app) {
        if (uid == null || uid.isEmpty() || uid.equalsIgnoreCase("guest") || uid.equalsIgnoreCase("anonymous"))
            throw new IllegalArgumentException("Expected signed-in owner");
        this.uid = uid;
        this.prefs = context.getSharedPreferences("campus_journeys_v1_" + uid, Context.MODE_PRIVATE);
        this.auth = auth;
        this.app = app;
    }

    private static FirebaseApp namedApp(IdentityRuntime runtime) {
        if (runtime.kind() == IdentityRuntime.Kind.FAKE || runtime.kind() == IdentityRuntime.Kind.UNCONFIGURED)
            return null;
        try { return FirebaseApp.getInstance("FirstStepIdentity"); }
        catch (IllegalStateException absent) { return null; }
    }

    public boolean ownsAccount() { return uid.equals(auth.currentUid()); }
    public int step(String courseId) { return ownsAccount() ? read(courseId).step : 0; }
    public long completedAt(String courseId) { return ownsAccount() ? read(courseId).completedAt : 0; }

    public void advance(String courseId, int expectedStep) {
        if (!ownsAccount()) return;
        synchronized (LOCK) {
            JourneyProgress current = read(courseId);
            JourneyProgress next = current.advance(expectedStep, System.currentTimeMillis());
            if (!current.same(next)) save(courseId, next);
        }
    }

    private JourneyProgress read(String courseId) {
        if (!LIBRARY.equals(courseId)) throw new IllegalArgumentException("Unknown campus journey");
        synchronized (LOCK) {
            return new JourneyProgress(prefs.getInt(courseId + ".step", 0), prefs.getLong(courseId + ".date", 0));
        }
    }

    private void save(String courseId, JourneyProgress state) {
        prefs.edit().putInt(courseId + ".step", state.step).putLong(courseId + ".date", state.completedAt).apply();
    }

    public Runnable watch(Runnable changed) { return watch(LIBRARY, changed); }

    public Runnable watch(String courseId, Runnable changed) {
        JourneyWatch watch = new JourneyWatch(courseId, changed);
        watch.start();
        return watch::stop;
    }

    private static JourneyProgress decode(DocumentSnapshot doc) {
        if (!doc.exists()) return JourneyProgress.EMPTY;
        Long step = doc.getLong("step"), date = doc.getLong("completedAtMillis");
        if (step == null || step < 1 || step > JourneyProgress.COMPLETE || date == null
                || !Long.valueOf(1).equals(doc.getLong("schemaVersion"))) {
            throw new IllegalArgumentException("Invalid remote checkpoint");
        }
        return new JourneyProgress(step.intValue(), date);
    }

    private final class JourneyWatch {
        final String course;
        final Runnable changed;
        final Handler main = new Handler(Looper.getMainLooper());
        final SharedPreferences.OnSharedPreferenceChangeListener local = (unused, key) -> main.post(this::onLocal);
        final Runnable reconnect = this::listen;
        ListenerRegistration remote;
        AuthPort.Subscription accountChanges;
        DocumentReference ref;
        boolean stopped, busy, serverSeen;
        JourneyProgress confirmed = JourneyProgress.EMPTY;
        int delay = 2000;

        JourneyWatch(String course, Runnable changed) { this.course = course; this.changed = changed; }
        void start() {
            prefs.registerOnSharedPreferenceChangeListener(local);
            accountChanges = auth.observe(current -> {
                if (!uid.equals(current)) main.post(() -> {
                    if (stopped) return;
                    if (remote != null) { remote.remove(); remote = null; }
                    main.removeCallbacks(reconnect);
                    serverSeen = false;
                    changed.run();
                });
            });
            if (app != null && authorized()) {
                ref = FirebaseFirestore.getInstance(app).collection("users").document(uid)
                        .collection("campusJourneys").document(course);
                listen();
            }
            main.post(() -> { if (!stopped) changed.run(); });
        }

        boolean authorized() {
            FirebaseUser user = app == null ? null : FirebaseAuth.getInstance(app).getCurrentUser();
            return !stopped && ownsAccount() && user != null && !user.isAnonymous() && uid.equals(user.getUid());
        }

        void listen() {
            if (!authorized()) return;
            if (remote != null) remote.remove();
            serverSeen = false;
            remote = ref.addSnapshotListener(MetadataChanges.INCLUDE, (doc, err) -> {
                if (!authorized()) return;
                if (err != null) { retry(); return; }
                if (doc == null || doc.getMetadata().isFromCache() || doc.getMetadata().hasPendingWrites()) return;
                confirmed = decode(doc);
                serverSeen = true;
                synchronized (LOCK) {
                    JourneyProgress localState = read(course);
                    JourneyProgress merged = localState.merge(confirmed);
                    if (!localState.same(merged)) save(course, merged);
                }
                pump();
            });
        }

        void onLocal() {
            if (stopped || !ownsAccount()) return;
            changed.run();
            pump();
        }

        void pump() {
            if (!serverSeen || busy || !authorized()) return;
            JourneyProgress desired = read(course);
            if (desired.step == 0 || desired.same(confirmed)) return;
            busy = true;
            FirebaseFirestore.getInstance(app).runTransaction(tx -> {
                JourneyProgress remoteState = decode(tx.get(ref));
                JourneyProgress merged = desired.merge(remoteState);
                if (!merged.same(remoteState)) {
                    Map<String, Object> value = new HashMap<>();
                    value.put("schemaVersion", 1);
                    value.put("step", merged.step);
                    value.put("completedAtMillis", merged.completedAt);
                    tx.set(ref, value);
                }
                return merged;
            }).addOnCompleteListener(result -> {
                busy = false;
                if (!authorized()) return;
                if (!result.isSuccessful()) { retry(); return; }
                delay = 2000;
                confirmed = result.getResult();
                synchronized (LOCK) {
                    JourneyProgress localState = read(course);
                    JourneyProgress merged = localState.merge(confirmed);
                    if (!localState.same(merged)) save(course, merged);
                }
                pump();
            });
        }

        void retry() {
            serverSeen = false;
            main.removeCallbacks(reconnect);
            main.postDelayed(reconnect, delay);
            delay = Math.min(60000, delay * 2);
        }

        void stop() {
            stopped = true;
            prefs.unregisterOnSharedPreferenceChangeListener(local);
            if (accountChanges != null) accountChanges.cancel();
            if (remote != null) remote.remove();
            main.removeCallbacksAndMessages(null);
        }
    }
}
