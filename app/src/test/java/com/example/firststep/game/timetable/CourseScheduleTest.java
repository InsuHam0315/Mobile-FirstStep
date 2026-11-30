package com.example.firststep.game.timetable;

import static org.junit.Assert.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class CourseScheduleTest {
    private static long time(int month, int day, int hour, int minute) {
        return LocalDateTime.of(2026, month, day, hour, minute)
                .atZone(ZoneId.of("Asia/Seoul")).toInstant().toEpochMilli();
    }

    private static CourseSection section(int id, int weekday, int first, int last) {
        return new CourseSection(id, "test", "01", "Test Course", "department", "instructor",
                "", "Room-123", Collections.singletonList(new CourseMeeting(weekday, first, last, "Room-123")));
    }

    @Test public void countdownAndEndOfDayFollowTheSchoolClock() {
        CourseSection mobile = section(11765501, 2, 3, 4);
        long start = time(12, 1, 11, 0);
        assertEquals(25, CourseSchedule.minutesUntil(start, time(12, 1, 10, 35)));
        assertEquals(1, CourseSchedule.minutesUntil(start, start - 1));
        assertEquals(0, CourseSchedule.minutesUntil(start, start));
        assertEquals(start, CourseSchedule.next(Collections.singletonList(mobile), start).startMillis);
        assertTrue(CourseSchedule.hasClassToday(Collections.singletonList(mobile), time(12, 1, 13, 0)));
        assertNull(CourseSchedule.next(Collections.singletonList(mobile), time(12, 1, 13, 0)));
        assertFalse(CourseSchedule.sameSchoolDay(start, time(12, 2, 0, 0)));
        assertFalse(CourseSchedule.hasClassToday(Collections.singletonList(mobile), time(12, 8, 13, 0)));
    }

    @Test public void searchesNamesAndRoomsDespiteSpacesAndPunctuation() {
        CourseSection course = section(1, 1, 1, 1);
        assertTrue(course.matches(CourseSection.normalize("TESTcourse")));
        assertTrue(course.matches(CourseSection.normalize("Room 123")));
        assertFalse(course.matches(CourseSection.normalize("room 124")));
        CourseSection digital = new CourseSection(11765501, "117655", "01", "", "", "", "",
                "디지털정보관-102", Collections.emptyList());
        assertTrue(digital.matches(CourseSection.normalize("151-102")));
        assertTrue(digital.matches(CourseSection.normalize("117655-01")));
    }

    @Test public void selectsOngoingMeetingThenNextEnrolledMeeting() {
        CourseSection morning = section(2, 1, 1, 2);
        CourseSection midday = section(1, 1, 3, 3);
        assertEquals(morning, CourseSchedule.next(Arrays.asList(midday, morning), time(11, 30, 10, 55)).course);
        CourseSchedule.Occurrence next = CourseSchedule.next(Arrays.asList(midday, morning), time(11, 30, 11, 0));
        assertEquals(midday, next.course);
        assertEquals(time(11, 30, 11, 10), next.startMillis);
        assertEquals(time(11, 30, 12, 0), next.endMillis);
    }

    @Test public void fridayMakeupsReplaceTuesdayAndWednesdaySchedules() {
        CourseSection friday = section(3, 5, 1, 1);
        CourseSection tuesday = section(2, 2, 1, 1);
        assertEquals(friday, CourseSchedule.next(Arrays.asList(tuesday, friday), time(12, 8, 8, 0)).course);
        assertEquals(time(12, 9, 9, 10), CourseSchedule.next(Collections.singletonList(friday), time(12, 8, 10, 0)).startMillis);
        assertNull(CourseSchedule.next(Collections.singletonList(tuesday), time(12, 8, 0, 0)));
        assertEquals(time(10, 2, 9, 10), CourseSchedule.next(Collections.singletonList(friday), time(9, 25, 0, 0)).startMillis);
        assertEquals(time(10, 16, 9, 10), CourseSchedule.next(Collections.singletonList(friday), time(10, 9, 0, 0)).startMillis);
    }

    @Test public void firstMondayAndEveningPeriodsUseKoreanClock() {
        CourseSection evening = section(1, 1, 11, 13);
        CourseSchedule.Occurrence first = CourseSchedule.next(Collections.singletonList(evening), time(8, 15, 0, 0));
        assertEquals(time(8, 31, 19, 10), first.startMillis);
        assertEquals(time(8, 31, 22, 0), first.endMillis);
    }

    @Test public void excludesMissingPeriodsAndDatesBeyondTerm() {
        assertNull(CourseSchedule.next(Collections.singletonList(section(1, 1, 0, 0)), time(9, 1, 0, 0)));
        assertNull(CourseSchedule.next(Collections.singletonList(section(1, 2, 14, 14)), time(9, 1, 0, 0)));
        assertNull(CourseSchedule.next(Collections.singletonList(section(1, 4, 3, 4)), time(12, 11, 0, 0)));
    }
}
