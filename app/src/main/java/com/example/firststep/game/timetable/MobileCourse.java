package com.example.firststep.game.timetable;

import java.util.Calendar;
import java.util.TimeZone;

/** Recurring taught meetings for offering 117655 in the autumn 2026 timetable (Korea time). */
public final class MobileCourse {
    public static final String ID = "2026-2/117655";
    public static final String ROOM = "151-102";
    public static final String LIBRARY = "central-library";
    public static final String DINING = "first-student-center";

    private MobileCourse() {}

    public static TimeZone zone() { return TimeZone.getTimeZone("Asia/Seoul"); }

    /** Includes a current meeting until its end. Exam slots need separate confirmation. */
    public static long nextStart(long nowMillis) {
        Calendar day = Calendar.getInstance(zone());
        day.setTimeInMillis(nowMillis);
        if (day.get(Calendar.YEAR) < 2026 || (day.get(Calendar.YEAR) == 2026
                && day.get(Calendar.MONTH) < Calendar.SEPTEMBER)) {
            day.set(2026, Calendar.SEPTEMBER, 1);
        }
        day.set(Calendar.HOUR_OF_DAY, 11);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        while (day.get(Calendar.YEAR) == 2026) {
            int monthDay = (day.get(Calendar.MONTH) + 1) * 100 + day.get(Calendar.DAY_OF_MONTH);
            if (monthDay > 1210) break;
            int weekday = day.get(Calendar.DAY_OF_WEEK);
            // Chuseok (9/24) is made up 12/10. Tuesday 12/8 follows Friday's timetable.
            if ((weekday == Calendar.TUESDAY || weekday == Calendar.THURSDAY)
                    && monthDay != 924 && monthDay != 1208
                    && nowMillis < day.getTimeInMillis() + 2 * 60 * 60 * 1000L) {
                return day.getTimeInMillis();
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return -1;
    }
}
