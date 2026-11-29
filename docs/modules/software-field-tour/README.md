# Software department field tour

The Explore tab and software department overview call `StudentTourActivity.destinationIntent(context, "소프트웨어학과")`. A normal building search or office shortcut only opens the map. The official campus map button opens the university's interactive campus tour.

## Route and ownership

- **Map and GPS.** `RouteMapActivity.softwareFieldVisitIntent(context)` selects the glass-door entrance of Digital Information Hall. `LocationController.startGps()` requests GPS while the activity is in the foreground. `SoftwareFieldEntrance.REGION` uses the A51 observation (35.945430, 126.682754, indicated accuracy 6 m). The office is room 151-104. The provisional operating radius is 25 m. The sum of distance and horizontal uncertainty must fit inside this radius. Fixes must have accuracy of 15 m or better, be at most 10 seconds old, and come from a non-mock physical device.
- **Discovery.** The map opens the internal `SoftwareFieldDiscoveryActivity` once and finishes. CameraX must produce a preview before the character can be found. A tap or a double shake continues. A denied/unavailable camera offers an explicit camera-free discovery. Pause releases the camera and motion listener.
- **Introduction and quiz.** Discovery opens `StudentTourActivity.fieldIntroductionIntent(context)`. Students read the software introduction, answer three questions and see their score. Screen recreation preserves current answers. The online learning draft stays separate. Completed quizzes use the existing signed-in learning history; there is no new field reward or location/photo upload.
- **Validation.** See `softwareFieldTour` in [the validation log](../../harness/tasks.json). The device tests distinguish a synthetic entrance fix from a live physical measurement. A student must repeat the walk from the neighboring road to the entrance on the A51 to validate the operating radius, real camera and motion behavior.
