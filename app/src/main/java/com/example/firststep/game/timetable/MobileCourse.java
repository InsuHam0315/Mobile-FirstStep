package com.example.firststep.game.timetable;

import java.util.Arrays;
import java.util.Collections;
import java.util.TimeZone;

/** Compatibility API for the original mobile programming offering. */
public final class MobileCourse {
    public static final String ID = "2026-2/117655";
    public static final String ROOM = "151-102";
    public static final String LIBRARY = "central-library";
    public static final String DINING = "first-student-center";

    private MobileCourse() {}

    public static TimeZone zone() { return TimeZone.getTimeZone("Asia/Seoul"); }

    /** Includes a current meeting until its end. Exam slots need separate confirmation. */
    public static long nextStart(long nowMillis) {
        CourseSection original = new CourseSection(11765501, "117655", "01", "", "", "", "", ROOM,
                Arrays.asList(new CourseMeeting(2, 3, 4, ROOM), new CourseMeeting(4, 3, 4, ROOM)));
        CourseSchedule.Occurrence occurrence = CourseSchedule.next(Collections.singletonList(original), nowMillis);
        return occurrence == null ? -1 : occurrence.startMillis;
    }
}
