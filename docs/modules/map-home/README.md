# Student campus map

The Map tab opens the NAVER campus map. Search accepts building names, campus aliases, building numbers and room queries. Numbered halls appear as individual results. Selecting a result opens a half-height place panel with the available photograph, building number and directions. The map toolbar opens the university VR tour inside the app. Current location uses foreground permission and the location button recenters the map.

The directory covers the numbered sites listed by the university for Miryong. Some official numbers identify more than one site. The search lists both candidates and a timetable room with an ambiguous number requires a named building to resolve. Building positions use surveyed entrances, building footprints or identified panorama viewpoints. The place panel identifies viewpoint-only pins. [Official campus tour](https://www.kunsan.ac.kr/vrtour/miryong/index.html)

`RouteMapActivity.buildingIntent(context, buildingId)` opens a public building by directory ID. The mobile programming shortcut selects 디지털정보관 151-102호. The software office visit uses the surveyed entrance and its own 151-104호 destination.

Academic buildings group departments by their published physical floor. The primary reference is the [2027 undergraduate admissions guide, pages 69–70](https://www.kunsan.ac.kr/upload_data/board_data/CNT_ATCHDOWN/178709795588027.pdf). The [nursing facilities directory](https://www.kunsan.ac.kr/nursing/index.kunsan?menuCd=DOM_000007601005003000) and [office directory](https://www.kunsan.ac.kr/gradu_kunsan/index.kunsan?menuCd=DOM_000005302003000000) supplement floor details for Nursing and Music. Natural Science Halls 2 and 4 have no confirmed department-floor assignments in the reviewed directories.

## NAVER Maps configuration

Enable Dynamic Map in NAVER Cloud Maps and register the Android package `com.example.firststep`. Put the public Key ID in the environment variable `NAVER_MAP_KEY_ID` or set `naverMapKeyId` in the ignored project-root `firststep.local.properties` before building. The Android SDK uses the Key ID only. Configure a usage limit in the Maps console if the project must stay within its free allowance.

The SDK displays the basemap and its logo. Building and room search, entrance photos, and visit eligibility use FirstStep's directory and location logic. A successful APK build alone does not verify that the cloud application is authorized to render tiles. Check map loads on a connected device, select a building, then open a classroom from the timetable.

## Map callers and checks

[RouteMapActivity](../../../app/src/main/java/com/example/firststep/RouteMapActivity.java) handles the Map tab through `mainBrowseIntent(context)` and Home search through `buildingSearchIntent(context)`. Search resolves building names, aliases, departments and room numbers in [CampusBuildingDirectory](../../../app/src/main/java/com/example/firststep/map/CampusBuildingDirectory.java). A saved library shortcut opens its corresponding building. The only map entry that starts the software arrival check is `softwareFieldVisitIntent(context)`. See the [field tour](../software-field-tour/README.md) for its GPS policy and office record.

[CampusBuildingMapTest](../../../app/src/androidTest/java/com/example/firststep/game/home/CampusBuildingMapTest.java) covers building selection and search. The [launcher and timetable checkpoint](../../harness/tasks.json) records the emulator checks for the current map and saved-library regression.

The library field visit launches `RouteMapActivity.libraryArrivalIntent(context)` with an activity-result launcher. It returns Android `RESULT_OK` only on a fresh foreground GPS observation fully inside the configured Hwangryong Library (112) entrance region, including horizontal uncertainty. Back leaves the result canceled. Browse markers and the Central Library (111) location are separate. The bundled `res/raw/library_field_entrance.properties` stays disabled until an on-site survey identifies the entrance coordinates and operating radius. The library map shows the building pin while disabled and can display the user's coordinates on request. Record the survey reference, latitude, longitude and radius in the bundled configuration before enabling it. Only the app's foreground callback consumes live Android locations. Maximum age is 10 seconds and maximum reported horizontal uncertainty is 15 metres.

## Earlier game Home (H05 and H10C)

H05 presents local progress, facility search, detail, favorites, map, profile placeholder and ending status. H10C uses the same host/controller seam with a smaller DEMO Home and its own progress namespace.

## Interfaces and callers

- [GameHomeActivity](../../../app/src/main/java/com/example/firststep/game/ui/home/GameHomeActivity.java) creates `HomeHost(context, run, fake, now, integrationContext)`, then `HomeController(host, renderer)` and calls `host.attach(controller)`. The controller exposes `snapshot()`, `resume()`, `pause()`, `filters(query, category, favoritesOnly)`, `select(id)` and `favorite(id, desired)`. The renderer reads [HomeState](../../../app/src/main/java/com/example/firststep/game/presentation/home/HomeState.java).
- [HomeHost](../../../app/src/main/java/com/example/firststep/game/composition/home/HomeHost.java) loads facilities, favorite IDs, authoritative progress, eligibility and ending state on workers. `load(generation, mode, query, category, only)` returns data through `controller.loaded(generation, data)` or `failed(generation)`. The generation protects mode/filter changes and recreation. The foreground tick re-evaluates cached progress against the selected clock.
- [FacilityRepository](../../../app/src/main/java/com/example/firststep/facility/FacilityRepository.java) loads the bundled catalog. `setFavorite(id, selected)` serializes the read-modify-write of the device-local `facility_favorites` ID set across both directory and Home. The software DEMO Home skips facility/favorite storage and uses only its selected progress composition.

## Map and evidence

[CampusMapView](../../../app/src/main/java/com/example/firststep/map/CampusMapView.java) hosts the map shared by the campus tab, directions and game Home. H05 supplies an empty destination marker list because the facility coordinates are unverified. [H05LocationAdapter](../../../app/src/main/java/com/example/firststep/game/device/homemap/H05LocationAdapter.java) uses `start()`/`stop()` for explicit foreground location requests. It rejects stale or invalid samples and clears the indicator on expiry or pause. A received or simulated fix is a current-location indicator.

H05 isolated APK checks covered favorites, clipping, permission denial, simulated location and local progress. The H10C demo has a separate completion/resume panel with no five-destination ending. That checkpoint did not validate physical accuracy, facility pins or the combined app. [H05 review](../../harness/reviews/H05-management.md) · [H10C handoff](../../harness/handoffs/H10C.md)

The place cards use 18 locally bundled student photographs. Marine Science Hall 2 has its own browse marker at the centre of [OSM way 367208824](https://www.openstreetmap.org/way/367208824), separate from Hall 1. The Digital Information Hall classroom sheet retains its entrance-specific photo.
