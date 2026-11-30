package com.example.firststep.game.timetable;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.QuerySnapshot;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** One listener and at most one in-flight section per active timetable. The durable outbox
 * belongs to the UID, so an offline edit survives process death even with Firestore's memory cache. */
final class TimetableSync {
    private final StudentTimetable local;
    private final String uid;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final CollectionReference sections;
    private final Consumer<StudentTimetable.SyncState> observer;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable reconnect = this::listen;
    private Map<Integer, Boolean> confirmed = Collections.emptyMap();
    private ListenerRegistration subscription;
    private volatile boolean stopped;
    private boolean online, failed, receivedSnapshot;
    private int listeningGeneration, writingId;
    private boolean observedWritingIdChange;
    private long retryMillis = 2000;

    TimetableSync(StudentTimetable local, String uid, FirebaseApp app,
                  Consumer<StudentTimetable.SyncState> observer) {
        this.local = local;
        this.uid = uid;
        this.auth = FirebaseAuth.getInstance(app);
        this.db = FirebaseFirestore.getInstance(app);
        this.sections = db.collection("users").document(uid).collection("timetable2026Fall");
        this.observer = observer;
    }

    void start() { onMain(this::listen); }

    void stop() {
        stopped = true;
        onMain(() -> {
            main.removeCallbacks(reconnect);
            if (subscription != null) subscription.remove();
            subscription = null;
        });
    }

    void localChange() { onMain(this::pump); }

    private void onMain(Runnable action) {
        if (Looper.myLooper() == main.getLooper()) action.run(); else main.post(action);
    }

    private boolean ownsAccount() {
        FirebaseUser user = auth.getCurrentUser();
        return !stopped && user != null && !user.isAnonymous() && uid.equals(user.getUid());
    }

    private void listen() {
        if (stopped) return;
        if (subscription != null) subscription.remove();
        subscription = null;
        int generation = ++listeningGeneration;
        online = false;
        failed = false;
        receivedSnapshot = false;
        if (!ownsAccount()) { reportFailure(); return; }
        notifyState();
        subscription = sections.addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
            if (stopped || generation != listeningGeneration) return;
            if (!ownsAccount()) { reportFailure(); return; }
            if (error != null) { handleFailure(error); return; }
            if (snapshot == null) { reportFailure(); return; }
            receivedSnapshot = true;
            online = !snapshot.getMetadata().isFromCache();
            if (online && !snapshot.getMetadata().hasPendingWrites()) {
                Map<Integer, Boolean> rows = readRows(snapshot);
                if (writingId != 0 && !Objects.equals(rows.get(writingId), confirmed.get(writingId)))
                    observedWritingIdChange = true;
                confirmed = rows;
                local.acceptServer(rows);
                retryMillis = 2000;
            }
            pump();
        });
    }

    private static Map<Integer, Boolean> readRows(QuerySnapshot snapshot) {
        Map<Integer, Boolean> rows = new HashMap<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            int id = StudentTimetable.sectionId(doc.getId());
            Object selected = doc.get("selected");
            if (id > 0 && selected instanceof Boolean) rows.put(id, (Boolean) selected);
        }
        return rows;
    }

    private void pump() {
        if (stopped) return;
        if (!ownsAccount()) { reportFailure(); return; }
        Map<Integer, String> pending = local.pending();
        if (online && !failed && writingId == 0 && !pending.isEmpty()) {
            Map.Entry<Integer, String> next = pending.entrySet().iterator().next();
            write(next.getKey(), next.getValue());
        }
        notifyState();
    }

    private void write(int id, String token) {
        writingId = id;
        observedWritingIdChange = false;
        DocumentReference ref = sections.document(Integer.toString(id));
        db.runTransaction(transaction -> {
            DocumentSnapshot before = transaction.get(ref);
            if (!ownsAccount() || !local.stillPending(id, token)) return null;
            boolean desired = StudentTimetable.desired(token);
            Object remote = before.get("selected");
            if (StudentTimetable.IMPORT.equals(token) && before.exists())
                return Boolean.TRUE.equals(remote);
            if (!Boolean.valueOf(desired).equals(remote))
                transaction.set(ref, Collections.singletonMap("selected", desired));
            return desired;
        }).addOnCompleteListener(task -> {
            if (stopped) return;
            writingId = 0;
            if (!ownsAccount()) { reportFailure(); return; }
            if (!task.isSuccessful()) { handleFailure(task.getException()); return; }
            Boolean result = task.getResult();
            if (result != null) {
                // A listener may already have delivered another device's edit after this commit.
                boolean newest = observedWritingIdChange && confirmed.containsKey(id)
                        ? confirmed.get(id) : result;
                local.acknowledge(id, token, newest);
            }
            pump();
        });
    }

    private void handleFailure(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                    || code == FirebaseFirestoreException.Code.ABORTED) {
                online = false;
                receivedSnapshot = true;
                main.removeCallbacks(reconnect);
                main.postDelayed(reconnect, retryMillis);
                retryMillis = Math.min(60000, retryMillis * 2);
                notifyState();
                return;
            }
        }
        reportFailure();
    }

    private void reportFailure() {
        failed = true;
        notifyState();
    }

    private void notifyState() {
        if (stopped) return;
        if (failed) observer.accept(StudentTimetable.SyncState.ERROR);
        else if (receivedSnapshot && !online) observer.accept(StudentTimetable.SyncState.OFFLINE);
        else if (!online || writingId != 0 || !local.pending().isEmpty())
            observer.accept(StudentTimetable.SyncState.PENDING);
        else observer.accept(StudentTimetable.SyncState.SYNCED);
    }
}
