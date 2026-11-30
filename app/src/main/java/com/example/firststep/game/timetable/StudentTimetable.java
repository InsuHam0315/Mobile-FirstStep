package com.example.firststep.game.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Device-local selections and student-reported room checks, isolated by signed-in UID. */
public final class StudentTimetable {
    private static final int MOBILE_SECTION_ID = 11765501;
    private static final String SECTION_PREFIX = "section.2026-2.";
    private final SharedPreferences preferences;

    public StudentTimetable(Context context, String uid) {
        if (uid == null || uid.isEmpty()) throw new IllegalArgumentException("Missing owner");
        preferences = context.getSharedPreferences("student_timetable_v1_" + uid, Context.MODE_PRIVATE);
    }

    public Set<Integer> registeredIds() {
        return selectedSections(preferences.getAll());
    }

    static Set<Integer> selectedSections(Map<String, ?> values) {
        Set<Integer> ids = new HashSet<>();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            if (!Boolean.TRUE.equals(entry.getValue())) continue;
            String key = entry.getKey();
            if (MobileCourse.ID.equals(key)) ids.add(MOBILE_SECTION_ID);
            else if (key.startsWith(SECTION_PREFIX)) {
                try {
                    ids.add(Integer.parseInt(key.substring(SECTION_PREFIX.length())));
                } catch (NumberFormatException ignored) {
                    // Ignore malformed or unrecognized entries without discarding valid selections.
                }
            }
        }
        return ids;
    }

    static String selectionKey(int id) {
        if (id <= 0) throw new IllegalArgumentException("Missing section id");
        // Keep the old preference as the single source of truth for this specific offering.
        return id == MOBILE_SECTION_ID ? MobileCourse.ID : SECTION_PREFIX + id;
    }

    public void setRegistered(int id, boolean enabled) {
        String key = selectionKey(id);
        SharedPreferences.Editor editor = preferences.edit();
        if (enabled) editor.putBoolean(key, true);
        else editor.remove(key);
        editor.apply();
    }

    public boolean registered() { return preferences.getBoolean(MobileCourse.ID, false); }
    public void setRegistered(boolean enabled) { setRegistered(MOBILE_SECTION_ID, enabled); }

    public boolean checked(String destination) {
        return preferences.getBoolean("checked." + destination, false);
    }
    public void setChecked(String destination, boolean checked) {
        preferences.edit().putBoolean("checked." + destination, checked).apply();
    }
}
