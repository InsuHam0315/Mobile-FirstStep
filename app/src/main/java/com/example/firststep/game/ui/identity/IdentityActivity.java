package com.example.firststep.game.ui.identity;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import com.example.firststep.CampusWebActivity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import com.example.firststep.game.composition.identity.SessionActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.example.firststep.FacilityDirectoryActivity;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.ui.visual.SlidingTabRow;
import com.example.firststep.game.auth.*;
import com.example.firststep.game.content.academic.AcademicCatalog;
import com.example.firststep.game.composition.home.account.AccountHomeReader;
import com.example.firststep.game.composition.home.account.AccountHomeTestRuntime;
import com.example.firststep.game.composition.identity.*;
import com.example.firststep.game.presentation.home.account.AccountHomeController;
import com.example.firststep.game.presentation.home.account.AccountHomeState;
import com.example.firststep.game.presentation.home.entry.CampusChoice;
import com.example.firststep.game.ui.authored.AuthoredEpisodeActivity;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import com.example.firststep.game.ui.tours.SoftwareFieldJourney;
import com.example.firststep.game.ui.tours.CommonLibraryActivity;
import com.example.firststep.game.tours.CampusJourneyStore;
import com.example.firststep.game.content.StudentTourCatalog;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Artwork-first launcher, optional identity, and explicit locally selected department routing. */
public final class IdentityActivity extends SessionActivity {
  private static final String TAB = "firststep.main.tab";
  private static final String CANTEEN_URL = "https://www.kunsan.ac.kr/board/list.kunsan"
      + "?boardId=BBS_0000641&contentsSid=4369&menuCd=DOM_000000105006001000";
  private static final String BUS_URL = "https://www.kunsan.ac.kr/index.kunsan"
      + "?menuCd=DOM_000000105006002003&sso=ok";
  private static final String CALENDAR_URL = "https://www.kunsan.ac.kr/index.kunsan"
      + "?menuCd=DOM_000000103001000000&sso=ok";
  private static final int HOME = 0, MY = 1, EXPLORE = 2, EDIT = 3;
  private IdentityViewModel model;
  private ProfilePhotoPicker photos;
  private StudentCoursePanel courses;
  private EditText name, student;
  private MaterialAutoCompleteTextView college, department;
  private List<String> collegeOptions = Collections.emptyList(), departmentOptions = Collections.emptyList();
  private boolean binding, entered, signInRequested, resumed, openingChild, progressActive;
  private int tab;
  private int shownTab = -1;
  private SlidingTabRow navigation;
  private boolean returningFromMap;
  private String displayedOwner;
  private AccountHomeReader homeReader;
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  private AccountHomeController progress;
  private Runnable stopHistory;
  private final Runnable tick = new Runnable() {
    public void run() {
      if (!progressActive) return;
      progress.tick();
      main.postDelayed(this, 1000L);
    }
  };
  private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
    public void handleOnBackPressed() {
      if (tab == EDIT) { selectMyPage(); }
      else if (tab != HOME) { tab = HOME; render(model.controller.state()); }
      else if (model.controller.state().getUid() == null) {
        entered = false;
        render(model.controller.state());
      } else finish();
    }
  };

  /** The map returns to this existing shell without carrying identity or progress extras. */
  public static Intent tabIntent(Context context, boolean myPage) {
    return new Intent(context, IdentityActivity.class).putExtra(TAB, myPage ? MY : HOME)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
  }

  public static Intent exploreTabIntent(Context context) {
    return tabIntent(context, false).putExtra(TAB, EXPLORE);
  }

  private static int destination(Intent intent) {
    int tab = intent.getIntExtra(TAB, HOME);
    return tab == MY || tab == EXPLORE ? tab : HOME;
  }

  public SessionState stateForTest() { return model.controller.state(); }
  /** Read-only thread-safe fixture fence, including after this Activity is closed. */
  public boolean hasPendingLocalWritesForTest() { return model.hasPendingLocalWrites(); }

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    EdgeToEdge.enable(this);
    setContentView(R.layout.game_identity_activity);
    passport = new VisitPassport(findViewById(R.id.visit_passport));
    navigation = findViewById(R.id.game_nav_row);
    returningFromMap = state == null
        ? getIntent().getIntExtra(SlidingTabRow.FROM_TAB, 0) == R.id.game_nav_map
        : state.getBoolean("returning_from_map");
    findViewById(R.id.camera_encounter_open).setOnClickListener(v -> {
      String uid = model.controller.state().getUid();
      if (uid != null) openChild(com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity.cameraIntent(this, uid));
    });
    findViewById(R.id.arcade_open).setOnClickListener(v -> {
      String uid = model.controller.state().getUid();
      if (uid != null) openChild(com.example.firststep.game.ui.tours.CampusArcadeActivity.intent(this, uid));
    });
    exploreExpanded = state != null && state.getBoolean("explore_expanded");
    updateExploreDisclosure();
    findViewById(R.id.journey_more).setOnClickListener(v -> {
      exploreExpanded = !exploreExpanded;
      updateExploreDisclosure();
    });
    findViewById(R.id.journey_library_start).setOnClickListener(v -> {
      String uid = model.controller.state().getUid();
      if (uid != null && libraryJourney != null && Objects.equals(uid, journeyOwner)) {
        openChild(libraryJourney.completedAt(CampusJourneyStore.LIBRARY) > 0
            ? CommonLibraryActivity.replayIntent(this, uid) : CommonLibraryActivity.intent(this, uid));
      }
    });
    findViewById(R.id.journey_library_history).setOnClickListener(v -> {
      String uid = model.controller.state().getUid();
      if (uid != null && Objects.equals(uid, journeyOwner)) openChild(CommonLibraryActivity.intent(this, uid));
    });
    courses = new StudentCoursePanel(this, this::openChild);
    entered = state != null && state.getBoolean("main_entered");
    tab = state == null ? HOME : state.getInt("main_tab", HOME);
    signInRequested = state != null && state.getBoolean("main_login_requested");
    if (state == null && getIntent().hasExtra(TAB)) {
      entered = true; tab = destination(getIntent());
    }
    getOnBackPressedDispatcher().addCallback(this, back);
    model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
      @Override public <T extends ViewModel> T create(Class<T> type) {
        return type.cast(new IdentityViewModel(H07VariantFactory.create(IdentityActivity.this),
            getApplicationContext()));
      }
    }).get(IdentityViewModel.class);
    photos = new ProfilePhotoPicker(this, model.runtime.profilePhotos().orElse(null),
        () -> model.controller.state().getUid(), worker, state == null ? null : state.getString("photo_owner"));
    findViewById(R.id.my_photo).setClipToOutline(true);
    name = findViewById(R.id.game_identity_name);
    student = findViewById(R.id.game_identity_student);
    college = findViewById(R.id.game_identity_college);
    department = findViewById(R.id.game_identity_department);
    name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(80)});
    student.setFilters(new InputFilter[] {new InputFilter.LengthFilter(40)});
    configurePicker(college);
    configurePicker(department);
    college.setOnItemClickListener((parent, view, position, id) ->
        selectCollege((String) parent.getItemAtPosition(position)));
    department.setOnItemClickListener((parent, view, position, id) ->
        selectDepartment((String) parent.getItemAtPosition(position)));
    TextWatcher watcher = new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
      public void afterTextChanged(Editable s) {}
      public void onTextChanged(CharSequence s, int start, int before, int count) {
        if (binding) return;
        if (name.hasFocus() || student.hasFocus()) onUserInteraction();
        Profile draft = inputProfile();
        if (model.controller.state().getUid() == null) model.guestDraft = draft;
        else model.controller.edit(draft.getName(), draft.getStudentNumber(), draft.getDepartment());
      }
    };
    name.addTextChangedListener(watcher);
    student.addTextChangedListener(watcher);
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.game_identity_shell), (view, insets) -> {
      androidx.core.graphics.Insets bars = insets.getInsets(
          WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
              | WindowInsetsCompat.Type.ime());
      // The tab bar paints to the screen edge, so it takes the gesture-area inset itself.
      View tabs = findViewById(R.id.game_main_navigation);
      boolean keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
      boolean tabsFill = tabs.getVisibility() == View.VISIBLE && !keyboard;
      view.setPadding(bars.left, bars.top, bars.right, tabsFill ? 0 : bars.bottom);
      tabs.setPadding(0, 0, 0, tabsFill ? bars.bottom : 0);
      return insets;
    });
    findViewById(R.id.game_identity_welcome_kakao).setOnClickListener(v -> signInKakao());
    for (int id : new int[] {R.id.game_identity_welcome_login, R.id.game_identity_login, R.id.game_main_google})
      findViewById(id).setOnClickListener(v -> signIn(false));
    findViewById(R.id.game_identity_reselect).setOnClickListener(v -> signIn(true));
    findViewById(R.id.game_identity_logout).setOnClickListener(v -> model.controller.logout());
    findViewById(R.id.game_identity_welcome_cancel).setOnClickListener(v -> model.controller.logout());
    findViewById(R.id.game_identity_retry).setOnClickListener(v -> model.controller.retry());
    Button language = findViewById(R.id.my_language);
    language.setText(AppLanguage.label(this));
    language.setOnClickListener(v -> AppLanguage.toggle(this));
    findViewById(R.id.my_profile_edit_link).setOnClickListener(v -> openEditor());
    findViewById(R.id.my_visit_start).setOnClickListener(v -> switchTab(EXPLORE));
    findViewById(R.id.home_journey).setOnClickListener(v -> switchTab(EXPLORE));
    findViewById(R.id.game_identity_begin_edit).setOnClickListener(v -> openEditor());
    findViewById(R.id.game_identity_save).setOnClickListener(v -> save());
    findViewById(R.id.game_academic_retry).setOnClickListener(v -> model.loadCatalog());
    findViewById(R.id.game_academic_clear).setOnClickListener(v -> selectCollege(""));
    findViewById(R.id.student_home_search).setOnClickListener(
        v -> openChild(RouteMapActivity.buildingSearchIntent(this)));
    findViewById(R.id.student_home_canteen).setOnClickListener(v -> openSchoolLink(CANTEEN_URL));
    findViewById(R.id.student_home_bus).setOnClickListener(v -> openSchoolLink(BUS_URL));
    findViewById(R.id.student_home_calendar).setOnClickListener(v -> openSchoolLink(CALENDAR_URL));
    findViewById(R.id.student_explore_choose).setOnClickListener(v -> openEditor());
    findViewById(R.id.game_nav_home).setOnClickListener(v -> switchTab(HOME));
    findViewById(R.id.game_nav_my).setOnClickListener(v -> selectMyPage());
    findViewById(R.id.game_nav_map).setOnClickListener(
        v -> {
          if (openingChild) return;
          returningFromMap = true;
          openChild(RouteMapActivity.mainBrowseIntent(this)
              .putExtra(SlidingTabRow.FROM_TAB, selectedTabId())
              .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        });
    findViewById(R.id.game_nav_tour).setOnClickListener(v -> switchTab(EXPLORE));
    View.OnClickListener selectedTourClick = v ->
        openChild(StudentTourActivity.intent(this, model.choice.canonical().getDepartment()));
    findViewById(R.id.student_explore_selected).setOnClickListener(selectedTourClick);
    findViewById(R.id.student_explore_destination).setOnClickListener(v -> {
      String department = model.choice.canonical().getDepartment();
      if (CampusChoice.SOFTWARE_DEPARTMENT.equals(department)) {
        openChild(SoftwareFieldJourney.stage(this) == SoftwareFieldJourney.Stage.COMPLETE
            ? SoftwareFieldJourney.replayIntent(this) : SoftwareFieldJourney.resumeIntent(this));
      } else openChild(StudentTourActivity.intent(this, department));
    });
    findViewById(R.id.journey_software_history).setOnClickListener(v ->
        openChild(SoftwareFieldJourney.resumeIntent(this)));
    Runnable openEpisode = () -> startActivity(AuthoredEpisodeActivity.intent(this));
    AccountHomeTestRuntime.Binding test = AccountHomeTestRuntime.current();
    if (test == null) {
      homeReader = new AccountHomeReader(this);
      progress = new AccountHomeController(homeReader, homeReader.isRegistered(), System::currentTimeMillis,
          worker, main::post, this::renderProgress, openEpisode);
    } else progress = new AccountHomeController(test.source, test.registered, test.clock,
        worker, main::post, this::renderProgress, openEpisode);
    findViewById(R.id.game_main_authored).setOnClickListener(v -> progress.openAuthored());
    findViewById(R.id.game_main_progress_retry).setOnClickListener(v -> progress.refresh());
    model.localChanges.observe(this, ignored -> render(model.controller.state()));
  }

  @Override protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    if (intent.getIntExtra(SlidingTabRow.FROM_TAB, 0) == R.id.game_nav_map) returningFromMap = true;
    entered = true;
    switchTab(destination(intent));
  }

  @Override protected void onResume() {
    super.onResume();
    if (returningFromMap) {
      navigation.startFrom(R.id.game_nav_map);
      returningFromMap = false;
    }
    resumed = true;
    openingChild = false;
    model.runtime.attach(this);
    model.controller.resume();
    model.controller.setListener(this::render);
    resetVisitHistory(model.controller.state().getUid() == null
        ? R.string.student_visit_guest : R.string.student_visit_loading);
    render(model.controller.state());
    findViewById(R.id.my_library_map).setOnClickListener(v -> {
      if (libraryJourney != null && libraryJourney.completedAt(CampusJourneyStore.LIBRARY) > 0)
        openChild(RouteMapActivity.buildingIntent(this, "hwangryong-library"));
    });
    findViewById(R.id.my_central_library_map).setOnClickListener(v -> {
      if (libraryJourney != null && libraryJourney.completedAt(CampusJourneyStore.LEGACY_CENTRAL) > 0)
        openChild(RouteMapActivity.buildingIntent(this, "central-library"));
    });
    findViewById(R.id.student_visit_map).setOnClickListener(
        v -> openChild(RouteMapActivity.digitalInformationHallIntent(this)));
    model.runtime.learningHistory().ifPresent(history -> {
      stopHistory = history.observe(this::renderHistory);
      history.refresh();
      findViewById(R.id.student_visit_retry).setOnClickListener(v -> history.refresh());
      findViewById(R.id.student_record_refresh).setOnClickListener(v -> history.refresh());
    });
    findViewById(R.id.game_identity_host).setVisibility(View.VISIBLE);
  }

  @Override protected void onPause() {
    resumed = false;
    courses.pause();
    bindLibraryJourney(null);
    if (stopHistory != null) {
      stopHistory.run();
      stopHistory = null;
    }
    updateProgressLifecycle();
    findViewById(R.id.game_identity_host).setVisibility(View.INVISIBLE);
    model.controller.setListener(null);
    model.controller.pause();
    super.onPause();
  }

  @Override protected void onDestroy() {
    photos.bind(null);
    worker.shutdown();
    model.runtime.detach(this);
    super.onDestroy();
  }

  @Override protected void onSaveInstanceState(Bundle state) {
    state.putString("photo_owner", photos.pendingUid());
    state.putBoolean("explore_expanded", exploreExpanded);
    state.putBoolean("main_entered", entered);
    state.putInt("main_tab", tab);
    state.putBoolean("returning_from_map", returningFromMap);
    state.putBoolean("main_login_requested", signInRequested);
    super.onSaveInstanceState(state);
  }

  private boolean exploreExpanded;
  private String journeyOwner;
  private CampusJourneyStore libraryJourney;
  private Runnable stopJourney;

  private void bindLibraryJourney(String uid) {
    if (Objects.equals(uid, journeyOwner)) {
      if (uid != null) renderLibraryJourney();
      return;
    }
    if (stopJourney != null) stopJourney.run();
    stopJourney = null;
    journeyOwner = uid;
    libraryJourney = uid == null ? null : new CampusJourneyStore(this, uid);
    if (libraryJourney != null) {
      CampusJourneyStore active = libraryJourney;
      Runnable renderCurrent = () -> {
        if (active == libraryJourney && resumed) renderLibraryJourney();
      };
      Runnable stopCurrent = active.watch(renderCurrent);
      Runnable stopArchive = active.watch(CampusJourneyStore.LEGACY_CENTRAL, renderCurrent);
      stopJourney = () -> { stopCurrent.run(); stopArchive.run(); };
    }
    renderLibraryJourney();
  }

  private boolean softwareHistoryEmpty;
  private VisitPassport passport;
  private long officeFirstVisit;

  private void renderPassport(long hwangryong, long central) {
    int count = passport.bind(
        new VisitPassport.Stamp("digital-information-hall", R.string.stamp_album_office, R.drawable.album_stamp_office, officeFirstVisit),
        new VisitPassport.Stamp("hwangryong-library", R.string.stamp_album_library, R.drawable.album_stamp_library, hwangryong),
        new VisitPassport.Stamp("kangrin-camera", R.string.camera_stamp_name, R.drawable.game_narration_kangrin,
            libraryJourney == null ? 0 : libraryJourney.cameraStampAt()),
        new VisitPassport.Stamp("central-library", R.string.stamp_album_central, R.drawable.album_stamp_library, central));
    ((TextView) findViewById(R.id.journey_passport)).setText(getString(R.string.journey_passport, count));
  }

  private void renderMyLibraryStamp() {
    long completed = libraryJourney == null ? 0 : libraryJourney.completedAt(CampusJourneyStore.LIBRARY);
    long archived = libraryJourney == null ? 0 : libraryJourney.completedAt(CampusJourneyStore.LEGACY_CENTRAL);
    renderPassport(completed, archived);
    renderLibraryRecord(R.id.my_library_stamp, R.id.my_library_map, R.string.hwangryong_visit_row, completed);
    renderLibraryRecord(R.id.my_central_library_stamp, R.id.my_central_library_map,
        R.string.central_library_previous_visit, archived);
    if (softwareHistoryEmpty) {
      ((TextView) findViewById(R.id.student_visit_history)).setText(completed > 0 || archived > 0
          ? R.string.library_only_office_empty : R.string.student_visit_empty);
      visible(R.id.my_visit_start, completed == 0);
    }
  }

  private void renderLibraryRecord(int row, int map, int label, long timestamp) {
    TextView stamp = findViewById(row);
    if (timestamp > 0) {
      String date = android.text.format.DateFormat.getDateFormat(this).format(new java.util.Date(timestamp));
      stamp.setText(getString(label, date));
    } else stamp.setText("");
    visible(row, timestamp > 0);
    visible(map, timestamp > 0);
  }

  private void renderLibraryJourney() {
    renderMyLibraryStamp();
    Button button = findViewById(R.id.journey_library_start);
    button.setEnabled(libraryJourney != null);
    int step = libraryJourney == null ? 0 : libraryJourney.step(CampusJourneyStore.LIBRARY);
    int label = R.string.journey_library_start;
    if (step == 1) label = R.string.journey_library_resume;
    else if (step == 2) label = R.string.journey_library_floor;
    else if (step >= 3) label = R.string.journey_replay;
    visible(R.id.journey_library_history, step >= 3);
    visible(R.id.journey_software_history, false);
    ((TextView) findViewById(R.id.journey_library_detail)).setText(step >= 3
        ? R.string.journey_library_recap : R.string.journey_library_detail);
    button.setText(label);
    ((TextView) findViewById(R.id.journey_library_progress)).setText(step >= 3 ? getString(R.string.journey_library_stamped)
        : getString(R.string.journey_library_progress, Math.max(0, step - 1)));
    ((android.widget.ProgressBar) findViewById(R.id.journey_library_bar)).setProgress(step >= 3 ? 2 : Math.max(0, step - 1));

    visible(R.id.journey_passport, libraryJourney != null);
    if (libraryJourney == null || tab != EXPLORE) return;
    String department = model.choice.canonical().getDepartment();
    boolean software = CampusChoice.SOFTWARE_DEPARTMENT.equals(department);
    visible(R.id.journey_department_photo, software);
    SoftwareFieldJourney.Stage officeStage = SoftwareFieldJourney.stage(this);
    SoftwareFieldJourney.Stage state = software ? officeStage : SoftwareFieldJourney.Stage.NONE;
    if (software) {
      ((TextView) findViewById(R.id.journey_dept_detail)).setText(R.string.journey_software_route);
      int softwareLabel;
      switch (state) {
        case WALKING: softwareLabel = R.string.journey_software_resume; break;
        case ARRIVED: softwareLabel = R.string.journey_software_arrived; break;
        case INTRODUCTION: softwareLabel = R.string.journey_software_intro; break;
        case OFFICE: softwareLabel = R.string.journey_software_office; break;
        case COMPLETE:
          softwareLabel = R.string.journey_replay;
          visible(R.id.journey_software_history, true);
          ((TextView) findViewById(R.id.journey_dept_detail)).setText(R.string.journey_software_recap);
          break;
        default: softwareLabel = R.string.student_explore_destination;
      }
      int completedSteps = state == SoftwareFieldJourney.Stage.OFFICE || state == SoftwareFieldJourney.Stage.INTRODUCTION ? 2
          : state == SoftwareFieldJourney.Stage.ARRIVED ? 1 : 0;
      ((TextView) findViewById(R.id.journey_department_progress)).setText(state == SoftwareFieldJourney.Stage.COMPLETE
          ? getString(R.string.journey_field_stamped) : getString(R.string.journey_field_progress, completedSteps));
      ((Button) findViewById(R.id.student_explore_destination)).setText(softwareLabel);
      ((android.widget.ProgressBar) findViewById(R.id.journey_department_bar)).setProgress(
          state == SoftwareFieldJourney.Stage.COMPLETE ? 3 : completedSteps);
    }
    boolean softwareInProgress = state != SoftwareFieldJourney.Stage.NONE && state != SoftwareFieldJourney.Stage.COMPLETE;
    boolean libraryFirst = !StudentTourActivity.supports(department) || (!softwareInProgress && (step == 1 || step == 2));
    button.setSelected(libraryFirst);
    findViewById(R.id.student_explore_destination).setSelected(!libraryFirst);
    View preferred = findViewById(libraryFirst ? R.id.journey_library_card : R.id.journey_department_card);
    View second = findViewById(libraryFirst ? R.id.journey_department_card : R.id.journey_library_card);
    LinearLayout container = (LinearLayout) preferred.getParent();
    int secondIndex = container.indexOfChild(second);
    if (container.indexOfChild(preferred) > secondIndex) {
      container.removeView(preferred);
      container.addView(preferred, secondIndex);
    }
  }

  private void updateExploreDisclosure() {
    visible(R.id.journey_extras, exploreExpanded);
    ((Button) findViewById(R.id.journey_more)).setText(exploreExpanded ? R.string.journey_less : R.string.journey_other);
  }

  private void selectMyPage() {
    entered = true;
    switchTab(MY);
    model.runtime.learningHistory().ifPresent(StudentLearningHistory::refresh);
  }

  private int selectedTabId() {
    if (tab == EXPLORE) return R.id.game_nav_tour;
    if (tab == MY || tab == EDIT) return R.id.game_nav_my;
    return R.id.game_nav_home;
  }

  private void switchTab(int next) {
    boolean leavingEditor = tab == EDIT && next != EDIT;
    tab = next;
    if (leavingEditor) {
      model.collegeDraft = model.choice.getCollege();
      model.controller.discardUnsavedEdit();
      WindowCompat.getInsetsController(getWindow(), name).hide(WindowInsetsCompat.Type.ime());
    }
    render(model.controller.state());
    if (next == MY || next == EDIT) {
      ((ScrollView) findViewById(R.id.game_identity_root)).post(() ->
          ((ScrollView) findViewById(R.id.game_identity_root)).scrollTo(0, 0));
    }
  }

  private void openEditor() {
    model.controller.beginEdit();
    switchTab(EDIT);
  }

  private void signIn(boolean reselect) {
    if (!resumed || model.controller.state().getStage() == SessionState.Stage.AUTH_BUSY) return;
    signInRequested = true;
    model.controller.signIn(reselect);
  }

  private void signInKakao() {
    if (!resumed || model.controller.state().getStage() == SessionState.Stage.AUTH_BUSY) return;
    signInRequested = true;
    model.controller.signInKakao();
  }

  private Profile inputProfile() {
    Profile current = currentProfile();
    return new Profile(name.getText().toString(), student.getText().toString(), current.getDepartment());
  }

  private Profile currentProfile() {
    SessionState state = model.controller.state();
    Profile current = isGuest(state) ? model.guestDraft : state.getDraft();
    return current == null ? new Profile("", "", "") : current;
  }

  private void configurePicker(MaterialAutoCompleteTextView picker) {
    picker.setKeyListener(null);
    picker.setShowSoftInputOnFocus(false);
    picker.setCursorVisible(false);
    View.OnFocusChangeListener previous = picker.getOnFocusChangeListener();
    picker.setOnFocusChangeListener((view, focused) -> {
      if (previous != null) previous.onFocusChange(view, focused);
      if (focused) WindowCompat.getInsetsController(getWindow(), view).hide(WindowInsetsCompat.Type.ime());
    });
  }

  private boolean canChoose() {
    SessionState state = model.controller.state();
    return resumed && model.localReady && !model.localBusy && !model.catalogLoading
        && model.catalog != null && !model.catalog.groups().isEmpty() && (isGuest(state) || state.canEdit());
  }

  private void selectCollege(String selected) {
    if (!canChoose() || !selected.isEmpty() && model.catalog.findGroup(selected) == null) return;
    String current = model.displayCollege(currentProfile());
    if (!selected.isEmpty() && selected.equals(current)) return;
    model.collegeDraft = selected;
    replaceDepartment("");
  }

  private void selectDepartment(String selected) {
    if (!canChoose()) return;
    String parent = model.displayCollege(currentProfile());
    if (!model.catalog.contains(parent, selected)) return;
    model.collegeDraft = parent;
    replaceDepartment(selected);
  }

  private void replaceDepartment(String selected) {
    college.dismissDropDown();
    department.dismissDropDown();
    Profile old = inputProfile();
    Profile draft = new Profile(old.getName(), old.getStudentNumber(), selected);
    if (isGuest(model.controller.state())) model.guestDraft = draft;
    else model.controller.edit(draft.getName(), draft.getStudentNumber(), draft.getDepartment());
    render(model.controller.state());
  }

  private void save() {
    SessionState s = model.controller.state();
    boolean guest = isGuest(s);
    if (!resumed || !model.localReady || model.localBusy || (!guest && !s.canSave())) return;
    Profile p = inputProfile();
    if (!model.validSelection(p)) return;
    if (model.saveLocal(p, model.displayChoice(p)) && !guest) model.controller.save();
  }

  private void openChild(Intent intent) {
    if (openingChild) return;
    openingChild = true;
    startActivity(intent);
  }

  private void openSchoolLink(String url) {
    try {
      openChild(CampusWebActivity.intent(this, url));
    } catch (ActivityNotFoundException missingBrowser) {
      openingChild = false;
      Toast.makeText(this, R.string.student_home_link_unavailable, Toast.LENGTH_SHORT).show();
    }
  }

  private boolean isGuest(SessionState s) {
    return s.getUid() == null && (s.getStage() == SessionState.Stage.LOGGED_OUT
        || s.getStage() == SessionState.Stage.UNCONFIGURED);
  }

  private void visible(int id, boolean show) { findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE); }

  private void render(SessionState s) {
    if (model == null || name == null || !resumed) return;
    if (s.getUid() != null && (signInRequested || !entered)) {
      entered = true; tab = HOME; signInRequested = false;
    } else if (s.getFailure() != null) signInRequested = false;
    if (s.getUid() == null) { entered = false; tab = HOME; }
    model.selectOwner(s.getUid());
    String owner = s.getUid() == null ? "guest" : "account:" + s.getUid();
    boolean ownerChanged = !Objects.equals(owner, displayedOwner);
    if (ownerChanged && displayedOwner != null && tab == EDIT) tab = MY;
    displayedOwner = owner;
    if (ownerChanged) resetVisitHistory(s.getUid() == null
        ? R.string.student_visit_guest : R.string.student_visit_loading);
    binding = true;
    boolean guest = isGuest(s);
    boolean canEdit = model.localReady && !model.localBusy && (guest || s.canEdit());
    Profile draft = guest ? model.guestDraft : s.getDraft();
    if (draft == null) draft = new Profile("", "", "");
    update(name, draft.getName(), ownerChanged);
    update(student, draft.getStudentNumber(), ownerChanged);
    name.setEnabled(canEdit);
    student.setEnabled(canEdit);
    if (s.getStage() == SessionState.Stage.COMPLETE && model.localReady && model.catalog != null) {
      for (AcademicCatalog.Group group : model.catalog.groups()) {
        if (group.departments.contains(draft.getDepartment())) {
          model.choice = new CampusChoice(group.label, draft.getDepartment());
          model.collegeDraft = group.label;
          break;
        }
      }
    }
    renderPickers(draft, canEdit, ownerChanged);
    visible(R.id.game_identity_welcome, !entered);
    boolean showingHome = entered && tab == HOME;
    visible(R.id.game_home_blurred_artwork, entered);
    visible(R.id.game_main_dashboard, showingHome);
    if (showingHome) {
      boolean softwareHome = CampusChoice.SOFTWARE_DEPARTMENT.equals(model.choice.canonical().getDepartment());
      String summary = getString(R.string.journey_title);
      if (softwareHome) {
        SoftwareFieldJourney.Stage reached = SoftwareFieldJourney.stage(this);
        int done = reached == SoftwareFieldJourney.Stage.OFFICE || reached == SoftwareFieldJourney.Stage.INTRODUCTION ? 2
            : reached == SoftwareFieldJourney.Stage.ARRIVED ? 1 : 0;
        summary = getString(R.string.home_journey_software) + "\n" + (reached == SoftwareFieldJourney.Stage.COMPLETE
            ? getString(R.string.journey_field_stamped) : getString(R.string.journey_field_progress, done));
      }
      ((Button) findViewById(R.id.home_journey)).setText(summary);
    }
    visible(R.id.student_explore_tab, entered && tab == EXPLORE);
    boolean editor = tab == EDIT;
    visible(R.id.game_identity_root, entered && (tab == MY || editor));
    int showing = entered ? tab : -1;
    if (showing != shownTab) {
      shownTab = showing;
      int page = tab == HOME ? R.id.game_main_dashboard : tab == EXPLORE ? R.id.student_explore_tab : R.id.game_identity_root;
      if (entered) com.example.firststep.game.ui.visual.Entrance.play(
          (android.view.ViewGroup) ((android.view.ViewGroup) findViewById(page)).getChildAt(0));
    }
    visible(R.id.my_page_overview, !editor);
    visible(R.id.my_page_title, editor);
    visible(R.id.my_footer_space, !editor);
    photos.bind(entered && tab == MY ? s.getUid() : null);
    findViewById(R.id.game_identity_root).setBackgroundColor(android.graphics.Color.TRANSPARENT);
    int pageText = getColor(R.color.game_glass_text);
    for (int id : new int[] {R.id.my_page_title, R.id.game_identity_status, R.id.game_identity_logout, R.id.game_identity_reselect}) {
      ((TextView) findViewById(id)).setTextColor(pageText);
    }
    ((TextView) findViewById(R.id.game_identity_logout)).setText(
        s.getUid() == null ? R.string.game_identity_logout : R.string.my_logout);
    ((TextView) findViewById(R.id.my_page_title)).setText(editor ? R.string.game_main_edit : R.string.game_main_my);
    visible(R.id.game_identity_form, editor);
    visible(R.id.game_identity_status, editor || s.getStage() == SessionState.Stage.PENDING_FAILURE);
    visible(R.id.game_main_navigation, entered);
    Button profile = findViewById(R.id.game_identity_begin_edit);
    String profileLabel = getString(R.string.my_profile_placeholder);
    if (s.getStage() == SessionState.Stage.COMPLETE && draft.isComplete()) {
      profileLabel = getString(R.string.my_profile_summary, draft.getName(), draft.getDepartment());
    }
    profile.setText(profileLabel);
    profile.setContentDescription(getString(R.string.my_profile_open, profileLabel));
    profile.setEnabled(s.canEdit() || s.getStage() == SessionState.Stage.COMPLETE);
    findViewById(R.id.my_profile_edit_link).setEnabled(profile.isEnabled());
    if (editor && s.getStage() == SessionState.Stage.COMPLETE) {
      // A confirmed save (or a reload returning a confirmed profile) returns to the overview.
      tab = MY;
      binding = false;
      selectMyPage();
      return;
    }
    visible(R.id.game_identity_save, editor && (guest || s.canEdit()));
    findViewById(R.id.game_identity_save).setEnabled(canEdit && (guest || s.canSave()) && model.validSelection(draft));
    visible(R.id.game_identity_retry, s.getStage() == SessionState.Stage.PENDING_FAILURE);
    visible(R.id.game_identity_reselect, s.getUid() != null && s.getStage() != SessionState.Stage.SAVING);
    visible(R.id.game_identity_logout, s.getUid() != null || s.getStage() == SessionState.Stage.AUTH_BUSY);
    visible(R.id.game_identity_welcome_cancel, s.getStage() == SessionState.Stage.AUTH_BUSY);
    boolean configured = s.getStage() != SessionState.Stage.UNCONFIGURED;
    boolean signable = guest && configured;
    findViewById(R.id.game_identity_welcome_kakao).setEnabled(guest && model.controller.isKakaoConfigured());
    for (int id : new int[] {R.id.game_identity_welcome_login, R.id.game_identity_login, R.id.game_main_google}) {
      findViewById(id).setEnabled(signable);
      if (id != R.id.game_identity_welcome_login) visible(id, s.getUid() == null);
    }
    ((TextView) findViewById(R.id.game_identity_status)).setText(status(s));
    TextView welcomeStatus = findViewById(R.id.game_main_welcome_status);
    int signInNotice = 0;
    if (s.getStage() == SessionState.Stage.UNCONFIGURED) signInNotice = R.string.game_main_unconfigured;
    else if (s.getFailure() == Failure.ACCOUNT_COLLISION) signInNotice = R.string.game_identity_collision;
    else if (s.getFailure() == Failure.PROVIDER_UNAVAILABLE) signInNotice = R.string.game_identity_provider_unavailable;
    else if (s.getFailure() != null && s.getFailure() != Failure.CANCELED) signInNotice = R.string.game_identity_failed;
    welcomeStatus.setVisibility(signInNotice == 0 ? View.GONE : View.VISIBLE);
    if (signInNotice != 0) welcomeStatus.setText(signInNotice);
    int localStatus = model.localBusy ? R.string.game_main_local_saving
        : model.localFailed ? R.string.game_main_local_failed
        : model.localSaved ? R.string.game_main_local_saved : 0;
    visible(R.id.game_main_local_status, editor && localStatus != 0);
    ((TextView) findViewById(R.id.game_main_local_status)).setText(localStatus == 0 ? "" : getString(localStatus));
    int environment = model.runtime.kind() == IdentityRuntime.Kind.FAKE ? R.string.game_identity_fake
        : model.runtime.kind() == IdentityRuntime.Kind.LOCAL_EMULATOR ? R.string.game_identity_emulator : R.string.game_identity_live;
    visible(R.id.game_identity_environment, editor);
    ((TextView) findViewById(R.id.game_identity_environment)).setText(environment);
    CampusChoice homeChoice = model.choice.canonical();
    String selectedDepartment = homeChoice.getDepartment();
    boolean hasDepartment = !selectedDepartment.isEmpty();
    boolean hasTour = model.localReady && StudentTourActivity.supports(selectedDepartment);
    courses.bind(s.getUid(), entered && tab == HOME);

    TextView exploreDepartment = findViewById(R.id.student_explore_department);
    exploreDepartment.setText(hasTour ? selectedDepartment : hasDepartment
        ? getString(R.string.student_explore_unavailable, selectedDepartment)
        : getString(R.string.student_explore_not_selected));
    visible(R.id.student_explore_choose, model.localReady && !hasTour);
    ((Button) findViewById(R.id.student_explore_choose)).setText(hasDepartment
        ? R.string.journey_change_department : R.string.game_glass_choose);
    boolean software = CampusChoice.SOFTWARE_DEPARTMENT.equals(selectedDepartment);
    visible(R.id.student_explore_selected, hasTour && software);
    visible(R.id.student_explore_destination, hasTour);
    visible(R.id.journey_department_progress, hasTour && software);
    if (!software) ((Button) findViewById(R.id.student_explore_destination)).setText(R.string.journey_open_preview);
    visible(R.id.journey_dept_detail, !hasDepartment || hasTour);
    ((TextView) findViewById(R.id.journey_dept_detail)).setText(software ? R.string.journey_software_route
        : hasDepartment ? R.string.journey_preview_detail : R.string.journey_pick_hint);
    bindLibraryJourney(entered && (tab == EXPLORE || tab == MY) ? s.getUid() : null);
    navigation.selectTab(selectedTabId());
    ViewCompat.requestApplyInsets(findViewById(R.id.game_identity_shell));
    ViewCompat.setStateDescription(findViewById(R.id.game_nav_home), tab == HOME ? getString(R.string.game_main_home) : null);
    ViewCompat.setStateDescription(findViewById(R.id.game_nav_my), tab == MY || editor ? getString(R.string.game_main_my) : null);
    back.setEnabled(entered);
    WindowCompat.getInsetsController(getWindow(), findViewById(R.id.game_identity_host)).setAppearanceLightStatusBars(false);
    WindowCompat.getInsetsController(getWindow(), findViewById(R.id.game_identity_host)).setAppearanceLightNavigationBars(false);
    binding = false;
    updateProgressLifecycle();
  }

  private void renderPickers(Profile draft, boolean editable, boolean ownerChanged) {
    AcademicCatalog catalog = model.catalog;
    boolean ready = !model.catalogLoading && catalog != null && !catalog.groups().isEmpty();
    String displayCollege = model.displayCollege(draft);
    String displayDepartment = draft.getDepartment();
    List<String> parents = new ArrayList<>();
    if (ready) for (AcademicCatalog.Group group : catalog.groups()) parents.add(group.label);
    List<String> children = ready ? catalog.departments(displayCollege) : Collections.emptyList();
    if (!parents.equals(collegeOptions)) {
      college.dismissDropDown();
      collegeOptions = parents;
      college.setAdapter(new ArrayAdapter<>(this, R.layout.game_academic_dropdown_item, parents));
    }
    if (!children.equals(departmentOptions)) {
      department.dismissDropDown();
      departmentOptions = children;
      department.setAdapter(new ArrayAdapter<>(this, R.layout.game_academic_dropdown_item, children));
    }
    if (ownerChanged) { college.dismissDropDown(); department.dismissDropDown(); }
    update(college, displayCollege, ownerChanged);
    update(department, displayDepartment, ownerChanged);
    ((TextInputLayout) findViewById(R.id.game_academic_college_layout)).setEnabled(editable && ready);
    ((TextInputLayout) findViewById(R.id.game_academic_department_layout))
        .setEnabled(editable && ready && !children.isEmpty());
    findViewById(R.id.game_academic_clear).setEnabled(editable && ready);
    visible(R.id.game_academic_retry, model.catalogFailed || catalog != null && catalog.groups().isEmpty());
    int message;
    if (model.catalogLoading) message = R.string.game_academic_loading;
    else if (catalog == null) message = R.string.game_academic_error;
    else if (catalog.groups().isEmpty()) message = R.string.game_academic_empty;
    else if (displayCollege.isEmpty() && displayDepartment.isEmpty()) message = R.string.game_academic_choose_parent;
    else if (catalog.findGroup(displayCollege) == null
        || !displayDepartment.isEmpty() && !catalog.contains(displayCollege, displayDepartment))
      message = R.string.game_academic_legacy;
    else if (displayDepartment.isEmpty()) message = "대학원".equals(displayCollege)
        ? R.string.game_academic_choose_school : R.string.game_academic_choose_child;
    else if (!displayCollege.equals(model.collegeDraft)) message = R.string.game_academic_alias;
    else message = R.string.game_academic_ready;
    ((TextView) findViewById(R.id.game_academic_status)).setText(message);
  }

  private void update(EditText field, String text, boolean force) {
    if (force) field.clearFocus();
    if ((force || field instanceof AutoCompleteTextView || !field.hasFocus())
        && !field.getText().toString().equals(text)) {
      if (field instanceof AutoCompleteTextView) ((AutoCompleteTextView) field).setText(text, false);
      else field.setText(text);
    }
  }

  private String status(SessionState s) {
    int id;
    switch (s.getStage()) {
      case UNCONFIGURED: id = R.string.game_main_unconfigured; break;
      case AUTH_BUSY: id = R.string.game_identity_auth_busy; break;
      case PROFILE_LOADING: id = R.string.game_identity_loading; break;
      case SAVING: id = R.string.game_identity_saving; break;
      case COMPLETE: id = R.string.game_identity_complete; break;
      case PENDING_FAILURE: id = R.string.game_identity_pending; break;
      case FORM: id = R.string.game_main_profile_help; break;
      default: id = R.string.game_main_guest_note;
    }
    String text = getString(id);
    if (s.isCached()) text += "\n" + getString(R.string.game_identity_cached);
    if (s.getFailure() != null) {
      int failure = s.getFailure() == Failure.CANCELED ? R.string.game_identity_canceled
          : s.getFailure() == Failure.ACCOUNT_COLLISION ? R.string.game_identity_collision
          : s.getFailure() == Failure.PROVIDER_UNAVAILABLE ? R.string.game_identity_provider_unavailable
          : R.string.game_identity_failed;
      text += "\n" + getString(failure);
    }
    return text;
  }

  private void updateProgressLifecycle() {
    if (progress == null) return;
    boolean active = resumed && entered && (tab == HOME || tab == EXPLORE);
    if (active == progressActive) return;
    progressActive = active;
    if (active) { progress.resume(); main.postDelayed(tick, 1000L); }
    else { main.removeCallbacks(tick); progress.pause(); }
  }

  private void resetVisitHistory(int message) {
    softwareHistoryEmpty = false;
    officeFirstVisit = 0;
    renderPassport(0, 0);
    visible(R.id.my_central_library_stamp, false);
    visible(R.id.my_central_library_map, false);
    visible(R.id.my_library_stamp, false);
    visible(R.id.my_library_map, false);
    TextView summary = findViewById(R.id.student_visit_history);
    summary.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
    summary.setText(message);
    visible(R.id.my_visit_start, false);
    visible(R.id.student_visit_map, false);
    visible(R.id.student_visit_retry, false);
  }

  private void renderHistory(StudentLearningHistory.State state) {
    if (resumed && tab == EXPLORE && libraryJourney != null) renderLibraryJourney();
    boolean signedIn = model.controller.state().getUid() != null;
    StudentLearningHistory.VisitStatus visit = signedIn ? state.softwareOfficeVisitStatus
        : StudentLearningHistory.VisitStatus.NO_ACCOUNT;
    boolean hasVisit = visit != StudentLearningHistory.VisitStatus.NO_ACCOUNT
        && state.softwareOfficeVisitedAtMillis > 0;
    int visitMessage;
    switch (visit) {
      case SYNCED: visitMessage = R.string.student_visit_synced; break;
      case PENDING: visitMessage = R.string.student_visit_pending; break;
      case FAILED: visitMessage = hasVisit ? R.string.student_visit_cached : R.string.student_visit_offline; break;
      case LOADING: visitMessage = R.string.student_visit_loading; break;
      case EMPTY: visitMessage = R.string.student_visit_empty; break;
      default: visitMessage = R.string.student_visit_guest;
    }
    String visitText = getString(visitMessage);
    if (hasVisit) {
      String date = android.text.format.DateFormat.getDateFormat(this)
          .format(new java.util.Date(state.softwareOfficeVisitedAtMillis));
      visitText = getString(R.string.student_visit_row, date) + "\n" + visitText;
    }
    android.text.SpannableString visitSummary = new android.text.SpannableString(visitText);
    if (hasVisit) {
      int end = visitText.indexOf('\n');
      if (end > 0) {
        visitSummary.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, end, 0);
        visitSummary.setSpan(new android.text.style.RelativeSizeSpan(1.2f), 0, end, 0);
      }
    }
    TextView summary = findViewById(R.id.student_visit_history);
    summary.setCompoundDrawablePadding(Math.round(12 * getResources().getDisplayMetrics().density));
    summary.setCompoundDrawablesRelativeWithIntrinsicBounds(hasVisit ? R.drawable.explore_visit_stamp : 0, 0, 0, 0);
    summary.setText(visitSummary);
    visible(R.id.my_visit_start, visit == StudentLearningHistory.VisitStatus.EMPTY && !hasVisit);
    softwareHistoryEmpty = visit == StudentLearningHistory.VisitStatus.EMPTY && !hasVisit;
    officeFirstVisit = hasVisit ? state.softwareOfficeVisitedAtMillis : 0;
    renderMyLibraryStamp();
    visible(R.id.student_visit_map, hasVisit);
    visible(R.id.student_visit_retry, visit == StudentLearningHistory.VisitStatus.FAILED
        || visit == StudentLearningHistory.VisitStatus.PENDING);
    TextView text = findViewById(R.id.student_tour_history);
    StringBuilder lines = new StringBuilder();
    int message;
    switch (state.status) {
      case NO_ACCOUNT: message = R.string.student_tour_history_guest; break;
      case LOADING: message = R.string.student_record_loading; break;
      case FAILED: message = R.string.student_record_offline; break;
      default: message = state.syncPending ? R.string.student_record_pending
          : state.entries.isEmpty() ? R.string.student_record_empty : R.string.student_record_done;
    }
    lines.append(getString(message));
    for (StudentLearningHistory.Entry entry : state.entries) {
      lines.append("\n").append(getString(R.string.student_record_row,
          StudentTourCatalog.departmentNameForId(entry.tourId), entry.score, entry.total));
    }
    text.setText(lines);
    visible(R.id.student_record_refresh, state.status == StudentLearningHistory.Status.FAILED || state.syncPending);
  }

  private Intent savedPlaceIntent(String facilityId) {
    switch (facilityId) {
      case "library-central": return RouteMapActivity.buildingIntent(this, "central-library");
      case "library-hwangryong": return RouteMapActivity.buildingIntent(this, "hwangryong-library");
      default: return RouteMapActivity.facilityBrowseIntent(this, facilityId);
    }
  }

  private void renderProgress(AccountHomeState s) {
    int[] shortcuts = {R.id.student_home_saved, R.id.student_home_saved_second, R.id.student_home_saved_third};
    int count = s.favoritesAvailable ? Math.min(shortcuts.length, s.favorites.size()) : 0;
    visible(R.id.student_saved_heading, count > 0);
    for (int i = 0; i < shortcuts.length; i++) {
      Button shortcut = findViewById(shortcuts[i]);
      shortcut.setVisibility(i < count ? View.VISIBLE : View.GONE);
      if (i >= count) continue;
      String name = s.favorites.get(i);
      String id = homeReader == null ? null : homeReader.savedPlaceId(i, name);
      shortcut.setText(name);
      shortcut.setOnClickListener(v -> openChild(id == null ? FacilityDirectoryActivity.favoritesIntent(this)
          : savedPlaceIntent(id)));
    }
    boolean available = s.status != AccountHomeState.Status.UNAVAILABLE;
    ((View) findViewById(R.id.game_main_progress).getParent()).setVisibility(available ? View.VISIBLE : View.GONE);
    visible(R.id.game_main_authored, available);
    int label;
    switch (s.status) {
      case UNAVAILABLE: label = R.string.game_campus_progress_unavailable; break;
      case NO_ACCOUNT: label = R.string.game_campus_progress_no_account; break;
      case UNSTARTED: label = R.string.game_campus_progress_unstarted; break;
      case WAITING: label = R.string.game_campus_progress_waiting; break;
      case READY: label = R.string.game_campus_progress_ready; break;
      case COMPLETE: label = R.string.game_campus_progress_complete; break;
      case FAILED: label = R.string.game_campus_progress_failed; break;
      default: label = R.string.game_campus_progress_loading;
    }
    String text;
    if (s.status == AccountHomeState.Status.WAITING) {
      long seconds = (s.remainingMillis + 999) / 1000;
      text = getString(R.string.game_campus_progress_waiting, seconds / 60, seconds % 60);
    } else text = getString(label);
    if (s.server != AccountHomeState.Server.NONE) text += "\n" + getString(
        s.server == AccountHomeState.Server.COMPLETE ? R.string.game_campus_progress_remote_complete : R.string.game_campus_progress_remote_intro);
    ((TextView) findViewById(R.id.game_main_progress)).setText(text);
    findViewById(R.id.game_main_authored).setEnabled(s.status != AccountHomeState.Status.LOADING
        && s.status != AccountHomeState.Status.NO_ACCOUNT && s.status != AccountHomeState.Status.FAILED);
    visible(R.id.game_main_progress_retry, s.status == AccountHomeState.Status.NO_ACCOUNT || s.status == AccountHomeState.Status.FAILED);
  }
}
