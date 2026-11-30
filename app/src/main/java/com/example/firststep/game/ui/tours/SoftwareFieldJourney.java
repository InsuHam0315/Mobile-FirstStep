package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.StudentLearningHistory;

/** Local resume bookmarks. Completed visits always come from the existing account history. */
public final class SoftwareFieldJourney {
  public enum Stage { NONE, WALKING, ARRIVED, INTRODUCTION, OFFICE, COMPLETE }

  private static final String PREFS = "software_field_journey_v1";
  private static final String EXTRA_OWNER = "software_field_owner";
  private static final String EXTRA_ATTEMPT = "software_field_attempt";
  private static final String EXTRA_STARTED = "software_field_started";
  private final Context app;
  private final StudentLearningHistory.Recording owner;
  private final boolean matchesLaunch;
  private final long attempt;
  private final long started;

  private SoftwareFieldJourney(Context context, Intent launch) {
    app = context.getApplicationContext();
    owner = currentOwner(app);
    discardResetBookmark();
    String key = owner == null ? null : owner.sessionKey();
    attempt = launch.hasExtra(EXTRA_OWNER) ? launch.getLongExtra(EXTRA_ATTEMPT, 0) : generation();
    started = launch.hasExtra(EXTRA_OWNER) ? launch.getLongExtra(EXTRA_STARTED, 0) : startedAt();
    matchesLaunch = !launch.hasExtra(EXTRA_OWNER)
        || java.util.Objects.equals(key, launch.getStringExtra(EXTRA_OWNER));
  }

  private static StudentLearningHistory.Recording currentOwner(Context context) {
    return H07VariantFactory.create(context).learningHistory().map(StudentLearningHistory::begin).orElse(null);
  }

  public static SoftwareFieldJourney bind(Context context, Intent launch) {
    return new SoftwareFieldJourney(context, launch);
  }

  public static Intent ownedIntent(Context context, Intent intent) {
    SoftwareFieldJourney current = bind(context, new Intent());
    return intent.putExtra(EXTRA_OWNER, current.owner == null ? null : current.owner.sessionKey())
        .putExtra(EXTRA_ATTEMPT, current.attempt).putExtra(EXTRA_STARTED, current.started);
  }

  private long generation() {
    return owner == null ? 0 : storage().getLong(owner.sessionKey() + ".attempt", 0);
  }

  private long startedAt() {
    if (owner == null) return 0;
    String key = owner.sessionKey();
    // A stamp screen opened from an offline cache must also close when its stamp is reset.
    long stamp = owner.softwareOfficeStampTime();
    if (stamp > 0 && !storage().getBoolean(key + ".replaying", false)) return stamp;
    // Old bookmarks did not store a start time. Never turn one into a post-reset trip.
    return storage().getLong(key + ".started", storage().contains(key) ? 0 : System.currentTimeMillis());
  }

  private void discardResetBookmark() {
    if (owner == null || owner.tourResetCutoff() == 0) return;
    String key = owner.sessionKey();
    if (!storage().contains(key) || storage().getLong(key + ".started", 0) > owner.tourResetCutoff()) return;
    storage().edit().remove(key).remove(key + ".started").remove(key + ".replaying")
        .remove(key + ".ARRIVED").remove(key + ".OFFICE").putLong(key + ".attempt", generation() + 1).apply();
  }

  public boolean isCurrent() {
    return matchesLaunch && (owner == null ? currentOwner(app) == null
        : owner.isCurrent() && generation() == attempt
            && (owner.tourResetCutoff() == 0 || started > owner.tourResetCutoff()));
  }

  public static boolean hasStamp(Context context) {
    StudentLearningHistory.Recording current = currentOwner(context);
    return current != null && current.hasSoftwareOfficeVisit();
  }

  /** Close an open activity immediately if logout or a switch revokes the captured owner. */
  public Runnable watchOwner(Runnable revoked) {
    return H07VariantFactory.create(app).learningHistory()
        .map(history -> history.observe(state -> { if (!isCurrent()) revoked.run(); }))
        .orElse(() -> {});
  }

  private SharedPreferences storage() { return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

  public static Stage stage(Context context) {
    return new SoftwareFieldJourney(context, new Intent()).stage();
  }

  public Stage stage() {
    if (owner == null || !isCurrent()) return Stage.NONE;
    if (!isReplay() && owner.hasSoftwareOfficeVisit()) return Stage.COMPLETE;
    String value = storage().getString(owner.sessionKey(), "");
    switch (value) {
      case "WALKING": return Stage.WALKING;
      case "ARRIVED": return Stage.ARRIVED;
      case "INTRODUCTION": return Stage.INTRODUCTION;
      case "OFFICE": return Stage.OFFICE;
      default: return Stage.NONE;
    }
  }

  public void reached(Stage next) {
    if (owner == null || !isCurrent() || next == Stage.COMPLETE || next.ordinal() <= stage().ordinal()) return;
    storage().edit().putString(owner.sessionKey(), next.name())
        .putLong(owner.sessionKey() + ".started", started).apply();
  }

  boolean isReplay() {
    return owner != null && isCurrent() && storage().getBoolean(owner.sessionKey() + ".replaying", false);
  }

  /** Complete a local replay. The original visit timestamp and outbox are untouched. */
  boolean finishReplay() {
    if (!isReplay() || stage() != Stage.OFFICE) return false;
    String key = owner.sessionKey();
    storage().edit().remove(key + ".replaying").remove(key).remove(key + ".started")
        .remove(key + ".ARRIVED").remove(key + ".OFFICE").apply();
    return true;
  }

  /** Called only when the student chooses to walk the completed course again. */
  public static Intent replayIntent(Context context) {
    SoftwareFieldJourney course = bind(context, new Intent());
    if (course.stage() != Stage.COMPLETE) return resumeIntent(context);
    String key = course.owner.sessionKey();
    course.storage().edit().putLong(key + ".attempt", course.attempt + 1)
        .putLong(key + ".started", System.currentTimeMillis()).putBoolean(key + ".replaying", true)
        .putString(key, Stage.WALKING.name()).remove(key + ".ARRIVED").remove(key + ".OFFICE").apply();
    return RouteMapActivity.softwareFieldVisitIntent(context);
  }

  /** Store only the number of clues opened, never a camera frame, bearing or entered room value. */
  int hintLevel(Stage step) {
    if (!isHintStep(step) || owner == null || !isCurrent()) return 0;
    return Math.max(0, Math.min(2, storage().getInt(owner.sessionKey() + "." + step, 0)));
  }

  void rememberHint(Stage step, int level) {
    if (!isHintStep(step) || owner == null || !isCurrent() || level < 1 || level > 2) return;
    if (level > hintLevel(step)) {
      storage().edit().putInt(owner.sessionKey() + "." + step, level).apply();
    }
  }

  private static boolean isHintStep(Stage step) { return step == Stage.ARRIVED || step == Stage.OFFICE; }

  public static Intent resumeIntent(Context context) {
    switch (stage(context)) {
      case ARRIVED:
        return ownedIntent(context, new Intent(context, SoftwareFieldDiscoveryActivity.class));
      case INTRODUCTION:
      case OFFICE:
      case COMPLETE:
        return StudentTourActivity.fieldIntroductionIntent(context);
      default:
        return RouteMapActivity.softwareFieldVisitIntent(context);
    }
  }
}
