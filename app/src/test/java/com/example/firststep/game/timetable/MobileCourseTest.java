package com.example.firststep.game.timetable;

import static org.junit.Assert.assertEquals;
import java.util.Calendar;
import org.junit.Test;

public class MobileCourseTest {
    private long at(int month, int day, int hour, int minute) {
        Calendar date = Calendar.getInstance(MobileCourse.zone());
        date.clear();
        date.set(2026, month - 1, day, hour, minute);
        return date.getTimeInMillis();
    }

    @Test public void normalWeekAndCurrentClass() {
        assertEquals(at(12, 1, 11, 0), MobileCourse.nextStart(at(11, 30, 21, 15)));
        assertEquals(at(12, 1, 11, 0), MobileCourse.nextStart(at(12, 1, 12, 59)));
        assertEquals(at(12, 3, 11, 0), MobileCourse.nextStart(at(12, 1, 13, 0)));
    }

    @Test public void holidaysMakeupDaysAndTermEnd() {
        assertEquals(at(9, 1, 11, 0), MobileCourse.nextStart(at(8, 15, 7, 30)));
        assertEquals(at(9, 29, 11, 0), MobileCourse.nextStart(at(9, 24, 9, 0)));
        assertEquals(at(12, 10, 11, 0), MobileCourse.nextStart(at(12, 8, 9, 0)));
        assertEquals(-1, MobileCourse.nextStart(at(12, 10, 13, 0)));
    }
}
