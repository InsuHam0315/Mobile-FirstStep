# Campus glass unified presentation handoff

## Management acceptance

The exact unconfigured repair APKs recorded below passed 19/19 portrait checks and 4/4 landscape Reskin checks at system font scale 1.3 on the isolated `FirstStep_Catalog_QA` emulator. Evidence is in `.local/harness/CAMPUS_GLASS/management/unified-final.log`, `unified-final-hashes.json` and `unified-landscape.log`. Both previous 90%-visibility failures passed with real clicks and the original percentage threshold. Management inspected the rendered software guide, demo, camera-off discovery, map and My Page. The guide artwork is visible between its individual glass controls.

A separately configured APK built successfully and was installed as an update on `Pixel_10_Pro`. The FirstStep launcher Activity reached the foreground with existing app data retained. No real Google sign-in, campus arrival or physical device test was performed during this acceptance. No push or main integration was requested.


## Latest bounded repair after independent portrait runtime

This section supersedes the prior unified candidate artifacts and runtime-pending status below. Worktree/branch/HEAD and unstaged status are unchanged. Only four app paths changed since the previously reviewed unified candidate:

- `app/src/androidTest/java/com/example/firststep/game/reskin/ReskinVisualSmokeTest.java`
- `app/src/main/java/com/example/firststep/game/ui/visual/ArtworkGlassLayout.java`
- `app/src/main/java/com/example/firststep/game/ui/guide/GuideActivity.java`
- `app/src/main/res/layout/game_guide_activity.xml`

Management executed the prior exact APK pair on isolated emulator-5590: **17 of 19 checks passed; two failed**. Evidence: `.local/harness/CAMPUS_GLASS/management/unified-portrait.log` and `unified-portrait-hashes.json` (the APK hashes match the prior unified artifacts below). AcademicPicker, IdentityFake and Korean-guide suites passed. Reskin failed its unchanged 90% visibility assertion at `campusHomeReachesBundledGuideNarrationAndTransientPractice` line155 (`game_campus_home_back` after returning from Guide) and `isolatedLocalDemoReachesDisclosureAndDiscoveryWithoutCompleting` line203 (`game_discovery_hold` after heading/camera fallback). These failures are not skipped or counted as passes. The earlier Home-only management run was 15/15 (`management/runtime.log`), a different candidate/scope.

Source diagnosis found both controls in ordinary full-height ScrollViews with wrap-content vertical children and no fixed overlay structurally blocking them. The one-shot reveal could run during Activity return or GONE/VISIBLE relayout, and native rectangle reveal does not explicitly center within the padded viewport. The prior runtime log contains no target geometry, so a timing/padded-viewport cause is an **inference, not a confirmed runtime root cause**. No product layout clipping was proven, and no product timing delay was introduced.

The test now waits for a live, visible, focused Activity before treating it as ready. Reveal permits at most 20 frame/layout-aware attempts, centers vertical or horizontal scrolling ancestors within their padded viewport, and then requires the original 90% visibility. Original real Espresso clicks, 48dp touch and no-ellipsis assertions remain. Failure output now includes target size, visible rectangle and focus. No target permission is changed, no check is skipped, and fixture state is not bypassed.

Management also rejected the actual GUIDE screenshot's full-width outer glass box. `ArtworkGlassLayout.setSurfaceVisible(boolean)` now controls only decorative onDraw content. GUIDE introduction disables its outer surface and enables a noninteractive artwork scrim; individual hero/accordion surfaces remain. Practice/result/loading/error retain the dark contrast surface. No child, layout/input handling, existing control ID, state or route changed. One decorative scrim ID was added; all existing IDs remain.

Repair build using the same Android Studio JBR and SDK environment: `scripts/verify.ps1` **PASS**, 51 tasks: **23 executed, 28 up-to-date**; **241 JVM tests in 46 classes, zero failures/errors/skips**; app assembly PASS; lint **zero errors/fatal issues, 192 warnings**. `assembleDebugAndroidTest` **PASS**, 51 tasks: **4 executed, 47 up-to-date**. All XML parses and existing ID preservation checks passed. The test APK was compiled, not executed by this implementation chat.

Current exact app APK `app/build/outputs/apk/debug/app-debug.apk` SHA256:
`b52dace4634e523bd4000832cfddf2d8cc0ff7918137fa638affc2c4fb120f9a`

Current exact test APK `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` SHA256:
`9bba57d0bf08c5e6aade4b1be526991edacffe66f0b8214b0125e18f6b9b6396`

Repair evidence: `.local/harness/CAMPUS_GLASS/reachability-repair/verify.log`, `android-test-compile.log`, `verification-summary.json`, `static-contract.json`, `review.patch`, `review-manifest.json`, `independent-review.txt`, `final-worktree.json` and `artifacts/` copies of the exact APKs, lint XML and JUnit results. Exact 60-app-file patch SHA256: `96df57184bf796f8146db6020485ebfe150811cc49878b848f9dcd52c39e751a`.

Independent read-only `gpt-6.1-sol` reviewer `/root/h07_exact_review_pm` matched all 60 file hashes and the four-file delta: PASS, no actionable source findings. The reused Sol PM diagnosed reachability read-only and coordinated the same actual `gpt-6.1-terra` leaf for the two Guide files; root owns the test/helper API. No additional configured-but-unrun agent is claimed.

**Implementation handoff before management rerun.** This chat performed no device, account, permission, installation or screenshot operation. Management should rerun the same 19-case portrait set and enlarged-landscape Reskin on prepared isolated devices, preserving 90% visibility and actual clicks. Inspect the actual Guide intro/quiz/result composition as well. The prior 17/19 failure remains the latest runtime result until that rerun; no success demonstration is inferred from compilation or source review. No stage, commit, push, merge or publication occurred.

## Scope, isolation and status

Worktree: `C:/Users/InsuHam/FirstStep-worktrees/campus-glass`; branch: `campus-glass`; base/current HEAD: `9707c9a0a9b6c88704ac060de4a55db00c65fbfb`. All existing Home changes were retained and expanded through Map/My Page to every reachable FirstStep-owned screen family requested by management. **Unstaged/uncommitted implementation; no implementation commit exists yet.** No stage, push, merge, account/service/cloud operation, device/emulator operation or other-worktree edit occurred. Management owns rendered verification and final Git publication.

The goal is a coordinated KSNU glass visual system with room for existing artwork, readable individually actionable controls, real map/camera visibility and the same behavior. Java/XML Android Views and existing MDC are retained. No dependency, manifest, database/schema, catalog/source packet, business rule, credential, permission handling or state gate changed.

Official [KSNU color reference](https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000102009002002&sso=ok), checked2026-11-29: R39/G52/B139 → Blue`#27348B`; R234/G164/B0 → Orange`#EAA400`. Existing artwork/character media are reused; launcher vector geometry is unchanged. Google explicit style/color/font/icon is unchanged. Saved user/demo media and OSM tiles were not recolored.

## Implemented screen coverage

| Screen/component family | Applied presentation and preserved boundaries |
| --- | --- |
| Launcher, entry, Home, shared navigation | Existing icon geometry recolored; existing artwork retained; cream dashboard/entry panels removed; separate glass context/actions; strong blue department CTA; three tabs remain 홈 · 지도 · 마이페이지. Google icon/font/explicit brand colors remain unchanged. |
| My Page | Separate readable glass status/notes; dark outlined name/student fields and MDC exposed dropdowns; stateful focus/disabled colors. Existing noneditable cascading choices, owner/recreation state, Save/Edit/Clear/Retry/Logout and Google behavior remain in their binders. |
| Geographic Map | Real canvas prioritized. Portrait uses a separately scrollable 68dp status area and horizontal command tray; landscape uses canvas plus a 240dp scrollable side rail. All eight controls and fixed source link retained. Canvas missing-tile background/grid and verified marker colors align; tile bitmaps, pin positions, attribution band and hit-test calculations are untouched. |
| Campus entry, directory, software demo Home, legacy GameHome | Stationary artwork with separate small glass surfaces where available; shared cards/buttons, readable directory labels and search hint. Existing actual-guide routes, unverified/source status and demo separation unchanged. |
| Software/Korean guides and accordion/source/quiz/result | Visible tagged artwork and rounded frosted panel; orange foreground accents, dark glass section/option surfaces. Hero text wraps for larger fonts. Source buttons, disclosures, back/previous/exit, grade/result state and transient practice behavior preserved. |
| Kangrin narration | Dark glass caption bubble/tail, consistent actions and readable provenance/status; existing art, manual/speech modes, fictional/no-reward/unverified disclosure and skip/finish routing retained. |
| Intro booklet, quiz, result | Shared dark glass cards, rounded blue actions, subdued alternate options and bright result accent; page, previous/next, tabs, submit, return and replay wiring retained. |
| Discovery, software demo discovery | Shared navy/white chips, stage cards, methods, progress/fallback controls and overlays; camera center has no artwork backdrop. Existing arrival/detection/hold/retry/camera-denied states and simulated-input disclosures remain unchanged. |
| Authored episode closed and injected/enabled states | Existing authored layouts and generated controls consume shared dark surface/text/card/button tokens. No production registration or availability gate changed; no new authored route was enabled or claimed executed. |
| Integration entry and minimal preview | Tagged stationary artwork and individual glass control/status surfaces; fake/simulated/development copy and dependencies unchanged. |
| Legacy Main/Auth/Mission/Ending/device lab/camera check/AR/schematic map | Ui palette/card/button helper and legacy XML moved from cream/rust/dark ink to navy/white/blue/orange. Compass and schematic colors align; geometry, photo files, permission/device handling and data remain untouched. |
| Shared day/night theme, dialogs, loading/error/disabled states | Both theme qualifiers now agree; dark surface/light foreground, rounded dialog shape and bright dialog action accent. Existing message text and state transitions unchanged; system permission/Google-owned UI retains platform/provider control. |

## Interfaces and rationale

`ArtworkGlassLayout(Context)`, `(Context, AttributeSet)`, `(Context, AttributeSet, int)` remains LinearLayout-compatible for existing Activity casts. It draws only a rounded static-art background and light border. Visible identity host or tagged `campus_artwork_backdrop` provides actual centerCrop sampling coordinates; absent/hidden art and decode failure/pending use dark fallback. It does not render fake campus artwork behind live camera or map content. One asynchronous application-Resources decode/sample8/radius3 CPU blur cache, weak completion listeners and attach/scroll/detach cleanup avoid a retained Activity or new library. Children/ripples/labels remain sharp. API24 uses the same renderer; padding/margins use compatible start/end/top/bottom attributes.

Shared tokens, state selectors and day/night themes make the palette consistent in unchanged guide/authored/dynamic views. Legacy `Ui` uses matched foreground/card/button colors; bright text accents are separated from blue filled actions. Profile inputs retain MDC noneditable dropdowns and existing input types. Map rail/tray changes are layout-only; all map geometry/data/source attribution calculations and actual listeners remain. Existing inset calculations are unchanged; status/navigation icon appearance is light on navy.

Only test source change: `ReskinVisualSmokeTest.reveal` uses native `requestRectangleOnScreen` when a control is below90%visibility, allowing horizontal command-tray scrolling as well as vertical parents. It still asserts90%visibility and retains actual clicks,48dp touch and no-ellipsis checks. This helper was compiled, not demonstrated running.

## Exact changed app paths

```text
app/src/androidTest/java/com/example/firststep/game/reskin/ReskinVisualSmokeTest.java
app/src/main/java/com/example/firststep/AuthActivity.java
app/src/main/java/com/example/firststep/CompassDialView.java
app/src/main/java/com/example/firststep/FacilityDirectoryActivity.java
app/src/main/java/com/example/firststep/MainActivity.java
app/src/main/java/com/example/firststep/RouteMapActivity.java
app/src/main/java/com/example/firststep/Ui.java
app/src/main/java/com/example/firststep/game/ui/guide/GuideActivity.java
app/src/main/java/com/example/firststep/game/ui/identity/IdentityActivity.java
app/src/main/java/com/example/firststep/map/CampusMapView.java
app/src/main/res/color/game_main_nav_background.xml
app/src/main/res/color/game_main_nav_text.xml
app/src/main/res/drawable/game_guide_translucent_panel.xml
app/src/main/res/drawable/game_reskin_hero_scrim.xml
app/src/main/res/drawable/game_welcome_scrim.xml
app/src/main/res/drawable/ic_launcher_background.xml
app/src/main/res/drawable/ic_launcher_foreground.xml
app/src/main/res/layout-land/activity_geographic_map.xml
app/src/main/res/layout/activity_ar_discovery.xml
app/src/main/res/layout/activity_geographic_map.xml
app/src/main/res/layout/activity_main.xml
app/src/main/res/layout/activity_mission.xml
app/src/main/res/layout/activity_route_map.xml
app/src/main/res/layout/game_campus_home_activity.xml
app/src/main/res/layout/game_discovery.xml
app/src/main/res/layout/game_guide_activity.xml
app/src/main/res/layout/game_guide_hero.xml
app/src/main/res/layout/game_home_activity.xml
app/src/main/res/layout/game_identity_activity.xml
app/src/main/res/layout/game_integration_entry.xml
app/src/main/res/layout/game_intro_booklet.xml
app/src/main/res/layout/game_main_dashboard.xml
app/src/main/res/layout/game_main_navigation.xml
app/src/main/res/layout/game_narration_activity.xml
app/src/main/res/layout/game_preview.xml
app/src/main/res/layout/game_software_demo_home.xml
app/src/main/res/layout/game_software_discovery.xml
app/src/main/res/layout/game_tour_quiz.xml
app/src/main/res/layout/game_tour_result.xml
app/src/main/res/values-night/themes.xml
app/src/main/res/values/game_discovery_tokens.xml
app/src/main/res/values/game_main_theme.xml
app/src/main/res/values/game_reskin_tokens.xml
app/src/main/res/values/game_tokens.xml
app/src/main/res/values/game_welcome.xml
app/src/main/res/values/themes.xml
app/src/main/java/com/example/firststep/game/ui/visual/ArtworkGlassLayout.java
app/src/main/res/color/game_campus_field_fill.xml
app/src/main/res/color/game_campus_field_hint.xml
app/src/main/res/color/game_campus_field_stroke.xml
app/src/main/res/color/game_campus_field_text.xml
app/src/main/res/color/game_glass_control_text.xml
app/src/main/res/color/game_glass_primary_background.xml
app/src/main/res/color/game_glass_quiet_background.xml
app/src/main/res/color/game_main_nav_icon.xml
app/src/main/res/drawable/game_campus_glass_scrim.xml
app/src/main/res/drawable/game_campus_input_background.xml
app/src/main/res/values/game_campus_glass.xml
app/src/main/res/values/game_campus_map.xml
app/src/main/res/values/game_campus_profile.xml
```

Documentation: `docs/modules/campus-glass/README.md` and this handoff. Shared project rules/tasks/role profiles/Notion are untouched. The patch manifest includes60app files and exact per-file SHA256s. Some screen families are covered through shared tokens rather than a direct layout edit; the table explicitly distinguishes this.

## Actual verification, failures, repairs and retest

Environment: Windows PowerShell, Android Studio JBR`C:/Program Files/Android/Android Studio/jbr`, Android SDK`C:/Users/InsuHam/AppData/Local/Android/Sdk`; existing Gradle9.6.0 / AGP9.4.1 / MDC1.14.0. `app/google-services.json` is absent; final APKs are unconfigured builds. No real account was used.

```powershell
$env:ANDROID_HOME = 'C:/Users/InsuHam/AppData/Local/Android/Sdk'
./scripts/verify.ps1
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
./gradlew.bat assembleDebugAndroidTest --console=plain
python scripts/harness.py check
git diff --check
```

1. Initial unified gate could not resolve the SDK because ANDROID_HOME was absent in the new shell. No app cause is claimed. After checking the installed SDK, set the environment for the command; preserved `verify-sdk-missing.log`.
2. Next gate built app/unit tests but lint failed with one NewApi error: new map style `android:paddingHorizontal` requiresAPI26, minSDK24. Replaced it with start/end; normalized equivalent horizontal/vertical padding/margins in changed layouts into compatible directional attributes without overriding existing explicit sides. Preserved `verify-lint-api26.log`; no baseline/suppression was added.
3. Final `scripts/verify.ps1`: **PASS**,51actionable tasks:22executed,29up-to-date. `testDebugUnitTest` executed. JUnit XML: **241tests/46classes,0failures,0errors,0skips**. `assembleDebug` passed. Lint **0errors/0fatal/192warnings**; existing warnings remain unresolved.
4. `assembleDebugAndroidTest`: **PASS**,51tasks:4executed,47up-to-date. This compiles/packages instrumentation; it does not run or pass device checks. Existing gradle NO-SOURCE/SKIPPED preparation tasks are not counted as test passes.
5. Static all-source XML parse and changed existing-layout exact ID-set comparison: **PASS**, no added/removed IDs. Harness check: **PASS**11tasks/5TOMLprofiles/dependency/path contracts; it does not prove native role loading or model access. `git diff --check`: **PASS**; staging remains empty.
6. The first local static-comparison helper used the Windows default cp949 codec for `git show` and failed reading Korean XML. Changed the read-only helper to parse Git bytes directly; exact ID comparison passed. Earlier v1 Google-byte comparison had a line-ending false positive, corrected with normalized text; Google styles were not edited. One local edit helper asserted a nonexistent literal14dp radius; the drawable already referenced the shared dimension, so the completed dimension update supplies28dp without a duplicate edit.
7. Final audit also corrected the night-only old theme and missing-tile map canvas color before the final gate. No rendered root cause or successful visual experiment is inferred from these source findings.

Historical v1 Home-only gate/review remains under `.local/harness/CAMPUS_GLASS/v1/` (241JVM,0lint errors/193warnings). It is superseded by the final unified source/artifacts below. Initial conservative surface-only contrast calculation (navy composited over purewhite) gave white≈7.60:1, muted≈6.14:1; blue/white≈10.77:1. These calculations are not a full rendered contrast, layout or accessibility pass.

## Prior unified candidate artifacts and exact source review (superseded above)

Ignored evidence root: `.local/harness/CAMPUS_GLASS/unified/`.
- `verify-sdk-missing.log`, `verify-lint-api26.log`, final `verify.log`, `android-test-compile.log`.
- `verification-summary.json`, `static-contract.json`, `review-final.patch`, `review-final-manifest.json`, `independent-review.txt`, final working-tree manifest.
- JUnit XML: `app/build/test-results/testDebugUnitTest/`; lint XML/HTML: `app/build/reports/lint-results-debug.*`.

Final app APK: `app/build/outputs/apk/debug/app-debug.apk`
SHA256: `7cba0c03c6ea7ed96b9330565dba81d1a95a20ee941558fc009e96031a990e35`

Final test APK: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`
SHA256: `b1fb298fc5e32041e896bcb30f91fe509d92289d5243ab8614557a0dc6947cc8`

Final60app-file review patch SHA256: `78bce0f7e1708baf6c6b8d913f50c7fdeba1d9ad3cb6824508307728b325bafc`. Patch bytes contain the tracked full-index diff plus labeled untracked new-file bytes; per-file hashes are the authoritative exact-source manifest, and the patch is review evidence rather than a directly applyable Git patch.

Actual agents: `/root/implementation_pm` ran as`gpt-6.1-sol`; reused specialist `/root/implementation_pm/campus_choice_specialist` ran as`gpt-6.1-terra` medium for the glass helper/Map and guide-family appearance. `/root/korean_content` ran as`gpt-6.1-terra` for disjoint campus/demo/discovery/integration/preview layouts, visual-test scroll helper and read-only legacy color audit. Root owned common theme/tokens, profile, remaining legacy appearance, integration, evidence and build. Independent `/root/h07_exact_review_pm` ran as`gpt-6.1-sol` high for exact-source review. No Luna or merely configured role is claimed to have executed. Review final acknowledgement is recorded in `independent-review.txt`.

## Remaining limitations and next bounded step

No instrumentation, emulator run, screenshot, physical device, real login/profile/account operation or campus/field check was performed. Source review and automated JVM/build/lint do not demonstrate rendered behavior. Management should use the exact APKs to inspect portrait and enlarged landscape, startup/Home and all3tabs; keyboard/insets and dropdown popups; actual software/Korean routes and return/recreation; guide source/accordion, narration/manual/speech-preview and practice/result; demo booklet/back/quiz; discovery camera-granted/denied/fallback and simulated-arrival states; authored closed/injected UI; dialogs/loading/error/disabled states; map source link, full Canvas credit and touch-region regressions. Run only prepared isolated fake/device scenarios, preserving protected user devices/accounts and actual production gates. Relevant compiled suites include ReskinVisualSmokeTest, IdentityFakeSmokeTest, AcademicPickerRouteTest, GuideSmokeTest, KoreanGuideRouteTest, NarrationLifecycleTest, SoftwareBookletNavigationTest, DiscoverySmokeTest, AuthoredEpisodeRouteTest, MapAttributionTest, MapTouchRegionsTest and FacilityMapBridgeTest. None were executed here.

API24–30, low-memory/failed-decode fallback, TalkBack, largefont clipping, backdrop sampling/performance, camera/map readability and themed-dialog geometry remain unexecuted.192lint warnings remain. A configured Google APK and installation/preview are management responsibilities; no new version was launched on a device by this implementation run. After independent visual/runtime checks and any bounded repair, management owns one final commit. No other feature or department rollout began.
