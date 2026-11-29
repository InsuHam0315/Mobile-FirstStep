package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.os.Bundle;
import com.example.firststep.game.composition.identity.FirebaseIdentityRuntime;
import com.example.firststep.game.composition.identity.StudentLearningHistory;
import com.example.firststep.game.content.StudentTourCatalog;
import org.json.JSONArray;
import org.json.JSONObject;

/** Local, account-scoped unfinished software tour; never synchronized. */
final class StudentTourDraft {
  private static final String PREFS = "student_tour_drafts_v1";
  private StudentTourDraft() {}

  private static StudentLearningHistory.Recording current(Context context) {
    return FirebaseIdentityRuntime.get(context).learningHistory().map(h -> h.begin()).orElse(null);
  }

  static boolean exists(Context context) {
    StudentLearningHistory.Recording owner = current(context);
    return owner != null && read(context, owner.sessionKey()) != null;
  }

  static Bundle read(Context context, String owner) {
    if (owner == null) return null;
    String value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(owner, null);
    if (value == null) return null;
    try {
      JSONObject json = new JSONObject(value);
      if (!StudentTourCatalog.VERSION.equals(json.getString("version"))) return null;
      String page = json.getString("page");
      StudentTourViewModel.Page parsed = StudentTourViewModel.Page.valueOf(page);
      if (parsed == StudentTourViewModel.Page.CHOOSER || parsed == StudentTourViewModel.Page.RESULT)
        return null;
      Bundle state = new Bundle();
      state.putString("department", StudentTourCatalog.departmentNameForId("software"));
      state.putString("page", page);
      state.putInt("section", json.getInt("section"));
      state.putInt("question", json.getInt("question"));
      state.putInt("caption", json.getInt("caption"));
      state.putIntArray("observations", integers(json.getJSONArray("observations")));
      state.putIntArray("answers", integers(json.getJSONArray("answers")));
      state.putBoolean("discovered", json.getBoolean("discovered"));
      state.putBoolean("direct_entry", true);
      state.putString("history_owner", owner);
      return state;
    } catch (Exception invalid) {
      return null;
    }
  }

  private static int[] integers(JSONArray array) throws Exception {
    if (array.length() > 32) throw new IllegalArgumentException("Invalid draft");
    int[] values = new int[array.length()];
    for (int i = 0; i < values.length; i++) values[i] = array.getInt(i);
    return values;
  }

  static void write(Context context, StudentLearningHistory.Recording recording, Bundle state) {
    StudentLearningHistory.Recording now = current(context);
    if (recording == null || now == null || !recording.sessionKey().equals(now.sessionKey())) return;
    try {
      JSONObject json = new JSONObject();
      json.put("version", StudentTourCatalog.VERSION);
      json.put("page", state.getString("page"));
      json.put("section", state.getInt("section"));
      json.put("question", state.getInt("question"));
      json.put("caption", state.getInt("caption"));
      json.put("observations", new JSONArray(state.getIntArray("observations")));
      json.put("answers", new JSONArray(state.getIntArray("answers")));
      json.put("discovered", state.getBoolean("discovered"));
      context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .putString(recording.sessionKey(), json.toString()).apply();
    } catch (Exception invalid) {
      throw new IllegalStateException("Cannot save tour draft", invalid);
    }
  }

  static void clear(Context context, StudentLearningHistory.Recording recording) {
    StudentLearningHistory.Recording now = current(context);
    if (recording != null && now != null && recording.sessionKey().equals(now.sessionKey())) {
      context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
          .remove(recording.sessionKey()).apply();
    }
  }
}
