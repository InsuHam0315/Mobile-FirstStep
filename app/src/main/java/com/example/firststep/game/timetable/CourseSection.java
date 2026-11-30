package com.example.firststep.game.timetable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** One published section of the bundled term. Missing source text is represented by an empty string. */
public final class CourseSection {
    private static final Pattern SEPARATORS = Pattern.compile("[\\s·-]+");
    public final int id;
    public final boolean scheduleConflict;
    public final String courseCode, section, title, department, instructor, scheduleRaw, roomRaw;
    public final List<CourseMeeting> meetings;
    private final String searchText;

    CourseSection(int id, String courseCode, String section, String title, String department,
                  String instructor, String scheduleRaw, String roomRaw, List<CourseMeeting> meetings) {
        this(id, courseCode, section, title, department, instructor, scheduleRaw, roomRaw, meetings, false);
    }

    CourseSection(int id, String courseCode, String section, String title, String department,
                  String instructor, String scheduleRaw, String roomRaw, List<CourseMeeting> meetings,
                  boolean scheduleConflict) {
        this.scheduleConflict = scheduleConflict;
        this.id = id;
        this.courseCode = courseCode;
        this.section = section;
        this.title = title;
        this.department = department;
        this.instructor = instructor;
        this.scheduleRaw = scheduleRaw;
        this.roomRaw = roomRaw;
        this.meetings = Collections.unmodifiableList(new ArrayList<>(meetings));
        this.searchText = normalize(title + "|" + courseCode + "-" + section + "|" + department + "|"
                + instructor + "|" + scheduleRaw + "|" + roomRaw + "|" + roomRaw.replace("디지털정보관", "151"));
    }

    static String normalize(String value) {
        return SEPARATORS.matcher(value.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    boolean matches(String normalizedQuery) {
        return searchText.contains(normalizedQuery);
    }
}
