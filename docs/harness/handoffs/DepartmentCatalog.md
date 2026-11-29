# 2027 department catalog implementation handoff

Branch `department-catalog`, worktree `C:/Users/InsuHam/FirstStep-worktrees/department-catalog`, base/current HEAD `d9738fe0cd24bf9301cf9d8c299dc68d287cf11a` (published home-redesign baseline). No staging, implementation commit, push, merge, account operation or deployment was performed. Management owns Git/publication. The earlier home-redesign worktree was read-only; only its archived official HTML was read.

## Goal and implementation

Implemented the approved 2027 cascading college/department picker on My Page using Java/XML and the existing MDC dependency. Parent and child are exposed, noneditable menus with no IME input. Parent change clears the child draft; unset/unknown parent disables child selection. Catalog loading, empty/error and Retry states preserve current data. Explicit Clear permits the existing optional guest profile to save both fields blank. Every other UI/view-model save requires a valid catalog relation, including before a remote profile save can be dispatched. Owner generation and retained view-model state preserve isolation and configuration behavior.

The bundled catalog contains six undergraduate colleges and **58 listed entries**, in source order **9/12/10/11/8/8**, plus a separate **대학원** group containing the four listed schools. It includes 교직과, non-admissions entries, exact punctuation, and `IT융합통신공학과(AX융합통신공학과)`. It invents no graduate programs, missions, coordinates or new guide content.

Sources: [official directory](https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101012000000&sso=ok), [2027 cross-check page](https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101000000000&sso=ok). The authoritative extraction is the explicit `#sortByDept2027` / `#box4.sl_box2027` menu, not stale narrative or admissions lists. Archived documents from 2026-11-28 and both freshly fetched live documents on 2026-11-29 produced the same ordered groups/labels. Raw live HTML hashes and comparisons are in `catalog-verification.json`.

A readable JSON seed and SQL schema reproduce the versioned packaged SQLite database. An isolated read-only SQLite adapter was chosen for this immutable catalog; it does not change an existing Room/user/mission/progress schema or add dependencies. It copies only to its own generated file, pins the asset/cache SHA256, validates metadata/types/relations/counts/integrity, and publishes a fully synced/verified/closed temporary copy by checked same-directory rename. Bad generated cache is retryable from the packaged asset. Invalid asset publication fails without replacing the existing cache; a nondestructive SQLite corruption handler prevents implicit deletion. Tests use isolated directories and sentinels.

Only the exact legacy pair `컴퓨터소프트웨어특성화대학` + `소프트웨어학과` is displayed as `AIㆍ첨단대학` + `소프트웨어학과`. Raw local/profile records are preserved until explicit Save. Missing/unknown/ambiguous colleges are not inferred from a department. Unrecognized or oversized raw profile departments remain visible for explicit repair; they cannot crash rendering or pass relation validation. Software and Korean keep their existing exact guide bindings; the remaining catalog rows have no new mission mapping. The wider theme, authentication controller, cloud rules and progress stores are unchanged.

## Changed paths and interfaces

```text
app/src/main/java/com/example/firststep/game/content/academic/AcademicCatalog.java (new)
app/src/main/java/com/example/firststep/game/content/academic/AcademicCatalogRepository.java (new)
app/src/main/assets/academic_catalog/seed_2027.json (new)
app/src/main/assets/academic_catalog/schema.sql (new)
app/src/main/assets/academic_catalog/catalog_2027_v1.sqlite (new)
scripts/build_academic_catalog.py (new)
app/src/main/java/com/example/firststep/game/presentation/home/entry/CampusChoice.java
app/src/main/java/com/example/firststep/game/ui/identity/IdentityActivity.java
app/src/main/java/com/example/firststep/game/ui/identity/IdentityViewModel.java
app/src/main/res/layout/game_identity_activity.xml
app/src/main/res/layout/game_academic_dropdown_item.xml (new)
app/src/main/res/values/game_academic_strings.xml (new)
app/src/test/java/com/example/firststep/game/content/academic/AcademicCatalogTest.java (new)
app/src/test/java/com/example/firststep/game/presentation/home/entry/CampusChoiceTest.java
app/src/androidTest/java/com/example/firststep/game/content/academic/AcademicCatalogRepositoryTest.java (new)
app/src/androidTest/java/com/example/firststep/game/ui/identity/AcademicSelectionViewModelTest.java (new)
app/src/androidTest/java/com/example/firststep/game/identity/AcademicPickerRouteTest.java (new)
app/src/androidTest/java/com/example/firststep/game/identity/IdentityFakeSmokeTest.java
app/src/androidTest/java/com/example/firststep/game/identity/IdentityEmulatorSmokeTest.java
docs/modules/department-catalog/README.md (new)
docs/modules/home-redesign/README.md
docs/harness/handoffs/DepartmentCatalog.md (new)
```

Public catalog API: `AcademicCatalog.groups/findGroup/departments/contains`, immutable `Group(label, departments)`, and `AcademicCatalogRepository(Context).load()` (blocking, throws `IOException`). `CampusChoice.canonical()` and `LEGACY_SOFTWARE_COLLEGE` add compatibility without changing constructor persistence semantics. The view model exposes a package-private loader seam for deterministic failure/empty/retry tests. UI pickers keep their existing IDs; no callers receive arbitrary asset paths or identity/progress extras. [Module contract](../../modules/department-catalog/README.md)

## Actual failures, fixes and retests

Management's source review identified a direct-to-final cache copy risk while the repository was in progress. Replaced it before the first build with temporary-file publication, sync, validation and checked rename; corrupt generated cache is reconstructed from the asset. No interrupted-copy experiment was claimed.

Independent review of initial patch `65c5312f6f500e3409f65faabcd427cf4ca5a68059db98188768d0305620a11c` found two P2 defects:

- Rendering constructed bounded `CampusChoice` from an existing server department longer than 120 characters, which could throw before reselection. Rendering now uses safe raw strings; bounds are checked before choice construction/Save. A fake 121-character server-profile regression retains the raw draft, blocks implicit save and requires real menu reselection and matching SERVER confirmation.
- Structurally valid cache label changes could satisfy counts/integrity but authorize unofficial pairs. The frozen asset SHA256 is checked before accepting either cache or temporary publication; the generator checks the pinned constant too. A new test alters an ordinary non-required label and verifies exact asset recovery with no false membership or sentinel change.

Management then supplied an actual initial isolated runtime result: **8/9 passed**, `AcademicPickerRouteTest#catalogCascadeNoKeyboardAndActualGuideRoutes` failed its helper's **90% visibility assertion** at the graduate parent selection after Korean guide return. The supplied log identifies the assertion and execution point, but contains no measured geometry establishing the precise clipping/timing cause. The helper now performs bounded settling and repeated `requestRectangleOnScreen`, retaining 90% and the real Espresso click. Earlier steps in that same failed method are partial evidence, not an overall pass. Implementation did not operate the emulator. Raw evidence remains `.local/harness/DEPARTMENT_CATALOG/management/instrumentation.log`; management owns the rerun.

No Gradle/JVM/lint compilation failure occurred in this run. The initial gate passed; after the two review repairs and helper/regression changes, the gate and test APK were rebuilt successfully. The repaired source review passed with no remaining actionable findings. Runtime repair acceptance remains pending, so the initial failure is not marked resolved by compilation alone.

## Commands, environment and evidence

Windows PowerShell; Android Studio JBR `C:/Program Files/Android/Android Studio/jbr`; SDK `%LOCALAPPDATA%/Android/Sdk`; existing Gradle 9.6.0 / AGP 9.4.1 / MDC 1.14.0. The build has no `app/google-services.json` and is unconfigured. No user device, real account, cloud or production service was operated.

```powershell
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
./scripts/verify.ps1
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
./gradlew.bat assembleDebugAndroidTest --console=plain
python scripts/build_academic_catalog.py --check
python scripts/harness.py check
git diff --check
```

The specialist also ran `build_academic_catalog.py --extract PRIMARY CROSSCHECK` against the archived official HTML in the read-only prior worktree. Root independently fetched both live URLs into this worktree's ignored evidence, extracted both, compared the exact ordered seed, and rebuilt into an ignored alternate path: the SQLite bytes were identical to the packaged asset. Source verification is network-based at development time; runtime picker loading is offline.

Initial `verify.log`: **51 tasks executed**, `testDebugUnitTest assembleDebug lintDebug` PASS. Initial test packaging: **30 executed, 21 up-to-date**. Repaired `verify-repaired.log`: PASS, **15 executed, 36 up-to-date**, including a rerun of the JVM task. Final JUnit XML: **241 tests in 46 classes, 0 failures, 0 errors, 0 skipped**. Final lint: **0 errors/fatal findings, 192 warnings** (unresolved). Repaired `android-test-repaired.log`: PASS, **4 executed, 47 up-to-date**. This is test compilation/packaging, not instrumentation execution. Harness syntax/contracts and whitespace checks passed; syntax does not prove configured model access.

Local evidence directory `.local/harness/DEPARTMENT_CATALOG/v1/` contains original/repaired logs, live HTML, `catalog-verification.json`, `verification-summary.json`, `verification-summary-repaired.json`, reviewed patches/hash manifests, `independent-review.txt`, and final diff/file hashes. JVM XML: `app/build/test-results/testDebugUnitTest/`; lint XML/HTML: `app/build/reports/`. `final-worktree.json` identifies the unstaged implementation without a commit.

Packaged catalog SHA256: `c9f50af693ffc174bd5dfa3dfd0e6aba29163633c49a3e69426bd555f9b29c49`.

Repaired app APK `app/build/outputs/apk/debug/app-debug.apk` SHA256:
`31b491cdcde3bc972445af7fb6963863343e2519f24ca317db3b2ae1f9c1a150`

Repaired test APK `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` SHA256:
`bac87616c8d959808d6ff7c4c6091961e4377049ef77854f20f14a2b402ebd80`

## Test and agent scope

JVM cases cover immutable catalog/exact relation lookup, canonical/legacy guide pairs and bounds. Final compiled new Android suites total **11 cases**: repository four (bundled readonly load, metadata/truncation recovery, structurally valid label tamper recovery, invalid asset/no-publication/retry); view model three (explicit valid canonical save, error/empty/retry, owner namespace/draft reset); picker four (actual dropdown cascade/configuration and guide actions, legacy/unknown preservation, UID switch, oversized server profile repair). The picker guide assertions check the explicit Activity/action; they do not by themselves prove full guide content rendering. Existing guide tests and the retained fake identity smoke's loaded software dataset/target assertion provide the separate planned coverage. Fake/SDK identity tests were adapted to actual menu selection; no real provider input is simulated as a successful live account operation.

Actual agents: `/root/implementation_pm` ran as `gpt-6.1-sol` and reused `/root/implementation_pm/campus_choice_specialist` (`gpt-6.1-terra`, medium) for the catalog, generator, alias and repository tests. `/root/korean_content` ran as `gpt-6.1-terra` for dropdown/identity Android tests and the bounded helper/oversized regression. Root owned UI/view model, deterministic loader tests, builds, source comparisons and handoff. Independent `/root/h07_exact_review_pm` ran as `gpt-6.1-sol`, high; it verified all **19** repaired source/test/generator file hashes and reported PASS/no remaining actionable source findings on repaired patch SHA256 **`345c55521ea08bf3d1df0b21e23140ceb6016c9d50125ac5c39e3de488163048`**. It was read-only source review, not a build/device pass.

## Remaining limitations and next bounded step

At the original handoff, the repaired catalog runtime run was pending. The subsequent follow-up below records the 11 catalog cases passing and the remaining fake-navigation regression. Full combined acceptance and broader portrait/enlarged-landscape, actual IME/accessibility, real-device, configured Google profile-save and process-kill/disk-failure demonstrations remain unclaimed. The broader design remains deferred. Management retains Git/publication ownership; no implementation commit exists.

## Follow-up: focused Activity/root regression synchronization

Management subsequently executed the repaired APKs on its isolated QA device. The combined run in `management/instrumentation-repaired.log` completed **17/18**: all **11 catalog route/repository/view-model cases passed**, but the existing `IdentityFakeSmokeTest#guestChoiceRoutesToGuideAndTabsReturn` intermittently failed after programmatic `GuideActivity.finish()`. An earlier independent run of the seven fake identity cases passed (`management/identity-regression.log`), while the isolated repeat (`management/map-rerun.log`) failed before the Map click: Espresso selected an **INVISIBLE, unfocused GuideActivity DecorView**, which did not contain the Home Map tab. Thus the combined suite remained failed despite the catalog cases passing.

The follow-up changes only `IdentityFakeSmokeTest.java` plus this scoped documentation/evidence. A bounded helper now examines lifecycle state on the main thread and requires the expected live/nonfinishing `RESUMED` Activity, a shown DecorView with window focus, and the expected visible screen. It waits for the focused returned IdentityActivity before Map, then for focused Map/Identity targets across the tab and recreation transitions. Espresso clicks and visibility checks are scoped to the verified Activity's exact DecorView. The Guide monitor identity, loaded software dataset/target, original 90% reveal condition, actual clicks and display assertions remain. No product delay, forced focus, routing change, skip or weaker assertion was introduced.

`./gradlew.bat assembleDebugAndroidTest --console=plain` passed on Studio JBR: **4 tasks executed, 47 up-to-date**. This compiled/packaged the follow-up; it did not execute the test. Product code/APK is unchanged. The previous full 241-test/lint result belongs to the preceding checkpoint and was not rerun for this test-only synchronization. `git diff --check` passed. Independent `/root/h07_exact_review_pm` (`gpt-6.1-sol`, high) verified incremental patch SHA256 **`b7676b6a3d001fe0d4e3df3efb41e2766c49538f9027065227e7f9235e269786`** and test source SHA256 **`f2b8ea78806ee6d7f02424377484b3cc54f70607138c1f1e5437cc059798be82`**, reporting no actionable findings in read-only source review.

Latest evidence: `.local/harness/DEPARTMENT_CATALOG/focus-repair/` contains the pre-fix test, incremental `repair.patch`, `repair-hashes.json`, compile log, `verification-summary.json`, independent review and final worktree patch/hash manifest. The unchanged app APK SHA256 is `31b491cdcde3bc972445af7fb6963863343e2519f24ca317db3b2ae1f9c1a150`; the **new test APK SHA256 is `a13fc11a9ce562aef363b21cdb0b6444b613f21920836dc9ef828ba4e7d873dd`**. The earlier test APK hash above is historical. Management owns the pending focused regression rerun and combined acceptance; implementation did not operate the QA device. Branch/HEAD remain unchanged, with no staging/commit/push/merge.

## Follow-up: focused picker guide return and My Page boundary

Management's next 18-case run with the focus-repair test APK passed `IdentityFakeSmokeTest`, including its Map case, but again finished **17/18** because `AcademicPickerRouteTest#catalogCascadeNoKeyboardAndActualGuideRoutes` hit its 90% reveal assertion between the software guide return and Korean pair selection. `management/instrumentation-focus.log` preserves this run. The prior 11 catalog passes therefore remain a successful earlier run, not proof that the intermittent route case was resolved.

Only `AcademicPickerRouteTest.java` changed in this bounded repair. Its identity interactions/assertions now await the actual live, focused, `RESUMED` IdentityActivity and bind Espresso to that exact DecorView. The guide route awaits its focused monitored GuideActivity, retains the exact instance/action assertions, always finishes it in `finally`, and then awaits the returned dashboard. After the real My Page click, it waits for the shown My Page before returning or opening another dropdown. Popup selection remains a real `onData` click; both sides of popup dismissal require focused My Page. The existing 90% reveal and all counts, state, legacy preservation and save assertions remain. Product code and timing were not changed.

The test APK compiled/packaged successfully with Studio JBR: **4 executed, 47 up-to-date**. JVM/lint were not rerun for this test-only change; their preceding results remain separately recorded. Independent Sol/high reviewer `/root/h07_exact_review_pm` matched incremental patch SHA256 **`03d8325886a7eba0df76d2d7157dd6718373dd292f6eead3884ede5f1595b2a1`** and source SHA256 **`abbce027091cbd4b153f1ecffb40aa614abeb8321e2bbfb2d9d6c76451175514`**, reporting no actionable findings. This was source review, not runtime acceptance.

Newest evidence: `.local/harness/DEPARTMENT_CATALOG/picker-focus-repair/` (pre-fix test, incremental patch, compile log, `verification-summary.json`, independent review and final worktree hashes). App APK remains `31b491cdcde3bc972445af7fb6963863343e2519f24ca317db3b2ae1f9c1a150`. **Use test APK SHA256 `a80767d784107746c7b205c3fd68c4fb418538449ded8c931fb2b52d18392fc4` for the next targeted/combined run**. Previous test hashes are historical. Management owns execution/publication; implementation operated no QA device and performed no Git mutation.

### Management verification on 2026-11-29

The final app and test APKs were installed on a fresh isolated Android 35 AVD. With emulator window, transition and animator scales set to 0 for instrumentation, all **18** selected repository, view model, picker and fake-identity route tests passed. They exercised all seven picker groups, legacy and oversized profile handling, cache recovery, both implemented guide routes, and Home/Map/My Page return. The earlier default-animation run passed 16/18 and intermittently missed taps during guide return. Default-animation instrumentation is not a completed pass. Actual Google sign-in, physical devices, TalkBack and enlarged landscape are outside this run.

The final combined Gradle check passed `testDebugUnitTest assembleDebug lintDebug assembleDebugAndroidTest` with 4 tasks executed and 77 up-to-date. Unit results were 241 tests with zero failures, errors or skips. Lint reported zero errors and 192 warnings. Both official directory snapshots matched the seeded labels and order. Exact logs and installed APK hashes are preserved in `.local/harness/DEPARTMENT_CATALOG/management/`.

Journal update: pending management review.
