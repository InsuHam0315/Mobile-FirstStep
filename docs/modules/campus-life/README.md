# Campus life

The signed-in launcher in `IdentityActivity` shows a common university header, a building and room search, and shortcuts to three school-maintained services. Selecting a department changes the secondary section. The official dining board, shuttle timetable and academic calendar open in the in-app university web viewer. Home shows the published student lunch menu and the nearest undergraduate calendar event. The public-data cache retains each successful summary with its Seoul date and refresh time. An offline same-date result is marked as cached after 30 minutes. Previous-day summaries are discarded by the reader.

`RouteMapActivity.buildingSearchIntent(context)` opens the search field inside the main map tab. All, Library and Dining filters combine with text search and survive recreation. Use `StudentTourActivity.destinationIntent(context, department)` for a visit. Software opens the entrance check at Digital Information Hall. Korean opens a browsing map for the humanities office. The other five display official office information with separate school plan and campus map actions. Selecting a building in the search results opens a place card. The map's location control reads the student's position when the student grants permission.

`StudentTourActivity.intent(context, department)` opens a department introduction. `resourcesIntent` displays the department's material and referenced sources. `learningIntent` starts the online course or restores the student's software learning draft. The learning entry can record the first online score for a confirmed owner. The [software field tour](../software-field-tour/README.md) captures a separate recording session for the first office visit. Reading office information, watching videos and browsing the campus plan leave both records unchanged.

The baseline is `student-home@4ea94b0`. Implementation ownership was split between public_home, destination_map and tour_field. Integration checked the launcher shortcuts, updated normal navigation tests and refined the school services and search controls. See the branch journal and task manifest for verification.

My Page opens with the student profile and visit and experience records. Tapping the profile opens the editor. Building search and the university virtual tour remain available from the map, which credits its tile provider once on the map.

## Verification on 2026-11-29

The configured app at `149048e` was built with the Android Studio JBR and the existing Firebase Android configuration. The debug certificate matched the configured Android OAuth client. The final combined unit/build/lint/test-APK invocation executed 24 Gradle tasks and reused 57. The unit XML reports cover 251 tests with zero failures, errors or skips. Lint reported zero errors and 214 warnings. An Android 24 compatibility issue in shortcut spacing was corrected during verification.

The integrated portrait regression suite passed 20 cases on QA emulator 5590 with synthetic accounts. It exercised direct building search, navigation, school service intents, seven department entries, Korean guide restoration, and independent learning and visit actions. A dropdown focus failure in the dining filter was reproduced and fixed by exposing the three choices directly. The final configured APK and test APK were installed again. Five portrait and five landscape cases passed, including map and university-service routing. These runs overlap and are not a count of unique scenarios. The preview emulator 5586 received the APK as an update. No real student account or campus arrival was verified by these tests.

APK SHA-256: `B5AADD729EAA6D20E6557D4F446F78A22C5E86D66DA1EC90244334E060AD958F`.


## Home bulletin summaries

`CampusBulletin.fetch(kind, date)` parses the rendered public university dining board and academic calendar. Lunch uses the student à-la-carte column for the requested date, within the dated weekly table; the academic year begins in March. An ongoing event takes precedence over a future event. The two cards link to the existing `CampusWebActivity` detail routes. An unpublished date and a connection/table-format error produce distinct Korean messages.

`CampusBulletinView` starts independent, bounded HTTP requests when Home is visible and refreshes across the Seoul midnight boundary. Data is public and shared on the device, independently of account records. Only Kunsan's published menu and undergraduate academic dates are shown. Shuttle remains a separate embedded official-page entry.

Parser tests cover two meal services, empty dates, stale source years, changed tables and an academic year crossing December to January. Both live parsers returned a dated result for 2026-11-30 from the production school pages.
The shuttle board links to university-hosted PDF timetables. These open in a private in-app PDF viewer with paging and pinch zoom. Other file downloads remain outside this route.
