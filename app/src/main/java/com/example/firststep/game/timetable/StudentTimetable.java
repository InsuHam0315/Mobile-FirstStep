package com.example.firststep.game.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.FirebaseApp;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Account-scoped semester enrollment; student-reported room checks remain device-local. */
public final class StudentTimetable {
    public enum SyncState { PENDING, SYNCED, OFFLINE, ERROR }

    private static final int MOBILE_SECTION_ID = 11765501;
    private static final String SECTION_PREFIX = "section.2026-2.";
    private static final String OUTBOX_PREFIX = "account.2026-2.pending.";
    private static final String INITIALIZED = "account.2026-2.initialized";
    static final String IMPORT = "legacy";
    // Multiple screens can briefly hold handles for the same per-owner preferences.
    private static final Object LOCAL_LOCK = new Object();
    private final SharedPreferences preferences;
    private final String uid;
    private final FirebaseApp injectedApp;
    private TimetableSync sync;
    private Consumer<SyncState> observer;

    public StudentTimetable(Context context, String uid) { this(context, uid, null); }

    StudentTimetable(Context context, String uid, FirebaseApp app) {
        if (uid == null || uid.isEmpty()) throw new IllegalArgumentException("Missing owner");
        this.uid = uid;
        this.injectedApp = app;
        preferences = context.getSharedPreferences("student_timetable_v1_" + uid, Context.MODE_PRIVATE);
        synchronized (LOCAL_LOCK) {
            if (!preferences.getBoolean(INITIALIZED, false)) {
                SharedPreferences.Editor editor = preferences.edit();
                for (int id : baseSelections(preferences.getAll())) editor.putString(OUTBOX_PREFIX + id, IMPORT);
                editor.putBoolean(INITIALIZED, true).apply();
            }
        }
    }

    public void startSync(Consumer<SyncState> listener) {
        stopSync();
        observer = listener;
        FirebaseApp app = injectedApp;
        if (app == null) {
            try {
                app = FirebaseApp.getInstance("FirstStepIdentity");
            } catch (IllegalStateException notConfigured) {
                listener.accept(SyncState.ERROR);
                return;
            }
        }
        sync = new TimetableSync(this, uid, app, listener);
        sync.start();
    }

    public void stopSync() {
        if (sync != null) sync.stop();
        sync = null;
        observer = null;
    }

    public void retrySync() {
        if (observer != null) startSync(observer);
    }

    public Set<Integer> registeredIds() { return selectedSections(preferences.getAll()); }

    static Set<Integer> selectedSections(Map<String, ?> values) {
        Set<Integer> ids = baseSelections(values);
        for (Map.Entry<Integer, String> intent : operations(values).entrySet()) {
            if (IMPORT.equals(intent.getValue())) continue;
            if (desired(intent.getValue())) ids.add(intent.getKey()); else ids.remove(intent.getKey());
        }
        return ids;
    }

    private static Set<Integer> baseSelections(Map<String, ?> values) {
        Set<Integer> ids = new HashSet<>();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            if (!Boolean.TRUE.equals(entry.getValue())) continue;
            if (MobileCourse.ID.equals(entry.getKey())) ids.add(MOBILE_SECTION_ID);
            else if (entry.getKey().startsWith(SECTION_PREFIX)) {
                int id = sectionId(entry.getKey().substring(SECTION_PREFIX.length()));
                if (id > 0) ids.add(id);
            }
        }
        return ids;
    }

    /** Exactly the positive, canonical decimal document IDs produced by the course catalogue. */
    static int sectionId(String key) {
        try {
            int id = Integer.parseInt(key);
            if (id > 0 && Integer.toString(id).equals(key)) return id;
        } catch (NumberFormatException ignored) { }
        return 0;
    }

    static String selectionKey(int id) {
        if (id <= 0) throw new IllegalArgumentException("Missing section id");
        return id == MOBILE_SECTION_ID ? MobileCourse.ID : SECTION_PREFIX + id;
    }

    public void setRegistered(int id, boolean enabled) {
        selectionKey(id);
        synchronized (LOCAL_LOCK) {
            // The token distinguishes a newer add/remove/add from the completion of the first add.
            String token = (enabled ? "+" : "-") + UUID.randomUUID();
            preferences.edit().putString(OUTBOX_PREFIX + id, token).apply();
        }
        if (sync != null) sync.localChange();
    }

    static boolean desired(String token) { return IMPORT.equals(token) || token.startsWith("+"); }

    static Map<Integer, String> operations(Map<String, ?> values) {
        Map<Integer, String> pending = new HashMap<>();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            if (!entry.getKey().startsWith(OUTBOX_PREFIX) || !(entry.getValue() instanceof String)) continue;
            int id = sectionId(entry.getKey().substring(OUTBOX_PREFIX.length()));
            String token = (String) entry.getValue();
            if (id > 0 && (IMPORT.equals(token) || token.startsWith("+") || token.startsWith("-")))
                pending.put(id, token);
        }
        return pending;
    }

    Map<Integer, String> pending() { return operations(preferences.getAll()); }

    boolean stillPending(int id, String token) {
        return token.equals(preferences.getString(OUTBOX_PREFIX + id, null));
    }

    void acknowledge(int id, String token, boolean selected) {
        synchronized (LOCAL_LOCK) {
            if (!stillPending(id, token)) return;
            SharedPreferences.Editor editor = preferences.edit().remove(OUTBOX_PREFIX + id);
            mirror(editor, id, selected);
            editor.apply();
        }
    }

    void acceptServer(Map<Integer, Boolean> server) {
        synchronized (LOCAL_LOCK) {
            Map<String, ?> local = preferences.getAll();
            SharedPreferences.Editor editor = preferences.edit();
            for (int id : baseSelections(local)) {
                if (!server.containsKey(id) && !IMPORT.equals(local.get(OUTBOX_PREFIX + id))) mirror(editor, id, false);
            }
            for (Map.Entry<Integer, Boolean> row : server.entrySet()) {
                int id = row.getKey();
                mirror(editor, id, row.getValue());
                // An existing document, including a false tombstone, ends the legacy import.
                if (IMPORT.equals(local.get(OUTBOX_PREFIX + id))) editor.remove(OUTBOX_PREFIX + id);
            }
            editor.apply();
        }
    }

    private void mirror(SharedPreferences.Editor editor, int id, boolean enabled) {
        if (id == MOBILE_SECTION_ID) editor.remove(SECTION_PREFIX + id);
        if (enabled) editor.putBoolean(selectionKey(id), true); else editor.remove(selectionKey(id));
    }

    public boolean registered() { return registeredIds().contains(MOBILE_SECTION_ID); }
    public void setRegistered(boolean enabled) { setRegistered(MOBILE_SECTION_ID, enabled); }

    public boolean checked(String destination) { return preferences.getBoolean("checked." + destination, false); }

    public void setChecked(String destination, boolean checked) {
        preferences.edit().putBoolean("checked." + destination, checked).apply();
    }
}
