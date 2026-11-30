package com.example.firststep.game.timetable;

/** Published meeting block. Weekdays start with Monday = 1. */
public final class CourseMeeting {
    public final int weekday, periodStart, periodEnd;
    public final String roomRaw;

    CourseMeeting(int weekday, int periodStart, int periodEnd, String roomRaw) {
        this.weekday = weekday;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.roomRaw = roomRaw;
    }
}
