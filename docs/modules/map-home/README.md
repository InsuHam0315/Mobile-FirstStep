# Student campus map

The map tab opens a full-screen campus view with 18 campus landmark pins. The search control offers the same destinations for keyboard and accessibility users. Selecting a pin or result opens its place card. The digital information hall card includes the entrance photograph supplied during the field visit. Current location uses foreground permission and the location button recenters the map.

`RouteMapActivity.buildingIntent(context, buildingId)` opens a public building by its directory ID. `mobileProgrammingRoomIntent(context)` selects AI기반모바일프로그래밍, 디지털정보관 151-102호. Searching for the course or room selects the same card. The software office visit continues to use its own 151-104호 destination.

The digital information hall marker uses the measured glass entrance. Public browsing positions use OpenStreetMap geometry. Engineering Hall 3 represents engineering on the overview; Hall 5 remains searchable and appears when selected. The source ways are [중앙도서관](https://www.openstreetmap.org/way/367153988), [황룡도서관](https://www.openstreetmap.org/way/367271824), [제1학생회관](https://www.openstreetmap.org/way/367271819), [인문대학](https://www.openstreetmap.org/way/367208854), [종합교육관](https://www.openstreetmap.org/way/367153976), [공대3호관](https://www.openstreetmap.org/way/144982360) and [공대5호관](https://www.openstreetmap.org/way/367153978). The tour uses the measured entrance point with a provisional 25 m radius. Road-to-door validation on the A51 remains pending.

Additional browse locations: [해양과학대학 1호관](https://www.openstreetmap.org/way/144982356), [제2학생회관](https://www.openstreetmap.org/way/367271818), [학생생활관 (기숙사)](https://www.openstreetmap.org/way/1316928411), [대학본부](https://www.openstreetmap.org/way/367153975), [자연과학대학 1호관](https://www.openstreetmap.org/way/367153971), [예술대학](https://www.openstreetmap.org/way/144982355), [사회과학대학](https://www.openstreetmap.org/way/367208855), [아카데미홀](https://www.openstreetmap.org/way/146198223), [군산대학교우편취급국](https://www.openstreetmap.org/node/12189259995), [야외농구장](https://www.openstreetmap.org/way/429561282), [종합체육관](https://www.openstreetmap.org/way/144982358). The college pins identify specific buildings (Marine Science Hall 1 and Natural Science Hall 1). The outdoor basketball marker identifies the court near the open-air theater; the post office uses the individual postal POI.

## NAVER Maps configuration

Enable Dynamic Map in NAVER Cloud Maps and register the Android package `com.example.firststep`. Put the public Key ID in the environment variable `NAVER_MAP_KEY_ID` or set `naverMapKeyId` in the ignored project-root `firststep.local.properties` before building. The Android SDK uses the Key ID only. Configure a usage limit in the Maps console if the project must stay within its free allowance.

The SDK displays the basemap and its logo. Building and room search, entrance photos, and visit eligibility use FirstStep's directory and location logic. A successful APK build alone does not verify that the cloud application is authorized to render tiles. Check map loads on a connected device, select a building, then open a classroom from the timetable.

## Map callers and checks

[RouteMapActivity](../../../app/src/main/java/com/example/firststep/RouteMapActivity.java) handles the Map tab through `mainBrowseIntent(context)` and Home search through `buildingSearchIntent(context)`. Search resolves building names, aliases, departments and room numbers in [CampusBuildingDirectory](../../../app/src/main/java/com/example/firststep/map/CampusBuildingDirectory.java). A saved library shortcut opens its corresponding building. The only map entry that starts the software arrival check is `softwareFieldVisitIntent(context)`. See the [field tour](../software-field-tour/README.md) for its GPS policy and office record.

[CampusBuildingMapTest](../../../app/src/androidTest/java/com/example/firststep/game/home/CampusBuildingMapTest.java) covers building selection and search. The [launcher and timetable checkpoint](../../harness/tasks.json) records the emulator checks for the current map and saved-library regression.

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
