# Student tours

The Java/XML home opens the saved department directly or offers the seven-course chooser. Course sources and questions live in app/src/main/assets/campus_content/student_tours_v1.json. Each course includes a Kangrin introduction, a motion-or-tap discovery, three exploration sections, three questions and feedback. The accelerometer only listens while the discovery screen is visible and the character is hidden. The core activities work offline. Existing software and Korean guides remain available.

## Entry and data contract

Use StudentTourActivity.intent(context, departmentName) for a supported profile or StudentTourActivity.intent(context) for the chooser. The catalog validates the canonical course ID and official source links. The Activity handles presentation, while its ViewModel holds route, selected answers and recreation state. Software uses the 2027 AI college and Education is a graduate school.

After confirmation of a Google profile, first completion is queued locally and stored under users/{uid}/studentLearningHistory/{tourId}_{contentVersion}. Guests can finish without uploading. Captured ownership prevents a previous account's attempts from being credited after an account switch. My Page shows the first recorded score and offers retry when needed. The field-visit registry and rewards remain separate.

## Delivery

Astra coordinated integration. Sol implemented Android UI and a second Sol implemented account history. Terra sourced the seven courses and authored real Activity route tests. A restricted AppCompat API was caught by lint and replaced by a public tint setter. Review identified a predictable quiz answer pattern and unclear messaging on repeat completion. The content and result message were corrected.

Run testDebugUnitTest, assembleDebug, lintDebug and assembleDebugAndroidTest with the Android Studio JBR, then run StudentToursSmokeTest. For cloud tests use StudentLearningHistoryEmulatorTest against the dedicated Firebase emulator configuration. Consult the firebase module for the rule test command. Production rules were compared before deployment and read back after deployment. Emulator runs do not establish real Google sign-in or physical campus arrival.

The integrated student routes passed 243 unit tests, 28 Android portrait checks and five enlarged landscape checks. The real Android SDK was exercised against local Auth and Firestore emulators. The configured APK was signature-verified against the Android OAuth client of the live project. Students can validate on different accounts, then restore a first result on a second device using the same account.
