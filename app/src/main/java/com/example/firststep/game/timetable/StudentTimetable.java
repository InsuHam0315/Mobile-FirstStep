package com.example.firststep.game.timetable;

import android.content.Context;
import android.content.SharedPreferences;

/** Device-local selection and student-reported room checks, isolated by signed-in UID. */
public final class StudentTimetable {
    private final SharedPreferences preferences;
    public StudentTimetable(Context context, String uid) {
        if (uid == null || uid.isEmpty()) throw new IllegalArgumentException("Missing owner");
        preferences = context.getSharedPreferences("student_timetable_v1_" + uid, Context.MODE_PRIVATE);
    }
    public boolean registered() { return preferences.getBoolean(MobileCourse.ID, false); }
    public void setRegistered(boolean enabled) {
        preferences.edit().putBoolean(MobileCourse.ID, enabled).apply();
    }
    public boolean checked(String destination) {
        return preferences.getBoolean("checked." + destination, false);
    }
    public void setChecked(String destination, boolean checked) {
        preferences.edit().putBoolean("checked." + destination, checked).apply();
    }
}
