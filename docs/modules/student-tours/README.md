# Student tours

The Java/XML tour overview offers a destination, department resources and an online quiz. The seven-course chooser is available from Explore. Course sources and questions live in app/src/main/assets/campus_content/student_tours_v1.json. Each course includes a Kangrin introduction, a motion-or-tap discovery, three study sections, three quiz questions and feedback. The accelerometer only listens while the learning discovery screen is visible and the character is hidden. The core activities work offline. Existing software and Korean guides are accessible through learning options.

## Entry and data contract

Use `StudentTourActivity.intent(context, departmentName)` for the department overview. Use `destinationIntent` for the campus visit, `resourcesIntent` for the official reading and `learningIntent` for the existing coursework. Each also has an overload without a department that opens a chooser for that action. Software opens the digital information hall campus map view with its published office at 151-104. Korean opens the humanities building campus map view with its published office at 1326. Other departments display published office information, link the university campus plan and offer general map browsing. The destination screens provide public information and do not record a campus arrival.

The catalog validates canonical IDs and course source links. `StudentTourOffice` provides official contact references for the seven departments and links to school-published videos for child studies and the former software division. The resource screen renders course articles, office details and official sources. The Activity handles presentation, while its ViewModel holds route, selected answers and recreation state. Software uses the 2027 AI college and Education is a graduate school.

After confirmation of a Google profile, the first online quiz completion is queued locally and stored under users/{uid}/studentLearningHistory/{tourId}_{contentVersion}. Guests can finish without uploading. Captured ownership prevents a previous account's attempts from being credited after an account switch. My Page shows the first recorded score and offers retry when needed. The learning entry alone opens the recording and restores the supported software draft. The field-visit registry and rewards remain separate.

## Delivery

Astra coordinated integration. Sol implemented Android UI and a second Sol implemented account history. Terra sourced the seven courses and authored real Activity route tests. A restricted AppCompat API was caught by lint and replaced by a public tint setter. Review identified a predictable quiz answer pattern and unclear messaging on repeat completion. The content and result message were corrected.

Run testDebugUnitTest, assembleDebug, lintDebug and assembleDebugAndroidTest with the Android Studio JBR, then run StudentToursSmokeTest. For cloud tests use StudentLearningHistoryEmulatorTest against the dedicated Firebase emulator configuration. Consult the firebase module for the rule test command. Production rules were compared before deployment and read back after deployment. Emulator runs do not establish real Google sign-in or physical campus arrival.

The integrated student routes passed 243 unit tests, 28 Android portrait checks and five enlarged landscape checks. The real Android SDK was exercised against local Auth and Firestore emulators. The configured APK was signature-verified against the Android OAuth client of the live project. Students can validate on different accounts, then restore a first result on a second device using the same account.
