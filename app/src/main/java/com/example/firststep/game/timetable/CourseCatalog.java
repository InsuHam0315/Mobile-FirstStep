package com.example.firststep.game.timetable;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads the immutable public catalogue. Enrollment never writes into this database. */
public final class CourseCatalog {
    private static final String ASSET = "timetable/2026-2.sqlite";
    private final Context context;
    private static List<CourseSection> snapshot;

    public CourseCatalog(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<CourseSection> search(String query, int limit) {
        List<CourseSection> results = new ArrayList<>();
        if (limit <= 0) return results;
        String normalized = CourseSection.normalize(query == null ? "" : query);
        for (CourseSection section : sections(context)) {
            if (section.matches(normalized)) {
                results.add(section);
                if (results.size() == limit) break;
            }
        }
        return results;
    }

    public List<CourseSection> enrolled(Set<Integer> ids) {
        List<CourseSection> result = new ArrayList<>();
        if (!ids.isEmpty()) {
            for (CourseSection section : sections(context)) {
                if (ids.contains(section.id)) result.add(section);
            }
        }
        return result;
    }

    private static synchronized List<CourseSection> sections(Context context) {
        if (snapshot != null) return snapshot;
        // SQLite needs a file, including for compressed APK assets. Read once per process.
        File copy = null;
        try {
            copy = File.createTempFile("term-catalog-", ".sqlite", context.getCacheDir());
            try (InputStream input = context.getAssets().open(ASSET);
                 FileOutputStream output = new FileOutputStream(copy)) {
                byte[] buffer = new byte[16384];
                int length;
                while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
            }
            try (SQLiteDatabase db = SQLiteDatabase.openDatabase(copy.getPath(), null,
                    SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS)) {
                snapshot = readSections(db);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to open the 2026-2 timetable", ex);
        } finally {
            if (copy != null) SQLiteDatabase.deleteDatabase(copy);
        }
        return snapshot;
    }

    private static List<CourseSection> readSections(SQLiteDatabase db) {
        Map<Integer, List<CourseMeeting>> meetings = new HashMap<>();
        try (Cursor rows = db.rawQuery("SELECT section_id, weekday, period_start, period_end, room_raw "
                + "FROM meetings ORDER BY section_id, weekday, period_start, id", null)) {
            while (rows.moveToNext()) {
                meetings.computeIfAbsent(rows.getInt(0), id -> new ArrayList<>())
                        .add(new CourseMeeting(rows.getInt(1), rows.getInt(2), rows.getInt(3), value(rows, 4)));
            }
        }
        List<CourseSection> sections = new ArrayList<>();
        try (Cursor rows = db.rawQuery("SELECT id, course_code, section, title, department, instructor, "
                + "schedule_raw, room_raw, schedule_status FROM sections ORDER BY title, course_code, section, id", null)) {
            while (rows.moveToNext()) {
                int id = rows.getInt(0);
                sections.add(new CourseSection(id, value(rows, 1), value(rows, 2), value(rows, 3),
                        value(rows, 4), value(rows, 5), value(rows, 6), value(rows, 7),
                        meetings.getOrDefault(id, Collections.emptyList()), "conflict".equals(value(rows, 8))));
            }
        }
        return Collections.unmodifiableList(sections);
    }

    private static String value(Cursor row, int column) {
        return row.isNull(column) ? "" : row.getString(column);
    }
}
