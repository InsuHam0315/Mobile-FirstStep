package com.example.firststep.game.composition.identity;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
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
    public final long softwareOfficeVisitedAtMillis;

    private State(Status status, List<Entry> entries, boolean syncPending,
        long softwareOfficeVisitedAtMillis) {
      this.status = status;
      this.entries = Collections.unmodifiableList(entries);
      this.syncPending = syncPending;
      this.softwareOfficeVisitedAtMillis = softwareOfficeVisitedAtMillis;
    }
  }

  /** A course launch capability. Changes to the signed-in owner revoke pending callbacks. */
  public final class Recording {
    private final Owner owner;

    private Recording(Owner owner) { this.owner = owner; }

    public String sessionKey() { return owner.key; }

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
          if (current(owner)) {
            ContentValues values = new ContentValues();
            values.put("owner", owner.key);
            values.put("visited_at_millis", now);
            storage.getWritableDatabase().insertWithOnConflict("software_office_visit", null,
                values, SQLiteDatabase.CONFLICT_IGNORE);
            visitedAt = readSoftwareOfficeVisit(owner);
          }
        } catch (Exception storageFailure) {
          publishFailure(owner);
        }
        long recordedAt = visitedAt;
        main.post(() -> {
          if (recordedAt > 0 && current(owner)) {
            update(new State(state.status, state.entries, state.syncPending, recordedAt));
          }
          saved.accept(recordedAt > 0 && current(owner));
        });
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

    Owner(String uid, String key) {
      this.uid = uid;
      this.key = key;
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
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Executor worker = Executors.newSingleThreadExecutor();
  private final Set<Consumer<State>> observers = new HashSet<>();
  private volatile Owner owner;
  private State state = emptyState(Status.NO_ACCOUNT);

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
    storage = new SQLiteOpenHelper(context, databaseName, null, 2) {
      @Override public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE history (owner TEXT PRIMARY KEY NOT NULL, rows TEXT NOT NULL)");
        createSoftwareOfficeVisitTable(database);
      }

      @Override public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion != 1 || newVersion != 2)
          throw new IllegalStateException("No learning history database migration");
        createSoftwareOfficeVisitTable(database);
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
    return new State(status, Collections.emptyList(), false, 0);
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
    long visit;
    try {
      visit = readSoftwareOfficeVisit(captured);
    } catch (Exception storageFailure) {
      visit = 0;
      status = Status.FAILED;
    }
    long visitedAt = visit;
    Status publishedStatus = status;
    boolean syncPending = pending;
    main.post(() -> {
      if (current(captured)) {
        update(new State(publishedStatus, entries, syncPending,
            visitedAt > 0 ? visitedAt : state.softwareOfficeVisitedAtMillis));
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
        + "(owner TEXT PRIMARY KEY NOT NULL, visited_at_millis INTEGER NOT NULL)");
  }

  private long readSoftwareOfficeVisit(Owner captured) {
    try (Cursor cursor = storage.getReadableDatabase().query("software_office_visit",
        new String[]{"visited_at_millis"}, "owner = ?", new String[]{captured.key}, null, null, null)) {
      return cursor.moveToFirst() ? cursor.getLong(0) : 0;
    }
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
