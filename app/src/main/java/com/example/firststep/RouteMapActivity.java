package com.example.firststep;

import com.example.firststep.game.ui.visual.SlidingTabRow;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.location.LocationManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.widget.RadioButton;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.data.Mission;
import com.example.firststep.data.MissionRepository;
import com.example.firststep.facility.Facility;
import com.example.firststep.facility.FacilityRepository;
import com.example.firststep.game.ui.identity.IdentityActivity;
import com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity;
import com.example.firststep.game.ui.tours.SoftwareFieldJourney;
import com.example.firststep.game.device.authored.ArrivalPolicy;
import com.example.firststep.location.LocationController;
import com.example.firststep.game.device.authored.ArrivalRegion;
import com.example.firststep.map.LibraryFieldEntrance;
import com.example.firststep.map.SoftwareFieldEntrance;
import com.example.firststep.map.CampusBuildingDirectory;
import com.example.firststep.map.CampusBuildingDirectory.Building;
import com.example.firststep.map.CampusBuildingDirectory.Category;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RouteMapActivity extends SessionActivity {
    private static final String EXTRA_TOUR_DESTINATION = "firststep.campus_map.tour_destination";
    private static final String EXTRA_MAP_FIRST = "firststep.campus_map.places";
    private static final String EXTRA_MOBILE_ROOM = "firststep.campus_map.mobile_room";
    private static final String STATE_MOBILE_ROOM = "campus_selected_classroom";

    private static final String EXTRA_BROWSE_ONLY = "firststep.campus_map.browse_only";
    private static final String EXTRA_FACILITY_ID = "firststep.campus_map.facility_id";
    private static final String EXTRA_MAIN_NAV = "firststep.campus_map.main_navigation";

    private static final String EXTRA_BUILDING_ID = "firststep.campus_map.building_id";
    private static final String EXTRA_BUILDING_SEARCH = "firststep.campus_map.building_search";
    private static final String STATE_BUILDING_DIALOG = "building_dialog";
    private static final String STATE_BUILDING_QUERY = "building_query";
    private static final String STATE_BUILDING_CATEGORY = "building_category";
    private static final String EXTRA_SOFTWARE_VISIT = "firststep.campus_map.software_visit";
    private static final String EXTRA_LIBRARY_ARRIVAL = "firststep.campus_map.library_arrival";
    private static final String STATE_PERMISSION_ASKED = "field_permission_asked";
    private static final int LOCATION_PERMISSION = 730;

    private static final String STATE_MAP_VIEWPORT = "map_viewport";

    public static Intent digitalInformationHallIntent(Context context) {
        return browseIntent(context)
                .putExtra(EXTRA_BUILDING_ID, CampusBuildingDirectory.DIGITAL_INFORMATION_HALL.id);
    }

    /** Browse a public building without starting a field mission. */
    public static Intent buildingIntent(Context context, String id) {
        return browseIntent(context).putExtra(EXTRA_MAP_FIRST, true).putExtra(EXTRA_BUILDING_ID, id);
    }

    public static Intent tourDestinationIntent(Context context, String buildingId) {
        return buildingIntent(context, buildingId).putExtra(EXTRA_TOUR_DESTINATION, true);
    }

    /** The student's course meets in 151-102; the department office is a different destination. */
    public static Intent mobileProgrammingRoomIntent(Context context) {
        return buildingIntent(context, CampusBuildingDirectory.DIGITAL_INFORMATION_HALL.id)
                .putExtra(EXTRA_MOBILE_ROOM, true);
    }

    public static Intent classroomIntent(Context context, String buildingId, String courseTitle, String room) {
        return buildingIntent(context, buildingId).putExtra(EXTRA_CLASS_ROOM, room).putExtra(EXTRA_CLASS_LABEL,
                context.getString(R.string.map_course_and_room, courseTitle, room));
    }

    /** Only the department's visit action may start an arrival check. */
    public static Intent softwareFieldVisitIntent(Context context) {
        return SoftwareFieldJourney.ownedIntent(context, digitalInformationHallIntent(context).putExtra(EXTRA_SOFTWARE_VISIT, true));
    }

    /** Returns RESULT_OK only for a foreground GPS fix inside the surveyed library entrance region. */
    public static Intent libraryArrivalIntent(Context context) {
        return tourDestinationIntent(context, LibraryFieldEntrance.BUILDING_ID)
                .putExtra(EXTRA_LIBRARY_ARRIVAL, true);
    }

    public static Intent humanitiesOfficeIntent(Context context) {
        return browseIntent(context).putExtra(EXTRA_TOUR_DESTINATION, true)
                .putExtra(EXTRA_BUILDING_ID, CampusBuildingDirectory.HUMANITIES_OFFICE.id);
    }

    /** Main tab uses the approved browse-only map without constructing legacy missions. */
    public static Intent mainBrowseIntent(Context context) {
        return browseIntent(context).putExtra(EXTRA_MAIN_NAV, true);
    }

    public static Intent buildingSearchIntent(Context context) {
        return mainBrowseIntent(context).putExtra(EXTRA_BUILDING_SEARCH, true);
    }

    /** Opens campus map browsing without a legacy route or mission repository. */
    public static Intent browseIntent(Context context) {
        return new Intent(context, RouteMapActivity.class).putExtra(EXTRA_BROWSE_ONLY, true);
    }

    /** Opens the real campus map with catalog context. Facility identity never sets a pin. */
    public static Intent facilityBrowseIntent(Context context, String facilityId) {
        return browseIntent(context).putExtra(EXTRA_FACILITY_ID, facilityId);
    }

    private boolean following, followCenter, locationWanted, browseOnly;
    private static final String EXTRA_CLASS_LABEL = "firststep.campus_map.class_label";
    private static final String EXTRA_CLASS_ROOM = "firststep.campus_map.class_room";
    private String classLabel, classRoom;
    private boolean mapFirst, mobileRoom, tourDestination;
    private String pendingDialog;
    private boolean fieldVisit, libraryVisit, permissionAsked, resumed, arrivalHandled;
    private ArrivalRegion fieldRegion;
    private int fieldLocationRequest;
    private SoftwareFieldJourney fieldJourney;
    private Runnable stopWatchingField;
    private String facilityId;
    private Building building;
    private android.app.Dialog placeDialog;
    private AlertDialog buildingDialog;
    private String buildingDialogMode;
    private String buildingQuery = "";
    private Category buildingCategory = Category.ALL;
    private int facilityRead;
    private final ExecutorService facilityWorker = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<Intent> lookupFacility = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (!browseOnly) return;
                if (!mapFirst) findViewById(R.id.map_facility_lookup).setEnabled(true);
                if (result.getResultCode() != RESULT_OK) return;
                String selection = FacilityDirectoryActivity.selectedFacilityId(result.getData());
                if (selection == null) return;
                facilityId = selection;
                building = null;
                showBuildingContext();
                showFacilityContext();
            });

    private com.example.firststep.map.CampusMapView map;
    private com.example.firststep.location.LocationController location;
    private android.widget.TextView status;
    private boolean locationFeedback;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        browseOnly = getIntent().getBooleanExtra(EXTRA_BROWSE_ONLY, false);
        fieldVisit = browseOnly && getIntent().getBooleanExtra(EXTRA_SOFTWARE_VISIT, false)
                && CampusBuildingDirectory.DIGITAL_INFORMATION_HALL.id.equals(
                        getIntent().getStringExtra(EXTRA_BUILDING_ID));
        tourDestination = getIntent().getBooleanExtra(EXTRA_TOUR_DESTINATION, false);
        libraryVisit = browseOnly && tourDestination && getIntent().getBooleanExtra(EXTRA_LIBRARY_ARRIVAL, false)
                && LibraryFieldEntrance.BUILDING_ID.equals(getIntent().getStringExtra(EXTRA_BUILDING_ID));
        if (fieldVisit) fieldRegion = SoftwareFieldEntrance.REGION;
        if (libraryVisit) fieldRegion = LibraryFieldEntrance.verifiedRegion(this);
        mapFirst = browseOnly && !fieldVisit && !libraryVisit && (getIntent().getBooleanExtra(EXTRA_MAIN_NAV, false)
                || getIntent().getBooleanExtra(EXTRA_MAP_FIRST, false));
        classLabel = (state == null) ? getIntent().getStringExtra(EXTRA_CLASS_LABEL) : state.getString(EXTRA_CLASS_LABEL);
        classRoom = state != null && state.containsKey(EXTRA_CLASS_ROOM)
                ? state.getString(EXTRA_CLASS_ROOM) : getIntent().getStringExtra(EXTRA_CLASS_ROOM);
        mobileRoom = state == null ? getIntent().getBooleanExtra(EXTRA_MOBILE_ROOM, false)
                : state.getBoolean(STATE_MOBILE_ROOM);
        if (fieldVisit) fieldJourney = SoftwareFieldJourney.bind(this, getIntent());
        permissionAsked = state != null && state.getBoolean(STATE_PERMISSION_ASKED);
        if (browseOnly) {
            facilityId = state == null ? getIntent().getStringExtra(EXTRA_FACILITY_ID)
                    : state.getString(EXTRA_FACILITY_ID);
        }
        Bundle viewport = state == null ? null : state.getBundle(STATE_MAP_VIEWPORT);
        if (browseOnly) {
            String buildingId = state == null ? getIntent().getStringExtra(EXTRA_BUILDING_ID)
                    : state.getString(EXTRA_BUILDING_ID);
            building = CampusBuildingDirectory.find(buildingId);
            if (state != null) {
                buildingQuery = state.getString(STATE_BUILDING_QUERY, "");
                int category = state.getInt(STATE_BUILDING_CATEGORY);
                if (category >= 0 && category < Category.values().length) {
                    buildingCategory = Category.values()[category];
                }
            }
        }
        if (state != null) getIntent().removeExtra(SlidingTabRow.FROM_TAB);
        geographic();
        if (viewport != null) map.restoreViewport(viewport);
        else if (mapFirst && building == null) map.post(() -> {
            if (map != null && building == null) map.frameBuildings();
        });
        pendingDialog = state == null
                ? (getIntent().getBooleanExtra(EXTRA_BUILDING_SEARCH, false) ? "search" : null)
                : state.getString(STATE_BUILDING_DIALOG);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused || pendingDialog == null) return;
        String mode = pendingDialog;
        pendingDialog = null;
        if ("search".equals(mode)) showBuildingSearch();
        if ("details".equals(mode) && building != null) showBuildingDetails();
    }
    private void geographic() {
        setContentView(mapFirst ? R.layout.activity_building_map : R.layout.activity_geographic_map);
        Ui.applyInsets(findViewById(R.id.map_root));
        View navigation = findViewById(R.id.game_main_navigation);
        boolean mainNavigation = browseOnly && getIntent().getBooleanExtra(EXTRA_MAIN_NAV, false);
        navigation.setVisibility(mainNavigation ? View.VISIBLE : View.GONE);
        if (mainNavigation) {
            SlidingTabRow row = findViewById(R.id.game_nav_row);
            row.startFrom(getIntent().getIntExtra(SlidingTabRow.FROM_TAB, R.id.game_nav_map));
            row.selectTab(R.id.game_nav_map);
            findViewById(R.id.game_nav_home).setOnClickListener(v -> returnToMain(IdentityActivity.tabIntent(this, false)));
            findViewById(R.id.game_nav_tour).setOnClickListener(v -> returnToMain(IdentityActivity.exploreTabIntent(this)));
            findViewById(R.id.game_nav_my).setOnClickListener(v -> returnToMain(IdentityActivity.tabIntent(this, true)));
        }

        map=findViewById(R.id.campus_map);status=findViewById(R.id.map_status);
        locationFeedback = false;
        List<Mission> missions = browseOnly ? Collections.emptyList() : MissionRepository.getInstance(this).getMissions();
        map.configure(missions,new com.example.firststep.map.CampusMapView.Listener(){
            public void status(String text) {
                if (!following && !fieldVisit && !libraryVisit && !locationFeedback) renderStatus(text);
            }
            public void panned(){followCenter=false;}
            public void selectedBuilding(Building selected) {
                selectBuilding(selected, null);
            }
            public void selected(Mission m) {
                MapActionSheet sheet = new MapActionSheet(RouteMapActivity.this, m.place);
                sheet.message(getString(R.string.map_mission_action_hint, m.explanation));
                sheet.closeAction();
                sheet.show();
            }
        });
        if (resumed) map.active(true);
        if (mapFirst) {
            if (tourDestination) {
                findViewById(R.id.map_building_lookup).setVisibility(View.GONE);
                findViewById(R.id.map_official_tour).setVisibility(View.GONE);
                findViewById(R.id.map_info_button).setVisibility(View.GONE);
                findViewById(R.id.map_frame_campus).setVisibility(View.GONE);
            }
            findViewById(R.id.map_building_lookup).setOnClickListener(v -> showBuildingSearch());
            findViewById(R.id.map_info_button).setOnClickListener(v -> showMapInformation());
            findViewById(R.id.map_frame_campus).setOnClickListener(v -> {
                selectBuilding(null, null);
                followCenter = false;
                map.frameBuildings();
            });
            findViewById(R.id.map_official_tour).setOnClickListener(v -> openLink(CampusBuildingDirectory.OFFICIAL_TOUR));
            findViewById(R.id.map_location).setOnClickListener(v -> locate());
            showBuildingContext();
            showFacilityContext();
            return;
        }
        findViewById(R.id.map_zoom_in).setOnClickListener(v->map.zoom(1));
        findViewById(R.id.map_zoom_out).setOnClickListener(v->map.zoom(-1));
        Button campus = findViewById(R.id.map_campus);
        if (fieldVisit) {
            campus.setText(R.string.map_field_entrance);
            map.setContentDescription(getString(R.string.map_field_description));
        }
        if (libraryVisit) {
            campus.setText(fieldRegion == null ? R.string.map_library_building : R.string.map_field_entrance);
            map.setContentDescription(getString(R.string.map_library_description));
        }
        campus.setOnClickListener(v -> {
            followCenter = false;
            if (fieldRegion != null) map.center(fieldRegion.latitude, fieldRegion.longitude);
            else if (libraryVisit && building != null) map.center(building.latitude, building.longitude);
            else map.campus();
        });
        findViewById(R.id.map_retry).setOnClickListener(v->map.retry());
        findViewById(R.id.map_location).setOnClickListener(v -> {
            if (fieldRegion != null) retryFieldLocation();
            else locate();
        });
        View routeButton = findViewById(R.id.map_route);
        if (browseOnly) {
            routeButton.setVisibility(View.GONE);
            View facilityLookup = findViewById(R.id.map_facility_lookup);
            facilityLookup.setVisibility(View.VISIBLE);
            facilityLookup.setOnClickListener(v -> {
                v.setEnabled(false);
                lookupFacility.launch(FacilityDirectoryActivity.mapLookupIntent(this));
            });
            findViewById(R.id.map_building_actions).setVisibility(View.VISIBLE);
            findViewById(R.id.map_building_lookup).setOnClickListener(v -> showBuildingSearch());
            findViewById(R.id.map_official_tour).setOnClickListener(v ->
                    openLink(CampusBuildingDirectory.OFFICIAL_TOUR));
            if (fieldVisit || tourDestination) findViewById(R.id.map_building_actions).setVisibility(View.GONE);
            showBuildingContext();
            showFacilityContext();
        }
        else routeButton.setOnClickListener(v->{locationWanted=false;stopLocation();map.close();map=null;route();});
        findViewById(R.id.map_back).setOnClickListener(v->finish());
    }
    private void showMapInformation() {
        MapActionSheet sheet = new MapActionSheet(this, getString(R.string.map_information));
        sheet.message(getString(R.string.map_information_details));
        sheet.action(R.string.map_information_copyright,
                () -> openLink("https://www.openstreetmap.org/copyright"));
        sheet.closeAction();
        sheet.show();
    }

    private void selectBuilding(Building selected, String room) {
        building = selected;
        classRoom = room;
        mobileRoom = CampusBuildingDirectory.MOBILE_CLASSROOM.equals(room);
        classLabel = room == null || mobileRoom ? null : room + "호";
        facilityId = null;
        followCenter = false;
        showFacilityContext();
        showBuildingContext();
    }

    private static int exteriorPhoto(String buildingId) {
        switch (buildingId) {
            case "engineering-3": return R.drawable.campus_photo_engineering_3;
            case "outdoor-basketball": return R.drawable.campus_photo_outdoor_basketball;
            case "university-headquarters": return R.drawable.campus_photo_university_headquarters;
            case "digital-information-hall": return R.drawable.campus_photo_digital_information_hall;
            case "social-sciences": return R.drawable.campus_photo_social_sciences;
            case "academy-hall": return R.drawable.campus_photo_academy_hall;
            case "arts-college": return R.drawable.campus_photo_arts_college;
            case "campus-post-office": return R.drawable.campus_photo_campus_post_office;
            case "humanities": return R.drawable.campus_photo_humanities;
            case "natural-science-1": return R.drawable.campus_photo_natural_science_1;
            case "first-student-center": return R.drawable.campus_photo_first_student_center;
            case "second-student-center": return R.drawable.campus_photo_second_student_center;
            case "comprehensive-education": return R.drawable.campus_photo_comprehensive_education;
            case "central-library": return R.drawable.campus_photo_central_library;
            case "campus-gym": return R.drawable.campus_photo_campus_gym;
            case "residence-hall": return R.drawable.campus_photo_residence_hall;
            case "marine-science-2": return R.drawable.campus_photo_marine_science_2;
            case "hwangryong-library": return R.drawable.campus_photo_hwangryong_library;
            default: return 0;
        }
    }

    private void showBuildingContext() {
        boolean digitalHall = building == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL;
        if (mapFirst) {
            map.showBuildingPins(building, tourDestination);
            map.setContentDescription(tourDestination && building != null ? building.name : getString(R.string.map_first_description));
            android.widget.ScrollView sheet = findViewById(R.id.map_place_card);
            sheet.setVisibility(building == null ? View.GONE : View.VISIBLE);
            if (building != null) {
                bindPlaceSheet(sheet, tourDestination ? this::finish : () -> selectBuilding(null, null));
            }
            return;
        }
        Button selected = findViewById(R.id.map_building_selection);
        if (tourDestination && building != null) map.showBuildingPins(building, true);
        map.markVisitEntrance(digitalHall ? SoftwareFieldEntrance.REGION : fieldRegion);
        if (digitalHall && !fieldVisit) {
            map.setContentDescription(getString(R.string.map_office_revisit_description));
        } else if (!fieldVisit && !libraryVisit) {
            map.setContentDescription(getString(R.string.map_browse_description));
        }
        selected.setVisibility(building == null ? View.GONE : View.VISIBLE);
        if (building == null) return;
        if (libraryVisit) selected.setText(R.string.map_library_building);
        else if (fieldVisit) selected.setText(R.string.map_field_destination);
        else selected.setText(getString(R.string.map_building_selection, building.name,
                mobileRoom ? getString(R.string.map_mobile_room) : classLabel != null ? classLabel : building.detail));
        selected.setOnClickListener(v -> showBuildingDetails());
    }

    private List<Facility> searchFacilities() {
        try {
            return new FacilityRepository(this).load();
        } catch (Exception unavailable) {
            android.util.Log.w("CampusMap", "Facility directory unavailable", unavailable);
            return Collections.emptyList();
        }
    }

    private static Building facilityBuilding(String id) {
        switch (id) {
            case "library-central": return CampusBuildingDirectory.find("central-library");
            case "library-hwangryong": return CampusBuildingDirectory.find("hwangryong-library");
            case "student-dormitory": return CampusBuildingDirectory.find("residence-hall");
            case "career-plus": return CampusBuildingDirectory.find("second-student-center");
            default: return null;
        }
    }

    private void showBuildingSearch() {
        View body = getLayoutInflater().inflate(R.layout.campus_building_search, null);
        EditText query = body.findViewById(R.id.building_search_query);
        query.setText(buildingQuery);
        query.setSelection(query.length());
        RadioGroup filter = body.findViewById(R.id.map_building_category);
        String[] categoryNames = getResources().getStringArray(R.array.map_building_categories);
        for (Category category : Category.values()) {
            RadioButton chip = (RadioButton) filter.getChildAt(category.ordinal());
            chip.setText(categoryNames[category.ordinal()]);
            chip.setTag(category);
            if (category == buildingCategory) filter.check(chip.getId());
        }
        ArrayAdapter<Object> adapter = new ArrayAdapter<Object>(this, R.layout.campus_search_result, android.R.id.text1) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                View row = super.getView(position, recycled, parent);
                TextView number = row.findViewById(android.R.id.text2);
                Object result = getItem(position);
                if (result instanceof Facility) {
                    ((TextView) row.findViewById(android.R.id.text1)).setText(((Facility) result).name);
                    number.setText(R.string.map_facility_guide);
                    number.setVisibility(View.VISIBLE);
                    return row;
                }
                Building entry = (Building) result;
                boolean numbered = entry != null && !entry.number.isEmpty();
                number.setVisibility(numbered ? View.VISIBLE : View.GONE);
                if (numbered) number.setText(getString(R.string.map_building_number, entry.number));
                return row;
            }
        };
        ListView results = body.findViewById(R.id.building_search_results);
        results.setEmptyView(body.findViewById(R.id.building_search_empty));
        results.setAdapter(adapter);
        TextView count = body.findViewById(R.id.building_search_count);
        final List<Facility> facilities = mapFirst ? searchFacilities() : Collections.emptyList();
        Runnable refresh = () -> {
            List<Building> matches = CampusBuildingDirectory.search(buildingQuery, buildingCategory);
            adapter.setNotifyOnChange(false);
            adapter.clear();
            adapter.addAll(matches);
            if (mapFirst && buildingCategory == Category.ALL) {
                for (Facility facility : facilities) {
                    if (!com.example.firststep.facility.FacilitySearch.matches(facility, buildingQuery)) continue;
                    Building destination = facilityBuilding(facility.id);
                    if (destination == null) adapter.add(facility);
                    else if (adapter.getPosition(destination) < 0) adapter.add(destination);
                }
            }
            adapter.notifyDataSetChanged();
            results.setSelection(0);
            count.setText(getString(buildingQuery.trim().isEmpty() && buildingCategory == Category.ALL
                    ? R.string.map_search_locations : R.string.map_search_count, adapter.getCount()));
        };
        refresh.run();
        body.findViewById(R.id.building_search_close).setOnClickListener(v -> dismissBuildingDialog());
        body.findViewById(R.id.building_search_reset).setOnClickListener(v -> {
            filter.check(R.id.filter_all_buildings);
            query.setText("");
            query.requestFocus();
        });
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .hideSoftInputFromWindow(query.getWindowToken(), 0);
            return true;
        });
        filter.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton selected = group.findViewById(checkedId);
            if (selected != null) {
                buildingCategory = (Category) selected.getTag();
                refresh.run();
            }
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                buildingQuery = text.toString();
                refresh.run();
            }
            @Override public void afterTextChanged(Editable editable) {}
        });
        results.setOnItemClickListener((parent, row, index, id) -> {
            Object item = adapter.getItem(index);
            if (item instanceof Facility) {
                Facility facility = (Facility) item;
                dismissBuildingDialog();
                MapActionSheet guide = new MapActionSheet(this, facility.name);
                guide.message(facility.summary);
                guide.action(R.string.map_facility_guide, () -> openLink(facility.officialUrl));
                guide.closeAction();
                guide.show();
                return;
            }
            Building selected = (Building) item;
            selectBuilding(selected, CampusBuildingDirectory.classroomForSearch(selected, buildingQuery));
            dismissBuildingDialog();
            if (!mapFirst) showBuildingDetails();
        });
        query.requestFocus();
        query.getViewTreeObserver().addOnWindowFocusChangeListener(new android.view.ViewTreeObserver.OnWindowFocusChangeListener() {
            @Override public void onWindowFocusChanged(boolean focused) {
                if (!focused) return;
                query.getViewTreeObserver().removeOnWindowFocusChangeListener(this);
                query.post(() -> {
                    if (query.hasWindowFocus() && query.isFocused()) {
                        getSystemService(android.view.inputmethod.InputMethodManager.class)
                                .showSoftInput(query, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                    }
                });
            }
        });
        displayBuildingDialog("search", new AlertDialog.Builder(this).setView(body));
    }

    private void showBuildingDetails() {
        if (building == null || mapFirst) return;
        dismissBuildingDialog();
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        android.widget.ScrollView sheet = (android.widget.ScrollView) getLayoutInflater()
                .inflate(R.layout.map_place_sheet, null);
        bindPlaceSheet(sheet, dialog::dismiss);
        dialog.setContentView(sheet);
        dialog.setOnDismissListener(ignored -> {
            if (placeDialog == dialog) {
                placeDialog = null;
                buildingDialogMode = null;
            }
        });
        placeDialog = dialog;
        buildingDialogMode = "details";
        dialog.show();
        View container = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (container != null) container.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }

    /** Search results, map pins and classroom shortcuts display the same place information. */
    private void bindPlaceSheet(android.widget.ScrollView sheet, Runnable dismiss) {
        Building selected = building;
        boolean digitalHall = selected == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL;
        boolean classroom = mobileRoom || classLabel != null;
        boolean entrance = digitalHall && (classroom || fieldVisit);
        int photo = entrance ? R.drawable.digital_information_entrance : exteriorPhoto(selected.id);
        android.widget.ImageView image = sheet.findViewById(R.id.map_room_entrance);
        image.setImageResource(photo);
        image.setContentDescription(entrance ? getString(R.string.map_digital_photo)
                : getString(R.string.map_building_photo, selected.name));
        image.setVisibility(photo == 0 ? View.GONE : View.VISIBLE);
        sheet.findViewById(R.id.map_place_dismiss).setOnClickListener(v -> dismiss.run());

        TextView title = sheet.findViewById(R.id.map_building_selection);
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder(selected.name);
        if (!selected.number.isEmpty()) {
            int start = label.length();
            label.append("  ").append(selected.number);
            label.setSpan(new android.text.style.RelativeSizeSpan(0.72f), start,
                    label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            label.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.game_ksnu_orange)),
                    start, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (classroom) {
            int start = label.length();
            label.append("\n").append(mobileRoom ? getString(R.string.map_mobile_room) : classLabel);
            label.setSpan(new android.text.style.RelativeSizeSpan(0.72f), start,
                    label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        title.setText(label);
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);
        String directions = selected.detail;
        if (classroom) {
            boolean room102 = digitalHall && (mobileRoom || "디지털정보관-102".equals(classRoom));
            directions = room102 ? getString(R.string.map_mobile_directions)
                    : getString(R.string.map_room_generic_directions, selected.name, classRoom);
        } else if (fieldVisit) {
            directions = getString(R.string.map_field_details);
        } else if (!mapFirst && digitalHall) {
            directions = getString(R.string.map_software_destination_details, selected.detail);
        }
        ((TextView) sheet.findViewById(R.id.map_room_directions)).setText(directions);
        TextView buildingInfo = sheet.findViewById(R.id.map_class_building_info);
        buildingInfo.setText(selected.detail);
        buildingInfo.setVisibility(classroom ? View.VISIBLE : View.GONE);
        View office = sheet.findViewById(R.id.map_place_office);
        boolean hasOfficeAction = digitalHall && !fieldVisit && !classroom
                && (mapFirst || !getIntent().hasExtra(EXTRA_BUILDING_ID));
        office.setVisibility(hasOfficeAction ? View.VISIBLE : View.GONE);
        office.setOnClickListener(v -> startActivity(SoftwareOfficeActivity.createIntent(this)));
        sheet.scrollTo(0, 0);
    }

    private void displayBuildingDialog(String mode, AlertDialog.Builder builder) {
        dismissBuildingDialog();
        AlertDialog dialog = builder.create();
        buildingDialog = dialog;
        buildingDialogMode = mode;
        dialog.setOnDismissListener(ignored -> {
            if (buildingDialog == dialog) {
                buildingDialog = null;
                buildingDialogMode = null;
            }
        });
        if ("search".equals(mode)) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dialog.show();
        if ("search".equals(mode)) {
            android.view.Window window = dialog.getWindow();
            window.setBackgroundDrawableResource(R.color.timetable_surface);
            window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private void dismissBuildingDialog() {
        if (placeDialog != null) {
            placeDialog.dismiss();
            placeDialog = null;
            buildingDialogMode = null;
        }
        if (buildingDialog == null) return;
        buildingDialog.dismiss();
        buildingDialog = null;
        buildingDialogMode = null;
    }

    private void openLink(String url) {
        try {
            startActivity(CampusWebActivity.intent(this, url));
        } catch (ActivityNotFoundException unavailable) {
            Toast.makeText(this, R.string.map_link_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private void showStatus(String text) {
        locationFeedback = true;
        if (libraryVisit && fieldRegion == null) {
            String notice = getString(R.string.map_library_unverified);
            text = text.isEmpty() ? notice : text + "\n" + notice;
        }
        renderStatus(text);
    }

    private void renderStatus(String text) {
        status.setText(text);
        status.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        updateFeedbackPanel();
    }

    private void updateFeedbackPanel() {
        View panel = findViewById(R.id.map_feedback_panel);
        if (panel != null) {
            boolean visible = status.getVisibility() == View.VISIBLE
                    || findViewById(R.id.map_facility_context).getVisibility() == View.VISIBLE;
            panel.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void showFacilityContext() {
        TextView context = findViewById(R.id.map_facility_context);
        if (context == null) return;
        final int request = ++facilityRead;
        final String selected = facilityId;
        if (selected == null) {
            context.setVisibility(View.GONE);
            updateFeedbackPanel();
            return;
        }
        context.setText(R.string.map_facility_context_loading);
        context.setVisibility(View.VISIBLE);
        updateFeedbackPanel();
        Context app = getApplicationContext();
        facilityWorker.execute(() -> {
            String name = null;
            try {
                for (Facility facility : new FacilityRepository(app).load()) {
                    if (selected.equals(facility.id)) {
                        name = facility.name;
                        break;
                    }
                }
            } catch (Exception unavailable) {
                // Keep the map usable when the local catalog cannot be read.
            }
            String displayName = name;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || request != facilityRead) return;
                if (displayName == null) context.setText(R.string.map_facility_context_unavailable);
                else context.setText(getString(R.string.map_facility_context_unverified, displayName));
            });
        });
    }

    private void returnToMain(Intent destination) {
        startActivity(destination.putExtra(SlidingTabRow.FROM_TAB, R.id.game_nav_map)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_MOBILE_ROOM, mobileRoom);
        state.putString(EXTRA_CLASS_LABEL, classLabel);
        state.putString(EXTRA_CLASS_ROOM, classRoom);
        state.putBoolean(STATE_PERMISSION_ASKED, permissionAsked);
        if (map != null) state.putBundle(STATE_MAP_VIEWPORT, map.saveViewport());
        if (browseOnly) {
            state.putString(EXTRA_FACILITY_ID, facilityId);
            state.putString(EXTRA_BUILDING_ID, building == null ? null : building.id);
            state.putString(STATE_BUILDING_DIALOG, pendingDialog != null ? pendingDialog : buildingDialogMode);
            state.putString(STATE_BUILDING_QUERY, buildingQuery);
            state.putInt(STATE_BUILDING_CATEGORY, buildingCategory.ordinal());
        }
    }

    private void locate() {
        if(!com.example.firststep.location.LocationController.hasPermission(this)) {
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);return;
        }
        stopLocation();following=true;followCenter=true;locationWanted=true;
        int request = fieldLocationRequest;
        location=new com.example.firststep.location.LocationController(this,(fix,message)->{
            if(map==null || !resumed || request != fieldLocationRequest)return;
            if(fix==null){map.current(null);showStatus(message);return;}
            long age=android.os.SystemClock.elapsedRealtime()-fix.getElapsedRealtimeNanos()/1000000;
            if(!fix.hasAccuracy()||age<0||age>10000){map.current(null);showStatus("최신 위치를 기다리고 있어요.");return;}
            map.current(fix);if(followCenter)map.center(fix.getLatitude(),fix.getLongitude());
            boolean emulator=android.os.Build.HARDWARE.contains("ranchu")||android.os.Build.HARDWARE.contains("goldfish");
            String origin=emulator?"에뮬레이터 위치 · 가상 좌표":fix.isFromMockProvider()?"모의 위치 · 시험용 좌표":"현재 위치";
            if (mapFirst) { locationFeedback = false; renderStatus(""); }
            else showStatus(String.format(java.util.Locale.KOREA,"%s\n위도 %.6f · 경도 %.6f · 정확도 약 %dm",origin,fix.getLatitude(),fix.getLongitude(),Math.round(fix.getAccuracy())));
            handler.removeCallbacksAndMessages(null);handler.postDelayed(()->{if(map!=null){map.current(null);showStatus("최신 위치 수신 대기 중 · 오래된 위치 표시는 지웠어요.");}},Math.max(0,10000-age));
        });location.start();
    }
    private void resumeFieldLocation() {
        if (isFinishing() || arrivalHandled) return;
        if (fieldVisit) {
            if (!fieldJourney.isCurrent()) { finish(); return; }
            fieldJourney.reached(SoftwareFieldJourney.Stage.WALKING);
        }
        if (fieldRegion == null) {
            showStatus("");
            if (locationWanted && LocationController.hasPermission(this)) locate();
            return;
        }
        if (!LocationController.hasPermission(this)) {
            showStatus(getString(R.string.map_field_permission));
            if (!permissionAsked) requestFieldPermission();
            return;
        }
        startFieldLocation();
    }

    private void requestFieldPermission() {
        permissionAsked = true;
        requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION);
    }

    private void retryFieldLocation() {
        if (!LocationController.hasPermission(this)) {
            if (!permissionAsked || shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
                requestFieldPermission();
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
            return;
        }
        LocationManager manager = getSystemService(LocationManager.class);
        if (manager != null && !manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        followCenter = true;
        startFieldLocation();
    }

    private void startFieldLocation() {
        if (fieldRegion == null || !resumed || isFinishing() || arrivalHandled) return;
        stopLocation();
        int request = fieldLocationRequest;
        location = new LocationController(this, (fix, message) -> {
            if (request != fieldLocationRequest || !resumed || isFinishing()) return;
            handler.removeCallbacksAndMessages(null);
            if (fix == null) {
                map.current(null);
                showStatus(getString(libraryVisit ? R.string.map_library_waiting : R.string.map_field_waiting,
                        message, Math.round(fieldRegion.radiusMeters)));
                return;
            }
            long now = SystemClock.elapsedRealtimeNanos();
            boolean synthetic = fix.isFromMockProvider() || android.os.Build.HARDWARE.contains("ranchu")
                    || android.os.Build.HARDWARE.contains("goldfish");
            ArrivalPolicy.Fix observation = new ArrivalPolicy.Fix(fix.getLatitude(), fix.getLongitude(),
                    fix.hasAccuracy() ? fix.getAccuracy() : Float.NaN, fix.getElapsedRealtimeNanos(), synthetic);
            ArrivalPolicy.Verdict verdict = acceptFieldFix(observation, now);
            if (arrivalHandled) return;
            boolean validPosition = verdict == ArrivalPolicy.Verdict.NOT_ARRIVED
                    || verdict == ArrivalPolicy.Verdict.LOW_ACCURACY;
            map.current(validPosition ? fix : null);
            if (validPosition) {
                if (followCenter) map.center(fix.getLatitude(), fix.getLongitude());
                long remaining = fieldRegion.maxFixAgeNanos - (now - observation.elapsedRealtimeNanos);
                handler.postDelayed(() -> {
                    map.current(null);
                    showStatus(getString(R.string.map_field_stale));
                }, Math.max(1, remaining / 1_000_000));
            }
        });
        location.startGps();
    }

    /** Consumes foreground evidence. Only the Android listener above supplies live fixes. */
    ArrivalPolicy.Verdict acceptFieldFix(ArrivalPolicy.Fix fix, long nowElapsedRealtimeNanos) {
        if (fieldRegion == null || !resumed || isFinishing() || arrivalHandled
                || (fieldVisit && !fieldJourney.isCurrent())
                || !LocationController.hasPermission(this)) return ArrivalPolicy.Verdict.INVALID;
        ArrivalPolicy.Verdict verdict = ArrivalPolicy.evaluate(fieldRegion, fix, nowElapsedRealtimeNanos);
        switch (verdict) {
            case ADMITTED:
                arrivalHandled = true;
                stopLocation();
                if (libraryVisit) {
                    setResult(RESULT_OK);
                } else {
                    fieldJourney.reached(SoftwareFieldJourney.Stage.ARRIVED);
                    startActivity(SoftwareFieldJourney.ownedIntent(this,
                            new Intent(this, SoftwareFieldDiscoveryActivity.class)));
                }
                finish();
                break;
            case NOT_ARRIVED:
                long distance = Math.round(fieldRegion.distanceMetersTo(fix.latitude, fix.longitude));
                showStatus(getString(libraryVisit ? R.string.map_library_distance : R.string.map_field_distance,
                        distance, Math.round(fix.accuracyMeters), Math.round(fieldRegion.radiusMeters)));
                break;
            case LOW_ACCURACY:
                showStatus(getString(libraryVisit ? R.string.map_library_weak : R.string.map_field_weak,
                        Math.round(fix.accuracyMeters)));
                break;
            case MOCK:
                showStatus(getString(R.string.map_field_mock));
                break;
            default:
                showStatus(getString(R.string.map_field_stale));
        }
        return verdict;
    }

    private void stopLocation() {
        following = false;
        fieldLocationRequest++;
        if (location != null) location.stop();
        handler.removeCallbacksAndMessages(null);
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != LOCATION_PERMISSION) return;
        if (fieldRegion != null) {
            if (LocationController.hasPermission(this)) startFieldLocation();
            else showStatus(getString(R.string.map_field_permission));
        } else if (LocationController.hasPermission(this)) locate();
        else showStatus("위치 권한 없이도 지도를 둘러볼 수 있어요.");
    }

    @Override protected void onPause() {
        resumed = false;
        if (stopWatchingField != null) { stopWatchingField.run(); stopWatchingField = null; }
        stopLocation();
        if (map != null) {
            map.current(null);
            map.active(false);
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (map == null) return;
        map.active(true);
        if (fieldVisit || libraryVisit) {
            if (fieldVisit) stopWatchingField = fieldJourney.watchOwner(this::finish);
            resumeFieldLocation();
        }
        else if (locationWanted || (mapFirst && LocationController.hasPermission(this))) {
            boolean keepFollowing = followCenter;
            locate();
            followCenter = keepFollowing;
        }
    }

    @Override protected void onDestroy() {
        dismissBuildingDialog();
        facilityRead++;
        facilityWorker.shutdownNow();
        if (map != null) map.close();
        super.onDestroy();
    }
    private void route(){setContentView(R.layout.activity_route_map);
        Ui.applyInsets(findViewById(R.id.route_root));
        ((android.widget.Button)findViewById(R.id.route_back)).setText("캠퍼스 지도로 돌아가기");
        findViewById(R.id.route_back).setOnClickListener(v -> geographic());
    }
    public static class RouteView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        public RouteView(Context context, AttributeSet attrs) { super(context,attrs); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density=getResources().getDisplayMetrics().density;
            float left=36*density, right=getWidth()-36*density, top=32*density, step=86*density;
            float[] xs={left,right,left,right,left};
            String[] labels={"수업 건물","도서관","생활시설","야외 지점","활동 공간"};
            String[] inputs={"사진으로 관찰","빛으로 발견","목소리로 기억","방향 알아보기","움직임으로 완성"};
            Path path=new Path();path.moveTo(xs[0],top);
            for(int i=1;i<5;i++)path.cubicTo(xs[i-1],top+(i-.5f)*step,xs[i],top+(i-.5f)*step,xs[i],top+i*step);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3*density);paint.setColor(Ui.LINE);canvas.drawPath(path,paint);
            paint.setStyle(Paint.Style.FILL);
            for(int i=0;i<5;i++){
                float y=top+i*step;paint.setColor(Ui.RUST);canvas.drawCircle(xs[i],y,20*density,paint);
                paint.setColor(0xFFFFFFFF);paint.setTextSize(16*density);paint.setTextAlign(Paint.Align.CENTER);canvas.drawText(""+(i+1),xs[i],y+6*density,paint);
                boolean leftSide=i%2==0;float tx=leftSide?xs[i]+34*density:xs[i]-34*density;
                paint.setTextAlign(leftSide?Paint.Align.LEFT:Paint.Align.RIGHT);paint.setColor(Ui.INK);paint.setTextSize(18*density);canvas.drawText(labels[i],tx,y-2*density,paint);
                paint.setColor(Ui.MUTED);paint.setTextSize(12*density);canvas.drawText(inputs[i],tx,y+19*density,paint);
            }
        }
    }
}
