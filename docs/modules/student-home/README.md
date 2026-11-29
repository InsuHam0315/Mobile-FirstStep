# Student home

Google and Kakao use a 15-minute inactivity lease tied to the Android task holding the sign-in. Foreground input extends the deadline; resuming an existing task checks it. Removing that task invalidates its authorization, including on the next launch. A new installation of this session policy asks existing users to sign in once. Signing out preserves the Firebase account, saved profile and previously synced learning history.

On a fresh department tour, `StudentTourActivity` renders the selected department's summary and all published introductory sections from the packaged student tour catalog. The primary action starts the interactive tour. Its overflow menu provides character activities, source links, other departments and close. Existing software drafts continue at their saved step.

The signed-in shell is implemented in `IdentityActivity`, with a shared navigation layout in `game_main_navigation.xml`. Home shows the selected department and reads device favorites from the existing `AccountHomeController`. An unselected profile can open My to choose a department. Once selected, that action is available through My.

Map opens through `RouteMapActivity.mainBrowseIntent(context)` without a department or a tour. The map can return to Explore through `IdentityActivity.exploreTabIntent(context)`. The Explore tab opens all available tours or enters the selected department through `StudentTourActivity.intent(context, department)`. Signing out returns to the login screen.

Software-specific visitor information opens via `SoftwareOfficeActivity.createIntent(context)`. The directory shortcut uses `FacilityDirectoryActivity.favoritesIntent(context)` and restores its filter across recreation. Home and Explore use the same course entry so that opening it from either place follows the same continuation rules. Device drafts do not establish a campus visit. The existing gated field episode still requires a surveyed entrance and arrival radius.
