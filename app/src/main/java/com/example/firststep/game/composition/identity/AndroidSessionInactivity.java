package com.example.firststep.game.composition.identity;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import com.example.firststep.game.auth.SessionInactivity;
import com.example.firststep.game.auth.SessionInactivity.Lease;
import com.example.firststep.game.auth.SessionInactivity.Stage;
import com.example.firststep.game.ui.identity.IdentityActivity;
import java.util.function.LongSupplier;

/** Observes first-party UI and Android's Recents records without keeping a service alive. */
final class AndroidSessionInactivity {
  private final ActivityManager tasks;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Runnable check = () -> check(true);
  private final SessionInactivity lease;
  private volatile LongSupplier clock = SystemClock::elapsedRealtime;
  private Runnable expired = () -> {};
  private Activity resumed;
  private Activity redirectSource;

  AndroidSessionInactivity(Context context) {
    tasks = context.getSystemService(ActivityManager.class);
    lease = new SessionInactivity(() -> clock.getAsLong(), this::taskExists,
        new PreferencesStore(context, bootCount(context)));
    check(false);
  }

  private static int bootCount(Context context) {
    try {
      return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    } catch (SecurityException unavailable) {
      return -1;
    }
  }

  SessionInactivity lease() { return lease; }

  Runnable observeExpiration(Runnable listener) {
    Runnable previous = expired;
    expired = listener;
    return previous;
  }

  void entering() {
    check(false);
  }

  void resumed(Activity activity) {
    resumed = activity;
    if (redirectSource != null && activity != redirectSource
        && activity instanceof IdentityActivity && activity.isTaskRoot()) {
      redirectSource = null;
      Lease state = lease.recorded();
      if (state != null && state.stage == Stage.EXPIRED) lease.clear();
    }
    check(true);
  }

  void paused(Activity activity) {
    if (resumed == activity) resumed = null;
  }

  void contact(Activity activity) {
    if (resumed != activity) return;
    check(true);
    Lease previous = lease.recorded();
    lease.contact(activity.getTaskId());
    if (previous != lease.recorded()) schedule();
  }

  void changed() { schedule(); }

  // An Activity resume never advances the lease, even when called after rotating or using Home.
  boolean check(boolean allowRoute) {
    int task = lease.expireIfNeeded();
    if (task >= 0) expired.run();
    Lease state = lease.recorded();
    if (allowRoute && state != null && state.stage == Stage.EXPIRED && resumed != null
        && redirectSource == null) {
      // A retained launcher may still own the ViewModel for an expired provider attempt.
      redirectSource = resumed;
      resumed.startActivity(new Intent(resumed, IdentityActivity.class)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
    schedule();
    return task >= 0;
  }

  private void schedule() {
    main.removeCallbacks(check);
    Lease state = lease.recorded();
    if (state != null && state.stage != Stage.EXPIRED) {
      main.postDelayed(check, Math.max(0, state.deadline - clock.getAsLong()));
    }
  }

  private boolean taskExists(int taskId) {
    if (tasks == null || taskId < 0) return false;
    try {
      for (ActivityManager.AppTask task : tasks.getAppTasks()) {
        try {
          ActivityManager.RecentTaskInfo info = task.getTaskInfo();
          if (info != null && info.persistentId == taskId) return true;
        } catch (IllegalArgumentException removed) {
          // The task may have been removed between enumeration and reading its info.
        }
      }
    } catch (SecurityException unavailable) {
      return false;
    }
    return false;
  }

  void useClockForTest(LongSupplier elapsed) { clock = elapsed; }

  private static final class PreferencesStore implements SessionInactivity.Store {
    private final SharedPreferences prefs;
    private final int boot;

    PreferencesStore(Context context, int boot) {
      this.boot = boot;
      prefs = context.getSharedPreferences("firststep.session.inactivity", Context.MODE_PRIVATE);
    }

    @Override public Lease read() {
      if (!prefs.contains("stage")) return null;
      try {
        int taskId = prefs.getInt("task", -1);
        if (boot < 0 || prefs.getInt("boot", -1) != boot)
          return new Lease(Stage.EXPIRED, taskId, 0, null);
        return new Lease(Stage.valueOf(prefs.getString("stage", "")), taskId,
            prefs.getLong("deadline", 0), prefs.getString("owner", null));
      } catch (IllegalArgumentException | ClassCastException invalid) {
        return new Lease(Stage.EXPIRED, -1, 0, null);
      }
    }

    @SuppressLint("ApplySharedPref")
    @Override public boolean write(Lease value, boolean durable) {
      SharedPreferences.Editor editor = prefs.edit().clear();
      if (value != null) editor.putInt("boot", boot).putString("stage", value.stage.name())
          .putInt("task", value.taskId).putLong("deadline", value.deadline).putString("owner", value.owner);
      if (durable) return editor.commit();
      editor.apply();
      return true;
    }
  }
}
