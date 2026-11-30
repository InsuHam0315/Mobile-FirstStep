# Student campus map


The map tab opens a full-screen campus view with eight building pins. The search control offers the same destinations for keyboard and accessibility users. Selecting a pin or result opens its place card. The digital information hall card includes the entrance photograph supplied during the field visit. Current location uses foreground permission and the location button recenters the map.

`RouteMapActivity.buildingIntent(context, buildingId)` opens a public building by its directory ID. `mobileProgrammingRoomIntent(context)` selects AI기반모바일프로그래밍, 디지털정보관 151-102호. Searching for the course or room selects the same card. The software office visit continues to use its own 151-104호 destination.

The digital information hall marker uses the measured glass entrance. The seven other browsing pins use building-outline centers from OpenStreetMap. The source ways are [중앙도서관](https://www.openstreetmap.org/way/367153988), [황룡도서관](https://www.openstreetmap.org/way/367271824), [제1학생회관](https://www.openstreetmap.org/way/367271819), [인문대학](https://www.openstreetmap.org/way/367208854), [종합교육관](https://www.openstreetmap.org/way/367153976), [공대3호관](https://www.openstreetmap.org/way/144982360) and [공대5호관](https://www.openstreetmap.org/way/367153978). The tour uses the measured entrance point with a provisional 25 m radius. Road-to-door validation on the A51 remains pending.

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

[CampusMapView](../../../app/src/main/java/com/example/firststep/map/CampusMapView.java) renders the existing OSM tile viewport with attribution and guards marker selection against clipping. H05 supplies an empty destination marker list because the facility coordinates are unverified. [H05LocationAdapter](../../../app/src/main/java/com/example/firststep/game/device/homemap/H05LocationAdapter.java) uses `start()`/`stop()` for explicit foreground location requests. It rejects stale or invalid samples and clears the indicator on expiry or pause. A received or simulated fix is a current-location indicator.

H05 isolated APK checks covered favorites, clipping, permission denial, simulated location and local progress. The H10C demo has a separate completion/resume panel with no five-destination ending. That checkpoint did not validate physical accuracy, facility pins or the combined app. [H05 review](../../harness/reviews/H05-management.md) · [H10C handoff](../../harness/handoffs/H10C.md)
