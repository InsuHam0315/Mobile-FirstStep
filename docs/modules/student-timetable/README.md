# Student timetable and self-guided campus visits

The home dashboard offers opt-in registration for one verified offering in the 2026 autumn term. Students can search by course name, room or code. The next/current class uses Korea time. Explore offers two common facilities (Central Library and First Student Center), the registered classroom, and the existing department tours.

## Sources and boundaries

- The [2026-2 university registration notice and timetable attachment](https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000009&dataSid=1384672&menuCd=DOM_000000105001002000) lists offering 117655, AI기반모바일프로그래밍, Tuesday and Thursday periods 3–4 in Digital Information Hall 102. The supplied clock times are 11:00–13:00. The building number is 151.
- The semester calendar excludes the Chuseok class on September 24 and the Friday makeup on Tuesday December 8. The Thursday makeup on December 10 is included. Exam appointments have not been imported.
- Registration and checklists use app-private preferences scoped by signed-in user on this installation. Checking a destination is a reversible student action. Opening the map awards no visit or game progress. Firebase office visit history is a separate feature. No timetable authentication, crawling of personal schedules, attendance tracking, or new field geofence is involved.

## Integration

- MobileCourse.nextStart(epochMillis) returns a meeting start in epoch milliseconds, including an ongoing meeting, or -1 when the term's teaching is over.
- StudentTimetable(context, uid) owns the local enrollment and destination check flags.
- StudentCoursePanel in game/ui/identity binds the home and explore views; IdentityActivity supplies the current UID and cancels callbacks on pause. Map destinations use RouteMapActivity.mobileProgrammingRoomIntent(context) and RouteMapActivity.buildingIntent(context, buildingId).
- Course ownership is separate from the map catalog and the home university feeds. The course catalog has one offering; other offerings and future semesters require verified source data.
- JVM MobileCourseTest passed both term-boundary and weekly-schedule tests. IdentityFakeSmokeTest.timetableRegistrationRoomCheckAndRemovalAreOwnerScoped covers registration, recreation, room self-check and removal in an Android test; execution depends on the integrated map and emulator build.
