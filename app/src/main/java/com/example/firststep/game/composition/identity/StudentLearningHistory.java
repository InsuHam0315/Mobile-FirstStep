package com.example.firststep.game.composition.identity;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.json.JSONObject;

/** Process-owned account history, with a durable outbox and server-confirmed restore. */
public final class StudentLearningHistory {
  public enum Status { NO_ACCOUNT, LOADING, READY, FAILED }
  public enum VisitStatus { NO_ACCOUNT, LOADING, FAILED, PENDING, SYNCED, EMPTY }

  public static final class Entry {
    public final String tourId, contentVersion;
    public final int score, total;
    public final long completedAtMillis;

    private Entry(String tourId, String contentVersion, int score, int total, long completedAtMillis) {
      this.tourId = tourId;
      this.contentVersion = contentVersion;
      this.score = score;
      this.total = total;
      this.completedAtMillis = completedAtMillis;
    }

    private String key() { return tourId + "_" + contentVersion; }

    private Map<String, Object> fields() {
      Map<String, Object> fields = new HashMap<>();
      fields.put("schemaVersion", 1);
      fields.put("tourId", tourId);
      fields.put("contentVersion", contentVersion);
      fields.put("score", score);
      fields.put("total", total);
      fields.put("completedAtMillis", completedAtMillis);
      return fields;
    }
  }

  public static final class State {
    public final Status status;
    public final List<Entry> entries;
    public final boolean syncPending;
    public final VisitStatus softwareOfficeVisitStatus;
    public final long softwareOfficeVisitedAtMillis;

    private State(Status status, List<Entry> entries, boolean syncPending,
        VisitStatus softwareOfficeVisitStatus, long softwareOfficeVisitedAtMillis) {
      this.status = status;
      this.entries = Collections.unmodifiableList(entries);
      this.syncPending = syncPending;
      this.softwareOfficeVisitStatus = softwareOfficeVisitStatus;
      this.softwareOfficeVisitedAtMillis = softwareOfficeVisitedAtMillis;
    }
  }

  /** A course launch capability. Changes to the signed-in owner revoke pending callbacks. */
  public final class Recording {
    private final Owner owner;

    private Recording(Owner owner) { this.owner = owner; }

    public String sessionKey() { return owner.key; }

    public boolean isCurrent() { return current(owner); }

    public long tourResetCutoff() { return resetCutoffs.getLong(owner.key, 0); }

    /** Timestamp of the office stamp, including a locally committed pending upload. */
    public long softwareOfficeStampTime() {
      return current(owner) && state.softwareOfficeVisitedAtMillis > tourResetCutoff()
          ? state.softwareOfficeVisitedAtMillis : 0;
    }

    public boolean hasSoftwareOfficeVisit() { return softwareOfficeStampTime() > 0; }

    /** Store the first software office visit recorded by the course for this account. */
    public void completeSoftwareOfficeVisit(Consumer<Boolean> saved) {
      long now = System.currentTimeMillis();
      if (now <= 0 || now > MAX_DATE || !current(owner)) {
        main.post(() -> saved.accept(false));
        return;
      }
      worker.execute(() -> {
        long visitedAt = 0;
        try {
          if (current(owner) && now > tourResetCutoff()) {
            discardVisitThrough(owner, tourResetCutoff());
            ContentValues values = new ContentValues();
            values.put("owner", owner.key);
            values.put("visited_at_millis", now);
            storage.getWritableDatabase().insertWithOnConflict("software_office_visit", null,
                values, SQLiteDatabase.CONFLICT_IGNORE);
            Visit visit = readSoftwareOfficeVisit(owner);
            visitedAt = visit.atMillis;
            if (visit.pending) publishVisit(owner, VisitStatus.PENDING, visitedAt);
            syncVisit(owner);
          }
        } catch (Exception storageFailure) {
          if (!owner.syncingVisit) visitFailure(owner);
        }
        long recordedAt = visitedAt;
        main.post(() -> saved.accept(recordedAt > 0 && current(owner)));
      });
    }

    public void complete(String tourId, String contentVersion, int score, int total,
        Consumer<Boolean> saved) {
      long now = System.currentTimeMillis();
      if (!valid(tourId, contentVersion, score, total, now) || !current(owner)) {
        main.post(() -> saved.accept(false));
        return;
      }
      Entry entry = new Entry(tourId, contentVersion, score, total, now);
      worker.execute(() -> {
        boolean success = false;
        try {
          if (current(owner)) {
            Map<String, Row> rows = read(owner);
            if (!rows.containsKey(entry.key())) {
              rows.put(entry.key(), new Row(entry, true));
              write(owner, rows);
            }
            publish(owner, Status.READY, rows);
            success = true;
            sync(owner);
          }
        } catch (Exception failure) {
          publishFailure(owner);
        }
        boolean committed = success;
        main.post(() -> saved.accept(committed && current(owner)));
      });
    }
  }

  private static final class Owner {
    final String uid, key;
    // Only the serial worker accesses these.
    boolean syncing;
    long retryDelay = 2_000L;
    Runnable retry;
    boolean syncingVisit;
    long visitRetryDelay = 2_000L;
    Runnable visitRetry;

    Owner(String uid, String key) {
      this.uid = uid;
      this.key = key;
    }
  }

  private static final class Visit {
    final long atMillis;
    final boolean pending;

    Visit(long atMillis, boolean pending) {
      this.atMillis = atMillis;
      this.pending = pending;
    }
  }

  private static final class Row {
    final Entry entry;
    final boolean pending;
    Row(Entry entry, boolean pending) {
      this.entry = entry;
      this.pending = pending;
    }
  }

  private static final String VERSION = "student_tours_v1";
  private static final long MAX_DATE = 253402300799999L;
  private static final List<String> TOUR_IDS = Arrays.asList("software", "korean", "child_studies",
      "marine_bio_resources", "civil_engineering", "nursing", "graduate_education");
  private final FirebaseAuth auth;
  private final FirebaseFirestore db;
  private final String projectId;
  private final Predicate<String> authorized;
  private final SQLiteOpenHelper storage;
  private final SharedPreferences resetCutoffs;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Executor worker = Executors.newSingleThreadExecutor();
  private final Set<Consumer<State>> observers = new HashSet<>();
  private volatile Owner owner;
  private volatile State state = emptyState(Status.NO_ACCOUNT);

  StudentLearningHistory(Context context, FirebaseAuth auth, FirebaseFirestore db, String projectId,
      Predicate<String> authorized) {
    this(context, auth, db, projectId, "firststep-student-learning-history.db", authorized);
  }

  StudentLearningHistory(Context context, FirebaseAuth auth, FirebaseFirestore db, String projectId,
      String databaseName) {
    this(context, auth, db, projectId, databaseName, uid -> true);
  }

  private StudentLearningHistory(Context context, FirebaseAuth auth, FirebaseFirestore db, String projectId,
      String databaseName, Predicate<String> authorized) {
    this.auth = auth;
    this.db = db;
    this.projectId = projectId;
    this.authorized = authorized;
    resetCutoffs = context.getSharedPreferences("software_tour_reset_cutoffs", Context.MODE_PRIVATE);
    storage = new SQLiteOpenHelper(context, databaseName, null, 3) {
      @Override public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE history (owner TEXT PRIMARY KEY NOT NULL, rows TEXT NOT NULL)");
        createSoftwareOfficeVisitTable(database);
      }

      @Override public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if ((oldVersion != 1 && oldVersion != 2) || newVersion != 3)
          throw new IllegalStateException("No learning history database migration");
        if (oldVersion == 1) {
          createSoftwareOfficeVisitTable(database);
        } else {
          database.execSQL("ALTER TABLE software_office_visit "
              + "ADD COLUMN pending INTEGER NOT NULL DEFAULT 1");
        }
      }
    };
    auth.addAuthStateListener(ignored -> {
      Owner captured = owner;
      if (captured != null && !isSupportedOwner(captured.uid)) confirm(null);
    });
  }

  void confirm(String uid) {
    if (uid != null && !isSupportedOwner(uid)) uid = null;
    if (owner == null && uid == null || owner != null && owner.uid.equals(uid)) return;
    Owner next = uid == null ? null : new Owner(uid, ownerKey(uid));
    owner = next;
    update(emptyState(next == null ? Status.NO_ACCOUNT : Status.LOADING));
    if (next != null) refresh();
  }

  /** Start a new course. Returns null for guests and accounts without a confirmed profile. */
  public Recording begin() {
    Owner captured = owner;
    return current(captured) ? new Recording(captured) : null;
  }

  /** Restore only a course captured for the same account. A missing key cannot grant access. */
  public Recording begin(String savedSessionKey) {
    Recording recording = begin();
    return recording != null && recording.sessionKey().equals(savedSessionKey) ? recording : null;
  }

  /** Register on the main thread and unsubscribe when the UI is hidden. */
  public Runnable observe(Consumer<State> observer) {
    observers.add(observer);
    observer.accept(current(owner) ? state : emptyState(Status.NO_ACCOUNT));
    return () -> observers.remove(observer);
  }

  /** Load local history immediately, then attempt remote restore and pending writes. */
  public void refresh() {
    Owner captured = owner;
    if (!current(captured)) return;
    worker.execute(() -> {
      if (!current(captured)) return;
      try {
        publish(captured, Status.READY, read(captured));
        sync(captured);
      } catch (Exception failure) {
        publishFailure(captured);
      }
      syncVisit(captured);
    });
  }

  private boolean isSupportedOwner(String uid) {
    FirebaseUser user = auth.getCurrentUser();
    return authorized.test(uid) && SupportedIdentityProviders.isSupported(user) && user.getUid().equals(uid);
  }

  private boolean current(Owner captured) {
    return captured != null && owner == captured && isSupportedOwner(captured.uid);
  }

  private String ownerKey(String uid) {
    try {
      byte[] hash = MessageDigest.getInstance("SHA-256")
          .digest((projectId + "/" + uid).getBytes(StandardCharsets.UTF_8));
      return android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  private CollectionReference collection(Owner captured) {
    return db.collection("users").document(captured.uid).collection("studentLearningHistory");
  }

  private void sync(Owner captured) {
    if (!current(captured) || captured.syncing) return;
    if (captured.retry != null) main.removeCallbacks(captured.retry);
    captured.syncing = true;
    syncNext(captured);
  }

  private void syncNext(Owner captured) {
    if (!current(captured)) return;
    try {
      for (Row row : read(captured).values()) {
        if (row.pending) {
          upload(captured, row.entry);
          return;
        }
      }
      restore(captured);
    } catch (Exception failure) {
      syncFailure(captured);
    }
  }

  private void upload(Owner captured, Entry entry) {
    db.runTransaction(transaction -> {
      if (!current(captured)) throw new IllegalStateException("Learning history owner changed");
      var ref = collection(captured).document(entry.key());
      DocumentSnapshot existing = transaction.get(ref);
      if (!current(captured)) throw new IllegalStateException("Learning history owner changed");
      if (existing.exists()) return decode(entry.key(), existing.getData());
      transaction.set(ref, entry.fields());
      return entry;
    }).addOnCompleteListener(worker, task -> {
      if (!current(captured)) return;
      if (!task.isSuccessful()) {
        syncFailure(captured);
        return;
      }
      try {
        Map<String, Row> rows = read(captured);
        rows.put(entry.key(), new Row(task.getResult(), false));
        write(captured, rows);
        publish(captured, Status.READY, rows);
        syncNext(captured);
      } catch (Exception failure) {
        syncFailure(captured);
      }
    });
  }

  private void restore(Owner captured) {
    collection(captured).get(Source.SERVER).addOnCompleteListener(worker, task -> {
      if (!current(captured)) return;
      if (!task.isSuccessful()) {
        syncFailure(captured);
        return;
      }
      try {
        Map<String, Row> rows = read(captured);
        Map<String, Row> merged = new LinkedHashMap<>();
        for (DocumentSnapshot doc : task.getResult().getDocuments()) {
          if (doc.getMetadata().hasPendingWrites())
            throw new IllegalStateException("Learning history server acknowledgement pending");
          Entry entry = decode(doc.getId(), doc.getData());
          merged.put(entry.key(), new Row(entry, false));
        }
        for (Row row : rows.values())
          if (row.pending) merged.putIfAbsent(row.entry.key(), row);
        write(captured, merged);
        publish(captured, Status.READY, merged);
        captured.syncing = false;
        captured.retryDelay = 2_000L;
        if (merged.values().stream().anyMatch(row -> row.pending)) sync(captured);
      } catch (Exception failure) {
        syncFailure(captured);
      }
    });
  }

  private void syncFailure(Owner captured) {
    captured.syncing = false;
    if (!current(captured)) return;
    publishFailure(captured);
    long delay = captured.retryDelay;
    captured.retryDelay = Math.min(delay * 2, 60_000L);
    captured.retry = () -> worker.execute(() -> sync(captured));
    main.postDelayed(captured.retry, delay);
  }

  private void publishFailure(Owner captured) {
    try {
      publish(captured, Status.FAILED, read(captured));
    } catch (Exception invalidStorage) {
      publish(captured, Status.FAILED, Collections.emptyMap());
    }
  }

  private static State emptyState(Status status) {
    VisitStatus visitStatus = status == Status.NO_ACCOUNT ? VisitStatus.NO_ACCOUNT : VisitStatus.LOADING;
    return new State(status, Collections.emptyList(), false, visitStatus, 0);
  }

  private void publish(Owner captured, Status status, Map<String, Row> rows) {
    List<Entry> entries = new ArrayList<>();
    boolean pending = false;
    for (Row row : rows.values()) {
      entries.add(row.entry);
      pending |= row.pending;
    }
    entries.sort(Comparator.comparingLong((Entry entry) -> entry.completedAtMillis).reversed()
        .thenComparing(entry -> entry.tourId));
    boolean syncPending = pending;
    main.post(() -> {
      if (current(captured)) {
        update(new State(status, entries, syncPending, state.softwareOfficeVisitStatus,
            state.softwareOfficeVisitedAtMillis));
      }
    });
  }

  private void update(State next) {
    state = next;
    for (Consumer<State> observer : new ArrayList<>(observers)) {
      if (state != next) return;
      observer.accept(next);
    }
  }

  private static void createSoftwareOfficeVisitTable(SQLiteDatabase database) {
    database.execSQL("CREATE TABLE software_office_visit "
        + "(owner TEXT PRIMARY KEY NOT NULL, visited_at_millis INTEGER NOT NULL, "
        + "pending INTEGER NOT NULL DEFAULT 1)");
  }

  private Visit readSoftwareOfficeVisit(Owner captured) {
    try (Cursor cursor = storage.getReadableDatabase().query("software_office_visit",
        new String[]{"visited_at_millis", "pending"}, "owner = ?", new String[]{captured.key},
        null, null, null)) {
      return cursor.moveToFirst() ? new Visit(cursor.getLong(0), cursor.getInt(1) != 0)
          : new Visit(0, false);
    }
  }

  private DocumentReference visitDocument(Owner captured) {
    return db.collection("users").document(captured.uid).collection("fieldVisits")
        .document("software-office");
  }

  private void syncVisit(Owner captured) {
    if (!current(captured) || captured.syncingVisit) return;
    if (captured.visitRetry != null) main.removeCallbacks(captured.visitRetry);
    captured.syncingVisit = true;
    try {
      Visit visit = readSoftwareOfficeVisit(captured);
      if (visit.atMillis > resetCutoffs.getLong(captured.key, 0)) {
        publishVisit(captured, visit.pending ? VisitStatus.PENDING : VisitStatus.LOADING, visit.atMillis);
      }
      reconcileVisit(captured, visit.atMillis);
    } catch (Exception failure) {
      visitFailure(captured);
    }
  }

  private static final class VisitSync {
    final long cutoff;
    final long visitedAt;
    VisitSync(long cutoff, long visitedAt) { this.cutoff = cutoff; this.visitedAt = visitedAt; }
  }

  /** Reading the reset marker inside the transaction also protects a replaying offline upload
   * when an administrator resets the account concurrently with synchronization. */
  private void reconcileVisit(Owner captured, long localAt) {
    DocumentReference visit = visitDocument(captured);
    DocumentReference reset = db.collection("users").document(captured.uid)
        .collection("tourResets").document("current");
    db.runTransaction(transaction -> {
      requireVisitOwner(captured);
      DocumentSnapshot marker = transaction.get(reset);
      long cutoff = resetCutoffs.getLong(captured.key, 0);
      if (marker.exists()) {
        Object value = marker.get("cutoffMillis");
        if (!(value instanceof Long) || (Long) value <= 0 || (Long) value > MAX_DATE) {
          throw new IllegalArgumentException("Invalid tour reset cutoff");
        }
        cutoff = Math.max(cutoff, (Long) value);
      }
      long remoteAt = decodeVisit(transaction.get(visit));
      requireVisitOwner(captured);
      long accepted = remoteAt > cutoff ? remoteAt : 0;
      if (localAt > cutoff && (accepted == 0 || localAt < accepted)) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("schemaVersion", 1);
        fields.put("visitedAtMillis", localAt);
        transaction.set(visit, fields);
        accepted = localAt;
      }
      return new VisitSync(cutoff, accepted);
    }).addOnCompleteListener(worker, task -> {
      if (!current(captured)) return;
      if (!task.isSuccessful()) { visitFailure(captured); return; }
      try {
        VisitSync result = task.getResult();
        if (result.cutoff > resetCutoffs.getLong(captured.key, 0)) {
          resetCutoffs.edit().putLong(captured.key, result.cutoff).apply();
        }
        discardVisitThrough(captured, result.cutoff);
        // A new visit may have been saved since the transaction started. Keep its pending row.
        Visit latest = readSoftwareOfficeVisit(captured);
        if (latest.atMillis > 0 && (result.visitedAt == 0 || latest.atMillis < result.visitedAt)) {
          captured.syncingVisit = false;
          syncVisit(captured);
        } else {
          finishVisitSync(captured, result.visitedAt);
        }
      } catch (Exception storageFailure) {
        visitFailure(captured);
      }
    });
  }

  private void discardVisitThrough(Owner captured, long cutoff) {
    if (cutoff > 0) storage.getWritableDatabase().delete("software_office_visit",
        "owner = ? AND visited_at_millis <= ?", new String[]{captured.key, Long.toString(cutoff)});
  }

  private void requireVisitOwner(Owner captured) {
    if (!current(captured)) throw new IllegalStateException("Office visit owner changed");
  }

  private static long decodeVisit(DocumentSnapshot snapshot) {
    if (!snapshot.exists()) return 0;
    Map<String, Object> fields = snapshot.getData();
    if (fields == null || fields.size() != 2 || integer(fields.get("schemaVersion")) != 1) {
      throw new IllegalArgumentException("Invalid office visit schema");
    }
    long atMillis = integer(fields.get("visitedAtMillis"));
    if (atMillis <= 0 || atMillis > MAX_DATE) {
      throw new IllegalArgumentException("Invalid office visit date");
    }
    return atMillis;
  }

  private void finishVisitSync(Owner captured, long atMillis) {
    if (atMillis > 0) {
      ContentValues values = new ContentValues();
      values.put("owner", captured.key);
      values.put("visited_at_millis", atMillis);
      values.put("pending", 0);
      storage.getWritableDatabase().replaceOrThrow("software_office_visit", null, values);
    }
    captured.syncingVisit = false;
    captured.visitRetryDelay = 2_000L;
    publishVisit(captured, atMillis > 0 ? VisitStatus.SYNCED : VisitStatus.EMPTY, atMillis);
  }

  private void visitFailure(Owner captured) {
    captured.syncingVisit = false;
    if (!current(captured)) return;
    try {
      Visit local = readSoftwareOfficeVisit(captured);
      long at = local.atMillis > resetCutoffs.getLong(captured.key, 0) ? local.atMillis : 0;
      publishVisit(captured, local.pending && at > 0 ? VisitStatus.PENDING : VisitStatus.FAILED, at);
    } catch (Exception storageFailure) {
      publishVisit(captured, VisitStatus.FAILED, 0);
    }
    if (captured.visitRetry != null) main.removeCallbacks(captured.visitRetry);
    long delay = captured.visitRetryDelay;
    captured.visitRetryDelay = Math.min(delay * 2, 60_000L);
    captured.visitRetry = () -> worker.execute(() -> syncVisit(captured));
    main.postDelayed(captured.visitRetry, delay);
  }

  private void publishVisit(Owner captured, VisitStatus status, long atMillis) {
    main.post(() -> {
      if (current(captured)) {
        if (atMillis > 0 && atMillis <= resetCutoffs.getLong(captured.key, 0)) return;
        if (status == VisitStatus.LOADING && state.softwareOfficeVisitStatus != VisitStatus.LOADING)
          return;
        update(new State(state.status, state.entries, state.syncPending, status, atMillis));
      }
    });
  }

  private Map<String, Row> read(Owner captured) throws Exception {
    JSONObject stored;
    try (Cursor cursor = storage.getReadableDatabase().query("history", new String[]{"rows"},
        "owner = ?", new String[]{captured.key}, null, null, null)) {
      stored = new JSONObject(cursor.moveToFirst() ? cursor.getString(0) : "{}");
    }
    Map<String, Row> rows = new LinkedHashMap<>();
    var keys = stored.keys();
    while (keys.hasNext()) {
      String key = keys.next();
      JSONObject row = stored.getJSONObject(key);
      JSONObject fields = row.getJSONObject("entry");
      Map<String, Object> decoded = new HashMap<>();
      var fieldKeys = fields.keys();
      while (fieldKeys.hasNext()) {
        String name = fieldKeys.next();
        decoded.put(name, fields.get(name));
      }
      rows.put(key, new Row(decode(key, decoded), row.getBoolean("pending")));
    }
    return rows;
  }

  private void write(Owner captured, Map<String, Row> rows) throws Exception {
    JSONObject stored = new JSONObject();
    for (Row row : rows.values()) {
      stored.put(row.entry.key(), new JSONObject().put("entry", new JSONObject(row.entry.fields()))
          .put("pending", row.pending));
    }
    ContentValues values = new ContentValues();
    values.put("owner", captured.key);
    values.put("rows", stored.toString());
    storage.getWritableDatabase().replaceOrThrow("history", null, values);
  }

  private static Entry decode(String key, Map<String, Object> fields) {
    if (fields == null || fields.size() != 6 || integer(fields.get("schemaVersion")) != 1)
      throw new IllegalArgumentException("Invalid learning history schema");
    String id = (String) fields.get("tourId");
    String version = (String) fields.get("contentVersion");
    long score = integer(fields.get("score"));
    long total = integer(fields.get("total"));
    long completed = integer(fields.get("completedAtMillis"));
    if (score < 0 || score > 3 || total != 3 || !valid(id, version, (int) score, (int) total, completed))
      throw new IllegalArgumentException("Invalid learning history entry");
    Entry entry = new Entry(id, version, (int) score, (int) total, completed);
    if (!entry.key().equals(key)) throw new IllegalArgumentException("Invalid learning history key");
    return entry;
  }

  private static long integer(Object value) {
    if (value instanceof Long || value instanceof Integer) return ((Number) value).longValue();
    throw new IllegalArgumentException("Invalid learning history number");
  }

  private static boolean valid(String id, String version, int score, int total, long completed) {
    return id != null && TOUR_IDS.contains(id) && VERSION.equals(version) && total == 3
        && score >= 0 && score <= total && completed > 0 && completed <= MAX_DATE;
  }
}
