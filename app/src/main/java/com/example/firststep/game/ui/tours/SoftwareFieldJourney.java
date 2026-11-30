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
  private final Context app;
  private final StudentLearningHistory.Recording owner;
  private final boolean matchesLaunch;

  private SoftwareFieldJourney(Context context, Intent launch) {
    app = context.getApplicationContext();
    owner = currentOwner(app);
    String key = owner == null ? null : owner.sessionKey();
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
    StudentLearningHistory.Recording owner = currentOwner(context);
    return intent.putExtra(EXTRA_OWNER, owner == null ? (String) null : owner.sessionKey());
  }

  public boolean isCurrent() {
    return matchesLaunch && (owner != null ? owner.isCurrent() : currentOwner(app) == null);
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
    if (owner.hasSoftwareOfficeVisit()) return Stage.COMPLETE;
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
    storage().edit().putString(owner.sessionKey(), next.name()).apply();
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
