package com.example.firststep;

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
import android.text.InputType;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.widget.RadioButton;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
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
import com.example.firststep.game.device.authored.ArrivalPolicy;
import com.example.firststep.location.LocationController;
import com.example.firststep.map.SoftwareFieldEntrance;
import com.example.firststep.map.CampusBuildingDirectory;
import com.example.firststep.map.CampusBuildingDirectory.Building;
import com.example.firststep.map.CampusBuildingDirectory.Category;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RouteMapActivity extends SessionActivity {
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
        return digitalInformationHallIntent(context).putExtra(EXTRA_SOFTWARE_VISIT, true);
    }

    public static Intent humanitiesOfficeIntent(Context context) {
        return browseIntent(context)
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
    private String classLabel;
    private boolean mapFirst, mobileRoom;
    private static final long CAMPUS_CREDIT_DURATION_MS = 5000;
    private View mapCredit, campusCreditFooter;
    // Process-local acknowledgement: a new app run shows the campus credit again.
    private static boolean campusCreditShown;
    private final Runnable hideCampusCredit = () -> {
        campusCreditShown = true;
        campusCreditFooter.setVisibility(View.GONE);
    };
    private String pendingDialog;
    private boolean fieldVisit, permissionAsked, resumed, cameraOpening;
    private int fieldLocationRequest;
    private String facilityId;
    private Building building;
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
        mapFirst = browseOnly && !fieldVisit && (getIntent().getBooleanExtra(EXTRA_MAIN_NAV, false)
                || getIntent().getBooleanExtra(EXTRA_MAP_FIRST, false));
        classLabel = (state == null) ? getIntent().getStringExtra(EXTRA_CLASS_LABEL) : state.getString(EXTRA_CLASS_LABEL);
        mobileRoom = state == null ? getIntent().getBooleanExtra(EXTRA_MOBILE_ROOM, false)
                : state.getBoolean(STATE_MOBILE_ROOM);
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
            findViewById(R.id.game_nav_map).setSelected(true);
            findViewById(R.id.game_nav_home).setOnClickListener(v -> returnToMain(false));
            findViewById(R.id.game_nav_tour).setOnClickListener(v -> {
                startActivity(IdentityActivity.exploreTabIntent(this));
                finish();
            });
            findViewById(R.id.game_nav_my).setOnClickListener(v -> returnToMain(true));
        }

        map=findViewById(R.id.campus_map);status=findViewById(R.id.map_status);
        locationFeedback = false;
        map.useOverlayCredit();
        mapCredit = findViewById(R.id.map_attribution);
        if (mapFirst) {
            campusCreditFooter = findViewById(R.id.map_campus_credit);
            campusCreditFooter.setVisibility(campusCreditShown ? View.GONE : View.VISIBLE);
            campusCreditFooter.setOnClickListener(v -> showMapInformation());
            map.enableCampusBasemap();
            mapCredit.setOnClickListener(v -> showMapInformation());
        }
        List<Mission> missions = browseOnly ? Collections.emptyList() : MissionRepository.getInstance(this).getMissions();
        map.configure(missions,new com.example.firststep.map.CampusMapView.Listener(){
            public void status(String text) {
                if (!following && !fieldVisit && !locationFeedback) renderStatus(text);
            }
            public void panned(){followCenter=false;}
            @Override public void basemapChanged(boolean offline) {
                mapCredit.removeCallbacks(hideCampusCredit);
                mapCredit.setVisibility(offline ? View.GONE : View.VISIBLE);
                campusCreditFooter.setVisibility(offline && !campusCreditShown ? View.VISIBLE : View.GONE);
                if (offline) {
                    if (resumed && !campusCreditShown)
                        mapCredit.postDelayed(hideCampusCredit, CAMPUS_CREDIT_DURATION_MS);
                    if (!following && !fieldVisit && !locationFeedback) renderStatus("");
                }
            }
            public void selectedBuilding(Building selected) {
                selectBuilding(selected, false);
            }
            public void selected(Mission m){new androidx.appcompat.app.AlertDialog.Builder(RouteMapActivity.this).setTitle(m.place).setMessage(m.explanation+"\n\n도착 확인과 미션 시작은 코스 화면에서 진행해 주세요.").setPositiveButton("확인",null).show();}
        });
        if (mapFirst) {
            findViewById(R.id.map_building_lookup).setOnClickListener(v -> showBuildingSearch());
            findViewById(R.id.map_more_actions).setOnClickListener(this::showMapOptions);
            findViewById(R.id.map_place_dismiss).setOnClickListener(v -> selectBuilding(null, false));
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
        campus.setOnClickListener(v -> {
            followCenter = false;
            if (fieldVisit) map.center(SoftwareFieldEntrance.REGION.latitude, SoftwareFieldEntrance.REGION.longitude);
            else map.campus();
        });
        findViewById(R.id.map_retry).setOnClickListener(v->map.retry());
        findViewById(R.id.map_attribution).setOnClickListener(v -> openLink("https://www.openstreetmap.org/copyright"));
        findViewById(R.id.map_location).setOnClickListener(v -> {
            if (fieldVisit) retryFieldLocation();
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
            if (fieldVisit) {
                // Changing the selected building would contradict this active visit destination.
                findViewById(R.id.map_building_lookup).setVisibility(View.GONE);
                facilityLookup.setVisibility(View.GONE);
            }
            showBuildingContext();
            showFacilityContext();
        }
        else routeButton.setOnClickListener(v->{locationWanted=false;stopLocation();map.close();map=null;route();});
        findViewById(R.id.map_back).setOnClickListener(v->finish());
    }
    private void showMapOptions(View anchor) {
        androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(this, anchor);
        menu.getMenu().add(R.string.game_campus_map_zoom_in).setOnMenuItemClickListener(i -> { map.zoom(1); return true; });
        menu.getMenu().add(R.string.game_campus_map_zoom_out).setOnMenuItemClickListener(i -> { map.zoom(-1); return true; });
        menu.getMenu().add(R.string.game_campus_map_campus).setOnMenuItemClickListener(i -> {
            followCenter = false;
            map.frameBuildings();
            return true;
        });
        menu.getMenu().add(R.string.map_facility_lookup).setOnMenuItemClickListener(i -> {
            lookupFacility.launch(FacilityDirectoryActivity.mapLookupIntent(this));
            return true;
        });
        menu.getMenu().add(R.string.map_official_tour).setOnMenuItemClickListener(i -> {
            openLink(CampusBuildingDirectory.OFFICIAL_TOUR);
            return true;
        });
        menu.getMenu().add(R.string.game_campus_map_retry).setOnMenuItemClickListener(i -> { map.retry(); return true; });
        menu.getMenu().add(R.string.map_information).setOnMenuItemClickListener(i -> {
            showMapInformation();
            return true;
        });
        menu.show();
    }

    private void showMapInformation() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.map_information)
                .setMessage(R.string.map_information_details)
                .setNeutralButton(R.string.map_information_copyright,
                        (dialog, which) -> openLink("https://www.openstreetmap.org/copyright"))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void selectBuilding(Building selected, boolean classroom) {
        building = selected;
        mobileRoom = classroom;
        classLabel = null;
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
        Button selected = findViewById(R.id.map_building_selection);
        boolean digitalHall = building == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL;
        if (mapFirst) {
            map.showBuildingPins(building);
            map.setContentDescription(getString(R.string.map_first_description));
            findViewById(R.id.map_place_card).setVisibility(building == null ? View.GONE : View.VISIBLE);
            if (building == null) return;
            String detail = digitalHall ? getString(mobileRoom ? R.string.map_mobile_room
                    : R.string.map_digital_both_rooms) : building.detail;
            boolean classroom = mobileRoom || classLabel != null;
            selected.setText(classroom ? getString(R.string.map_building_selection, building.name,
                    classLabel == null ? detail : classLabel) : building.name);
            selected.setOnClickListener(v -> showBuildingDetails());
            ((android.widget.ScrollView) findViewById(R.id.map_place_card)).scrollTo(0, 0);
            android.widget.ImageView guidePhoto = findViewById(R.id.map_room_entrance);
            boolean entrance = digitalHall && classroom;
            int image = entrance ? R.drawable.digital_information_entrance : exteriorPhoto(building.id);
            guidePhoto.setImageResource(image);
            guidePhoto.setContentDescription(entrance ? getString(R.string.map_digital_photo)
                    : getString(R.string.map_building_photo, building.name));
            guidePhoto.setVisibility(image == 0 ? View.GONE : View.VISIBLE);
            guidePhoto.setOnClickListener(classroom ? null : v -> showBuildingDetails());
            guidePhoto.setClickable(!classroom);
            TextView buildingInfo = findViewById(R.id.map_class_building_info);
            buildingInfo.setText(building.detail);
            buildingInfo.setVisibility(classroom ? View.VISIBLE : View.GONE);
            String directions = building.detail;
            if (classroom) {
                String room = getIntent().getStringExtra(EXTRA_CLASS_ROOM);
                boolean is102 = digitalHall && (mobileRoom || "디지털정보관-102".equals(room));
                directions = is102 ? getString(R.string.map_mobile_directions)
                        : getString(R.string.map_room_generic_directions, building.name, room == null ? detail : room);
            }
            ((TextView) findViewById(R.id.map_room_directions)).setText(directions);
            return;
        }
        map.markVisitEntrance(digitalHall ? SoftwareFieldEntrance.REGION : null);
        if (digitalHall && !fieldVisit) {
            map.setContentDescription(getString(R.string.map_office_revisit_description));
        } else if (!fieldVisit) {
            map.setContentDescription(getString(R.string.map_browse_description));
        }
        selected.setVisibility(building == null ? View.GONE : View.VISIBLE);
        if (building == null) return;
        selected.setText(fieldVisit ? getString(R.string.map_field_destination)
                : getString(R.string.map_building_selection, building.name, mobileRoom ? getString(R.string.map_mobile_room) : building.detail));
        selected.setOnClickListener(v -> showBuildingDetails());
    }

    private void showBuildingSearch() {
        EditText query = new EditText(this);
        query.setSingleLine(true);
        query.setInputType(InputType.TYPE_CLASS_TEXT);
        query.setHint(R.string.map_building_query);
        query.setText(buildingQuery);
        query.setSelection(query.length());

        RadioGroup filter = new RadioGroup(this);
        filter.setId(R.id.map_building_category);
        filter.setOrientation(LinearLayout.HORIZONTAL);
        filter.setContentDescription(getString(R.string.map_building_category_label));
        String[] categoryNames = getResources().getStringArray(R.array.map_building_categories);
        for (Category category : Category.values()) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setText(categoryNames[category.ordinal()]);
            choice.setTag(category);
            choice.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            filter.addView(choice);
            if (category == buildingCategory) filter.check(choice.getId());
        }

        ArrayAdapter<Building> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        ListView results = new ListView(this);
        results.setAdapter(adapter);
        TextView empty = new TextView(this);
        empty.setText(R.string.map_building_empty);
        empty.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        LinearLayout body = new LinearLayout(this);
        int inset = Math.round(24 * getResources().getDisplayMetrics().density);
        int resultsHeight = Math.round(216 * getResources().getDisplayMetrics().density);
        body.setPadding(inset, 0, inset, 0);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(query);
        body.addView(filter);
        body.addView(empty);
        body.addView(results, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, resultsHeight));
        results.setEmptyView(empty);
        // Shrink the results area to keep dialog actions accessible in landscape.
        int height = getResources().getDisplayMetrics().heightPixels;
        results.getLayoutParams().height = Math.min(resultsHeight, height / 3);

        updateBuildingResults(adapter);
        filter.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton selected = group.findViewById(checkedId);
            if (selected != null) {
                buildingCategory = (Category) selected.getTag();
                updateBuildingResults(adapter);
            }
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                buildingQuery = text.toString();
                updateBuildingResults(adapter);
            }
            @Override public void afterTextChanged(Editable editable) {}
        });
        results.setOnItemClickListener((parent, row, index, id) -> {
            Building selected = adapter.getItem(index);
            selectBuilding(selected, selected == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL
                    && CampusBuildingDirectory.matchesMobileClassroom(buildingQuery));
            dismissBuildingDialog();
            if (!mapFirst) showBuildingDetails();
        });
        displayBuildingDialog("search", new AlertDialog.Builder(this)
                .setTitle(R.string.map_building_lookup)
                .setView(body)
                .setNeutralButton(R.string.map_official_tour, (dialog, which) ->
                        openLink(CampusBuildingDirectory.OFFICIAL_TOUR))
                .setNegativeButton(R.string.map_dialog_close, null));
        buildingDialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void updateBuildingResults(ArrayAdapter<Building> adapter) {
        adapter.clear();
        adapter.addAll(CampusBuildingDirectory.search(buildingQuery, buildingCategory));
    }

    private void showBuildingDetails() {
        Building selected = building;
        int description = R.string.map_building_details;
        if (fieldVisit) description = R.string.map_field_details;
        else if (selected == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL) {
            description = R.string.map_software_destination_details;
        }
        AlertDialog.Builder details = new AlertDialog.Builder(this)
                .setTitle(selected.name)
                .setMessage(classLabel != null ? classLabel : fieldVisit ? getString(description) : (mobileRoom ? getString(R.string.map_mobile_directions) : getString(description, selected.detail)))
                .setNegativeButton(R.string.map_dialog_close, null);
        if (selected == CampusBuildingDirectory.DIGITAL_INFORMATION_HALL
                && !mobileRoom && !getIntent().hasExtra(EXTRA_BUILDING_ID)) {
            details.setPositiveButton(R.string.map_building_office, (dialog, which) ->
                    startActivity(SoftwareOfficeActivity.createIntent(this)));
        }
        int exterior = exteriorPhoto(selected.id);
        if (mapFirst && exterior != 0 && !mobileRoom && classLabel == null) {
            android.widget.ImageView image = new android.widget.ImageView(this);
            image.setImageResource(exterior);
            image.setAdjustViewBounds(true);
            image.setMaxHeight(getResources().getDisplayMetrics().heightPixels / 3);
            image.setContentDescription(getString(R.string.map_building_photo, selected.name));
            details.setView(image);
        }
        displayBuildingDialog("details", details);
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
        dialog.show();
    }

    private void dismissBuildingDialog() {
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

    private void returnToMain(boolean myPage) {
        startActivity(com.example.firststep.game.ui.identity.IdentityActivity.tabIntent(this, myPage));
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_MOBILE_ROOM, mobileRoom);
        state.putString(EXTRA_CLASS_LABEL, classLabel);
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
        if (isFinishing() || cameraOpening) return;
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
        if (!resumed || isFinishing() || cameraOpening) return;
        stopLocation();
        int request = fieldLocationRequest;
        location = new LocationController(this, (fix, message) -> {
            if (request != fieldLocationRequest || !resumed || isFinishing()) return;
            handler.removeCallbacksAndMessages(null);
            if (fix == null) {
                map.current(null);
                showStatus(getString(R.string.map_field_waiting, message,
                        Math.round(SoftwareFieldEntrance.REGION.radiusMeters)));
                return;
            }
            long now = SystemClock.elapsedRealtimeNanos();
            boolean synthetic = fix.isFromMockProvider() || android.os.Build.HARDWARE.contains("ranchu")
                    || android.os.Build.HARDWARE.contains("goldfish");
            ArrivalPolicy.Fix observation = new ArrivalPolicy.Fix(fix.getLatitude(), fix.getLongitude(),
                    fix.hasAccuracy() ? fix.getAccuracy() : Float.NaN, fix.getElapsedRealtimeNanos(), synthetic);
            ArrivalPolicy.Verdict verdict = acceptFieldFix(observation, now);
            if (cameraOpening) return;
            boolean validPosition = verdict == ArrivalPolicy.Verdict.NOT_ARRIVED
                    || verdict == ArrivalPolicy.Verdict.LOW_ACCURACY;
            map.current(validPosition ? fix : null);
            if (validPosition) {
                if (followCenter) map.center(fix.getLatitude(), fix.getLongitude());
                long remaining = SoftwareFieldEntrance.REGION.maxFixAgeNanos - (now - observation.elapsedRealtimeNanos);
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
        if (!fieldVisit || !resumed || isFinishing() || cameraOpening
                || !LocationController.hasPermission(this)) return ArrivalPolicy.Verdict.INVALID;
        ArrivalPolicy.Verdict verdict = ArrivalPolicy.evaluate(SoftwareFieldEntrance.REGION, fix, nowElapsedRealtimeNanos);
        switch (verdict) {
            case ADMITTED:
                cameraOpening = true;
                stopLocation();
                startActivity(new Intent(this, SoftwareFieldDiscoveryActivity.class));
                finish();
                break;
            case NOT_ARRIVED:
                long distance = Math.round(SoftwareFieldEntrance.REGION.distanceMetersTo(fix.latitude, fix.longitude));
                showStatus(getString(R.string.map_field_distance, distance,
                        Math.round(fix.accuracyMeters), Math.round(SoftwareFieldEntrance.REGION.radiusMeters)));
                break;
            case LOW_ACCURACY:
                showStatus(getString(R.string.map_field_weak, Math.round(fix.accuracyMeters)));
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
        if (fieldVisit) {
            if (LocationController.hasPermission(this)) startFieldLocation();
            else showStatus(getString(R.string.map_field_permission));
        } else if (LocationController.hasPermission(this)) locate();
        else showStatus("위치 권한 없이도 지도를 둘러볼 수 있어요.");
    }

    @Override protected void onPause() {
        resumed = false;
        if (mapCredit != null) mapCredit.removeCallbacks(hideCampusCredit);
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
        if (fieldVisit) resumeFieldLocation();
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
