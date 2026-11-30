package com.example.firststep.game.timetable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Autumn 2026 taught meetings in Korea time, including designated university makeup days. */
public final class CourseSchedule {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDate FIRST = LocalDate.of(2026, 9, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 12, 10);

    private CourseSchedule() {}

    public static final class Occurrence {
        public final CourseSection course;
        public final CourseMeeting meeting;
        public final long startMillis, endMillis;

        private Occurrence(CourseSection course, CourseMeeting meeting, long startMillis, long endMillis) {
            this.course = course;
            this.meeting = meeting;
            this.startMillis = startMillis;
            this.endMillis = endMillis;
        }
    }

    public static Occurrence next(List<CourseSection> courses, long now) {
        if (courses.isEmpty()) return null;
        LocalDate day = Instant.ofEpochMilli(now).atZone(SEOUL).toLocalDate();
        if (day.isBefore(FIRST)) day = FIRST;
        while (!day.isAfter(LAST)) {
            int weekday = teachingWeekday(day);
            long midnight = day.atStartOfDay(SEOUL).toInstant().toEpochMilli();
            Occurrence first = null;
            for (CourseSection course : courses) {
                for (CourseMeeting meeting : course.meetings) {
                    if (meeting.weekday != weekday || meeting.weekday < 1
                            || meeting.periodStart < 1 || meeting.periodStart > meeting.periodEnd
                            || meeting.periodEnd > 10) continue;
                    // The student supplied a separate 11:00 start for offering 117655.
                    int minute = "117655".equals(course.courseCode) && meeting.periodStart == 3
                            && meeting.periodEnd == 4 ? 0 : 10;
                    long start = midnight + ((8 + meeting.periodStart) * 60L + minute) * 60000L;
                    long end = midnight + (9 + meeting.periodEnd) * 3600000L;
                    if (now < end && (first == null || start < first.startMillis
                            || (start == first.startMillis && course.id < first.course.id))) {
                        first = new Occurrence(course, meeting, start, end);
                    }
                }
            }
            if (first != null) return first;
            day = day.plusDays(1);
        }
        return null;
    }

    private static int teachingWeekday(LocalDate day) {
        switch (day.getMonthValue() * 100 + day.getDayOfMonth()) {
            case 924: case 925: case 926: case 1003: case 1005: case 1009: return 0;
            case 1208: case 1209: return 5;
            default: return day.getDayOfWeek().getValue();
        }
    }
}
