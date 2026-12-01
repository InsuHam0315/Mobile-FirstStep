package com.example.firststep.game.ui.tours;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import com.example.firststep.CampusWebActivity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import com.example.firststep.game.composition.identity.SessionActivity;
import androidx.appcompat.widget.AppCompatRadioButton;
import androidx.core.content.ContextCompat;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.content.StudentTourCatalog;
import com.example.firststep.game.ui.guide.GuideActivity;
import com.example.firststep.game.ui.identity.IdentityActivity;
import com.example.firststep.game.ui.tours.StudentTourViewModel.Screen;
import com.example.firststep.game.ui.visual.ArtworkGlassLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.List;
import java.util.function.IntConsumer;

public final class StudentTourActivity extends SessionActivity {
  private static final String EXTRA_DEPARTMENT = "student_tour_department";
  private static final String EXTRA_SCREEN = "student_tour_screen";
  private static final String EXTRA_LEARNING_ENTRY = "student_tour_learning_entry";
  private static final String ENTRY_QUIZ = "quiz";
  private static final String ENTRY_MOTION = "motion";
  private static final String KOREAN_GUIDE_ACTION = "com.example.firststep.guide.KOREAN";
  private Screen screen;
  private StudentTourViewModel model;
  private ScrollView scroll;
  private LinearLayout content;
  private int restoredScroll;
  private TextView historyStatus;
  private MaterialButton retrySave;
  private MaterialButton officeMyPage;
  private MaterialButton officeReplay;
  private ImageView officeStamp;
  private OfficeClueNotebook notebook;
  private TourShakeInput shakeInput;
  private TextView discoveryInstructions;
  private boolean resumed;
  private StudentTourVideoPlayer storyVideo;
  private boolean storyExpanded;
  private int storyVideoPosition;
  private MaterialButton previewNext;
  private boolean ready;
  private SoftwareFieldJourney fieldJourney;
  private Runnable stopWatchingField;

  public static Intent intent(Context context) {
    return new Intent(context, StudentTourActivity.class);
  }

  public static Intent intent(Context context, String department) {
    return intent(context).putExtra(EXTRA_DEPARTMENT, department);
  }

  public static Intent destinationIntent(Context context) {
    return destinationIntent(context, null);
  }

  public static Intent destinationIntent(Context context, String department) {
    Intent map = destinationMap(context, department);
    return map == null ? screenIntent(context, department, Screen.DESTINATION) : map;
  }

  private static Intent destinationMap(Context context, String department) {
    if (StudentTourCatalog.departmentNameForId("software").equals(department)) {
      return SoftwareFieldJourney.resumeIntent(context);
    }
    if (StudentTourCatalog.departmentNameForId("korean").equals(department)) {
      return RouteMapActivity.humanitiesOfficeIntent(context);
    }
    return null;
  }

  public static Intent fieldIntroductionIntent(Context context) {
    return SoftwareFieldJourney.ownedIntent(context, screenIntent(context, StudentTourCatalog.departmentNameForId("software"), Screen.FIELD_INTRO));
  }

  public static Intent resourcesIntent(Context context) {
    return resourcesIntent(context, null);
  }

  public static Intent resourcesIntent(Context context, String department) {
    return screenIntent(context, department, Screen.RESOURCES);
  }

  public static Intent learningIntent(Context context) {
    return learningIntent(context, null);
  }

  public static Intent learningIntent(Context context, String department) {
    return screenIntent(context, department, Screen.LEARNING);
  }

  /** Opens the department quiz directly, keeping any answers already saved for it. */
  public static Intent softwareQuizIntent(Context context) {
    return learningIntent(context, StudentTourCatalog.departmentNameForId("software"))
        .putExtra(EXTRA_LEARNING_ENTRY, ENTRY_QUIZ);
  }

  private static Intent screenIntent(Context context, String department, Screen screen) {
    return intent(context, department).putExtra(EXTRA_SCREEN, screen.name());
  }

  public static boolean hasSoftwareDraft(Context context) {
    return StudentTourDraft.exists(context);
  }

  public static boolean supports(String department) {
    return StudentTourCatalog.supportsDepartment(department);
  }

  @Override
  protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    String requestedScreen = getIntent().getStringExtra(EXTRA_SCREEN);
    screen = requestedScreen == null ? Screen.OVERVIEW : Screen.valueOf(requestedScreen);
    if (screen == Screen.FIELD_INTRO) {
      fieldJourney = SoftwareFieldJourney.bind(this, getIntent());
      notebook = new OfficeClueNotebook(saved);
      getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    setContentView(R.layout.game_student_tour_activity);
    shakeInput = new TourShakeInput(this, this::revealKangrin);
    content = findViewById(R.id.game_student_tour_content);
    scroll = findViewById(R.id.game_student_tour_scroll);
    ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
      androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
          | WindowInsetsCompat.Type.displayCutout());
      boolean findingOffice = model != null && model.page == StudentTourViewModel.Page.OFFICE_FIND;
      int bottom = findingOffice
          ? Math.max(bars.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)
          : bars.bottom;
      view.setPadding(bars.left, bars.top, bars.right, bottom);
      return insets;
    });
    storyExpanded = saved != null && saved.getBoolean("story_expanded");
    storyVideoPosition = saved == null ? 0 : saved.getInt("story_video_position");
    restoredScroll = saved == null ? 0 : saved.getInt("scroll");
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override public void handleOnBackPressed() {
        back();
      }
    });
    hero(getString(R.string.student_tour_title), getString(R.string.student_tour_loading), false);
    model = new ViewModelProvider(this).get(StudentTourViewModel.class);
    model.initialize(getIntent().getStringExtra(EXTRA_DEPARTMENT), saved, screen, fieldJourney);
    model.loaded.observe(this, loaded -> {
      if (!loaded) {
        content.removeAllViews();
        hero(getString(R.string.student_tour_title), getString(R.string.student_tour_error), false);
        button(content, R.string.student_tour_close, false, this::finish);
        return;
      }
      ready = true;
      model.restoreRoute();
      if (saved == null && screen == Screen.LEARNING && model.tour != null) {
        // A chosen activity takes precedence over the last screen, keeping answers and position.
        String entry = getIntent().getStringExtra(EXTRA_LEARNING_ENTRY);
        if (ENTRY_MOTION.equals(entry)) model.page = StudentTourViewModel.Page.INTRO;
        if (ENTRY_QUIZ.equals(entry) && model.page != StudentTourViewModel.Page.RESULT) {
          model.page = StudentTourViewModel.Page.QUIZ;
        }
      }
      render();
    });
    model.history.observe(this, this::showHistory);
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    model.save(out);
    if (notebook != null) notebook.save(out);
    out.putBoolean("story_expanded", storyExpanded);
    out.putInt("story_video_position", storyVideo == null ? storyVideoPosition : storyVideo.position());
    out.putInt("scroll", ready ? scroll.getScrollY() : restoredScroll);
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    if (fieldJourney != null) {
      if (!fieldJourney.isCurrent()) { finish(); return; }
      stopWatchingField = fieldJourney.watchOwner(this::finish);
    }
    if (model != null && !model.ownerStillCurrent()) {
      finish();
      return;
    }
    if (previewNext != null) updatePreviewNext();
    updateDiscoveryInput();
  }

  @Override
  protected void onPause() {
    resumed = false;
    if (storyVideo != null) storyVideo.pause();
    if (stopWatchingField != null) { stopWatchingField.run(); stopWatchingField = null; }
    shakeInput.stop();
    if (ready) model.persistDraft();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    releaseStoryVideo();
    super.onDestroy();
  }

  private void releaseStoryVideo() {
    if (storyVideo != null) {
      storyVideo.release();
      storyVideo = null;
    }
  }

  private void render() {
    if ((fieldJourney != null && !fieldJourney.isCurrent()) || !model.ownerStillCurrent()) {
      finish();
      return;
    }
    model.persistDraft();
    releaseStoryVideo();
    previewNext = null;
    boolean editorial = model.page == StudentTourViewModel.Page.INTRO
        && (screen == Screen.OVERVIEW || screen == Screen.FIELD_INTRO || screen == Screen.LEARNING);
    findViewById(R.id.student_tour_backdrop).setVisibility(editorial ? View.GONE : View.VISIBLE);
    findViewById(R.id.student_tour_scrim).setVisibility(editorial ? View.GONE : View.VISIBLE);
    scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    content.removeAllViews();
    historyStatus = null;
    retrySave = null;
    officeMyPage = null;
    officeReplay = null;
    officeStamp = null;
    discoveryInstructions = null;
    switch (model.page) {
      case CHOOSER:
        if (screen == Screen.FIELD_INTRO) finish();
        else chooser();
        break;
      case INTRO:
        switch (screen) {
          case OVERVIEW:
          case LEARNING:
          case FIELD_INTRO: departmentStory(); break;
          case DESTINATION: destination(); break;
          case RESOURCES: resources(); break;
        }
        break;
      case KANGRIN: kangrin(); break;
      case DISCOVERY: discovery(); break;
      case DESK: desk(); break;
      case QUIZ: quiz(); break;
      case RESULT: result(); break;
      case OFFICE_FIND: findOffice(); break;
      case OFFICE_CONFIRMED: officeConfirmed(); break;
    }
    ViewCompat.requestApplyInsets(scroll);
    int position = restoredScroll;
    restoredScroll = 0;
    OneShotPreDrawListener.add(scroll, () -> scroll.scrollTo(0, position));
    updateDiscoveryInput();
  }

  private void chooser() {
    int title = R.string.student_tour_title;
    if (screen == Screen.LEARNING) title = R.string.student_tour_learning;
    if (screen == Screen.DESTINATION) title = R.string.student_tour_visit_title;
    if (screen == Screen.RESOURCES) title = R.string.student_tour_source_title;
    hero(getString(title), getString(R.string.student_tour_picker_intro), false);
    LinearLayout list = card(content);
    for (StudentTourCatalog.Tour candidate : model.catalog.tours) {
      button(list, candidate.name, false, () -> {
        if (screen == Screen.DESTINATION) {
          Intent map = destinationMap(this, candidate.name);
          if (map != null) {
            startActivity(map);
            return;
          }
        }
        storyExpanded = false;
        storyVideoPosition = 0;
        model.open(candidate);
        render();
      }).setTag("student_tour_department_" + candidate.id);
    }
    button(content, R.string.student_tour_close, false, this::finish);
  }

  private void departmentStory() {
    View story = getLayoutInflater().inflate(R.layout.student_tour_intro_header, content, false);
    content.addView(story);
    boolean field = screen == Screen.FIELD_INTRO;
    boolean learning = screen == Screen.LEARNING;
    boolean software = "software".equals(model.tour.id);
    story.findViewById(R.id.story_back).setOnClickListener(ignored -> back());
    TextView kind = story.findViewById(R.id.story_kind);
    kind.setText(field ? R.string.story_field : learning ? R.string.story_online : R.string.story_preview);
    TextView title = story.findViewById(R.id.game_student_tour_title);
    title.setText(field ? getString(R.string.student_tour_field_intro_title) : model.tour.name);
    ViewCompat.setAccessibilityHeading(title, true);
    ImageView photo = story.findViewById(R.id.story_photo);
    if (software) photo.setImageResource(R.drawable.campus_photo_digital_information_hall);
    else if ("korean".equals(model.tour.id)) photo.setImageResource(R.drawable.campus_photo_humanities);
    else photo.setVisibility(View.GONE);
    ((TextView) story.findViewById(R.id.game_student_tour_subtitle)).setText(model.tour.intro);
    StudentTourCatalog.Section first = model.tour.sections.get(0);
    TextView sectionTitle = story.findViewById(R.id.story_section_title);
    sectionTitle.setText(first.title);
    ViewCompat.setAccessibilityHeading(sectionTitle, true);
    ((TextView) story.findViewById(R.id.story_section_body)).setText(first.body);
    LinearLayout media = story.findViewById(R.id.story_media);
    StudentTourOffice office = StudentTourOffice.forDepartment(model.tour.id);
    if (office != null && office.videoStream != null) {
      storyVideo = new StudentTourVideoPlayer(this, media, office, storyVideoPosition,
          () -> openSource(office.videoUrl));
    } else {
      storyLink(media, R.string.story_official, this::openDepartmentIntroduction);
    }

    LinearLayout actions = story.findViewById(R.id.story_actions);
    if (field) {
      button(actions, R.string.software_office_mission_start, true, () -> {
        if (!fieldJourney.isCurrent()) { finish(); return; }
        fieldJourney.reached(SoftwareFieldJourney.Stage.OFFICE);
        move(StudentTourViewModel.Page.OFFICE_FIND);
      });
    } else if (learning) {
      View more = story.findViewById(R.id.student_tour_more);
      more.setVisibility(View.VISIBLE);
      more.setOnClickListener(this::showIntroMenu);
      button(actions, R.string.student_tour_discovery_open, true, () -> move(StudentTourViewModel.Page.DISCOVERY));
    } else if (software || "korean".equals(model.tour.id)) {
      previewNext = button(actions, R.string.student_tour_visit, true,
          () -> startActivity(destinationIntent(this, model.tour.name)));
      updatePreviewNext();
    } else {
      button(actions, R.string.student_tour_quiz_title, true, this::openDepartmentQuiz);
    }

    LinearLayout extra = story.findViewById(R.id.story_extra);
    MaterialButton toggle = storyLink(actions, R.string.story_details, null);
    Runnable toggleView = () -> {
      extra.setVisibility(storyExpanded ? View.VISIBLE : View.GONE);
      toggle.setText(storyExpanded ? R.string.story_fold : R.string.story_details);
    };
    toggle.setOnClickListener(ignored -> { storyExpanded = !storyExpanded; toggleView.run(); });
    toggleView.run();
    for (int i = 1; i < model.tour.sections.size(); i++) {
      StudentTourCatalog.Section section = model.tour.sections.get(i);
      heading(extra, section.title);
      TextView paragraph = body(extra, section.body);
      paragraph.setPadding(0, dp(4), 0, dp(12));
    }
    if (office != null && office.videoStream != null) {
      storyLink(extra, R.string.story_official, this::openDepartmentIntroduction);
    }
    storyLink(extra, R.string.student_tour_resources,
        () -> startActivity(resourcesIntent(this, model.tour.name)));
    if (screen == Screen.OVERVIEW) {
      storyLink(extra, R.string.student_tour_learning,
          () -> startActivity(learningIntent(this, model.tour.name)
              .putExtra(EXTRA_LEARNING_ENTRY, ENTRY_MOTION)));
      if (software || "korean".equals(model.tour.id)) {
        storyLink(extra, R.string.student_tour_quiz_title, this::openDepartmentQuiz);
      } else {
        storyLink(extra, R.string.story_visit_office,
            () -> startActivity(destinationIntent(this, model.tour.name)));
      }
    } else if (learning) {
      storyLink(extra, R.string.student_tour_open_desk, () -> move(StudentTourViewModel.Page.DESK));
    }
  }

  private void openDepartmentQuiz() {
    startActivity(learningIntent(this, model.tour.name).putExtra(EXTRA_LEARNING_ENTRY, ENTRY_QUIZ));
  }

  private void updatePreviewNext() {
    if (!"software".equals(model.tour.id)) return;
    SoftwareFieldJourney.Stage stage = SoftwareFieldJourney.stage(this);
    previewNext.setText(stage == SoftwareFieldJourney.Stage.COMPLETE ? R.string.story_stamp_view
        : stage == SoftwareFieldJourney.Stage.NONE ? R.string.student_tour_visit : R.string.story_visit_resume);
  }

  private void openDepartmentIntroduction() {
    openSource("software".equals(model.tour.id) ?
        "https://www.kunsan.ac.kr/sw/index.kunsan?menuCd=DOM_000009601000000000" :
        model.tour.sources.get(0).url);
  }

  private MaterialButton storyLink(LinearLayout parent, int text, Runnable click) {
    MaterialButton link = (MaterialButton) getLayoutInflater().inflate(R.layout.student_story_link, parent, false);
    link.setText(text);
    link.setTextColor(0xfff7eedc);
    link.setTextSize(15);
    link.setAllCaps(false);
    link.setMinHeight(dp(48));
    link.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    if (click != null) link.setOnClickListener(ignored -> click.run());
    parent.addView(link, new LinearLayout.LayoutParams(-1, -2));
    return link;
  }

  private void destination() {
    hero(model.tour.name, getString(R.string.student_tour_visit_title), false);
    officeDetails();
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void resources() {
    hero(model.tour.name, getString(R.string.student_tour_source_title), false);
    reading();
    officeDetails();
    videoLink();
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void videoLink() {
    StudentTourOffice office = StudentTourOffice.forDepartment(model.tour.id);
    if (office != null && office.videoUrl != null) {
      button(content, office.videoLabel, false,
          () -> openSource(office.videoUrl));
    }
  }

  private void officeDetails() {
    StudentTourOffice office = StudentTourOffice.forDepartment(model.tour.id);
    if (office == null) return;
    LinearLayout panel = card(content);
    heading(panel, getString(R.string.student_tour_office_title));
    body(panel, getString(office.location));
    body(panel, getString(office.contact)).setTextIsSelectable(true);
    button(panel, R.string.student_tour_office_source, false,
        () -> openSource(office.sourceUrl));
  }

  private void findOffice() {
    hero(getString(R.string.software_office_mission_start),
        getString(R.string.software_office_mission_instructions), false);
    LinearLayout panel = card(content);
    TextInputLayout field = (TextInputLayout) getLayoutInflater()
        .inflate(R.layout.game_software_office_answer, panel, false);
    panel.addView(field);
    model.officeHintLevel = Math.max(model.officeHintLevel, fieldJourney.hintLevel(SoftwareFieldJourney.Stage.OFFICE));
    TextView hintText = body(panel, "");
    hintText.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    MaterialButton hint = button(panel, R.string.field_more_hint, false, () -> {
      model.officeHintLevel = Math.min(2, model.officeHintLevel + 1);
      fieldJourney.rememberHint(SoftwareFieldJourney.Stage.OFFICE, model.officeHintLevel);
      showOfficeClue(hintText);
    });
    hint.setId(R.id.field_office_hints);
    showOfficeClue(hintText);
    TextInputEditText answer = field.findViewById(R.id.software_office_answer);
    answer.setText(model.officeAnswer);
    showOfficeHint(field);
    answer.addTextChangedListener(new android.text.TextWatcher() {
      @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
      @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
        model.officeAnswer = text.toString();
        model.officeAnswerRejected = false;
        showOfficeHint(field);
      }
      @Override public void afterTextChanged(android.text.Editable text) {}
    });
    Runnable submit = () -> {
      if (!model.ownerStillCurrent()) {
        finish();
        return;
      }
      model.confirmOfficeVisit();
      if (model.page == StudentTourViewModel.Page.OFFICE_CONFIRMED) {
        hideOfficeKeyboard();
        render();
      } else {
        showOfficeHint(field);
      }
    };
    button(panel, R.string.software_office_mission_submit, true, submit)
        .setId(R.id.software_office_submit);
    if (screen == Screen.FIELD_INTRO && "software".equals(model.tour.id)) {
      View notes = getLayoutInflater().inflate(R.layout.software_office_notebook, content, false);
      content.addView(notes);
      notebook.bind(notes);
    }
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void showOfficeClue(TextView note) {
    int level = model.officeHintLevel;
    note.setVisibility(level > 0 ? View.VISIBLE : View.GONE);
    if (level > 0) note.setText(level == 1 ? R.string.field_office_hint_one : R.string.field_office_hint_two);
    MaterialButton hint = content.findViewById(R.id.field_office_hints);
    hint.setVisibility(level < 2 ? View.VISIBLE : View.GONE);
    hint.setText(level == 0 ? R.string.field_more_hint : R.string.field_next_hint);
  }

  private void showOfficeHint(TextInputLayout field) {
    field.setError(model.officeAnswerRejected
        ? getString(R.string.software_office_mission_hint) : null);
  }

  private void hideOfficeKeyboard() {
    new WindowInsetsControllerCompat(getWindow(), scroll).hide(WindowInsetsCompat.Type.ime());
  }

  private void officeConfirmed() {
    hero(getString(R.string.software_office_mission_confirmed),
        getString(R.string.software_office_location), false);
    LinearLayout panel = card(content);
    officeStamp = new ImageView(this);
    officeStamp.setId(R.id.field_office_stamp);
    officeStamp.setImageResource(R.drawable.explore_visit_stamp);
    officeStamp.setContentDescription(getString(R.string.field_office_stamp));
    panel.addView(officeStamp, new LinearLayout.LayoutParams(dp(64), dp(64)));
    historyStatus = body(panel, "");
    historyStatus.setId(R.id.software_office_save_status);
    historyStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    retrySave = button(panel, R.string.software_office_mission_retry, false, model::recordOfficeVisit);
    retrySave.setId(R.id.software_office_retry);
    officeMyPage = button(content, R.string.software_office_mission_my_page, true, () -> {
      if (model.ownerStillCurrent()) startActivity(IdentityActivity.tabIntent(this, true));
      else finish();
    });
    officeMyPage.setId(R.id.software_office_my_page);
    officeReplay = button(content, R.string.software_replay_action, false, () -> {
      if (fieldJourney.isCurrent()) startActivity(SoftwareFieldJourney.replayIntent(this));
      finish();
    });
    showHistory(model.history.getValue());
    button(content, R.string.software_office_back, false, this::back);
  }

  private void reading() {
    LinearLayout reading = card(content);
    for (StudentTourCatalog.Section section : model.tour.sections) {
      heading(reading, section.title);
      TextView paragraph = body(reading, section.body);
      paragraph.setPadding(0, dp(4), 0, dp(12));
    }
  }

  private void showIntroMenu(View anchor) {
    androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(this, anchor);
    menu.getMenu().add(R.string.student_tour_kangrin_open).setOnMenuItemClickListener(item -> {
      model.beginKangrin();
      render();
      return true;
    });
    boolean korean = "korean".equals(model.tour.id);
    if (korean || "software".equals(model.tour.id)) {
      menu.getMenu().add(korean ? R.string.student_tour_existing_korean : R.string.student_tour_existing_software)
          .setOnMenuItemClickListener(item -> {
            Intent guide = korean ? new Intent(this, GuideActivity.class).setAction(KOREAN_GUIDE_ACTION)
                : GuideActivity.softwareLearningIntent(this);
            startActivity(guide);
            return true;
          });
    }
    menu.getMenu().add(R.string.student_tour_choose_other).setOnMenuItemClickListener(item -> {
      chooseOther();
      return true;
    });
    menu.getMenu().add(R.string.student_tour_close).setOnMenuItemClickListener(item -> {
      finish();
      return true;
    });
    menu.show();
  }

  private void kangrin() {
    hero(getString(R.string.student_tour_kangrin_title),
        getString(R.string.student_tour_desk_subtitle, model.tour.name,
            model.caption + 1, model.captionCount()), true);
    LinearLayout speech = card(content);
    if (model.caption == 0) {
      heading(speech, getString(R.string.student_tour_kangrin_greeting));
      body(speech, model.tour.intro);
      body(speech, getString(R.string.student_tour_character_notice));
    } else {
      StudentTourCatalog.Section passage = model.tour.sections.get(model.caption - 1);
      heading(speech, passage.title);
      body(speech, passage.body);
    }
    boolean last = model.caption + 1 == model.captionCount();
    button(content, last ? R.string.student_tour_kangrin_finish : R.string.student_tour_next,
        true, () -> {
          if (last) move(StudentTourViewModel.Page.DESK);
          else {
            model.caption++;
            render();
          }
        });
    button(content, R.string.student_tour_previous, false, this::back);
    if (!last) {
      button(content, R.string.student_tour_kangrin_skip, false,
          () -> move(StudentTourViewModel.Page.DESK));
    }
  }

  private void desk() {
    hero(getString(R.string.student_tour_desk_title),
        getString(R.string.student_tour_desk_subtitle, model.tour.name,
            model.section + 1, model.tour.sections.size()), false);
    StudentTourCatalog.Section section = model.tour.sections.get(model.section);
    LinearLayout panel = card(content);
    heading(panel, section.title);
    body(panel, section.body);
    LinearLayout interaction = card(content);
    ImageView kangrin = new ImageView(this);
    kangrin.setImageResource(R.drawable.game_narration_kangrin);
    kangrin.setScaleType(ImageView.ScaleType.FIT_CENTER);
    kangrin.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    interaction.addView(kangrin, new LinearLayout.LayoutParams(dp(64), dp(64)));
    body(interaction, getString(R.string.student_tour_kangrin_question));
    heading(interaction, section.prompt);
    TextView note = new TextView(this);
    select(interaction, section.observations, model.observations[model.section],
        "student_tour_observation_", choice -> {
          model.chooseObservation(choice);
          model.persistDraft();
          updateObservation(note, section);
        });
    styleBody(note);
    note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    interaction.addView(note);
    updateObservation(note, section);
    boolean last = model.section == model.tour.sections.size() - 1;
    button(content, last ? R.string.student_tour_open_quiz : R.string.student_tour_next, true, () -> {
      if (last) {
        model.beginQuiz();
        render();
      } else {
        model.section++;
        render();
      }
    });
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void discovery() {
    int heading = model.discovered ? R.string.student_tour_discovery_found
        : R.string.student_tour_discovery_open;
    hero(getString(heading), model.tour.name, model.discovered);
    LinearLayout panel = card(content);
    if (model.discovered) {
      body(panel, getString(R.string.student_tour_discovery_greeting));
      button(content, R.string.student_tour_open_desk, true,
          () -> move(StudentTourViewModel.Page.DESK));
    } else {
      discoveryInstructions = body(panel, getString(R.string.student_tour_discovery_button_hint));
      button(content, R.string.student_tour_discovery_tap, true, this::revealKangrin);
    }
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void updateDiscoveryInput() {
    if (discoveryInstructions == null || !resumed) {
      shakeInput.stop();
      return;
    }
    discoveryInstructions.setText(shakeInput.start() ? R.string.student_tour_discovery_shake_hint
        : R.string.student_tour_discovery_button_hint);
  }

  private void revealKangrin() {
    if (!resumed || model.page != StudentTourViewModel.Page.DISCOVERY || model.discovered) return;
    model.discovered = true;
    render();
  }

  private void updateObservation(TextView note, StudentTourCatalog.Section section) {
    int current = model.observations[model.section];
    note.setVisibility(current < 0 ? View.GONE : View.VISIBLE);
    if (current >= 0) {
      note.setText(getString(R.string.student_tour_desk_observed,
          section.observations.get(current), section.title));
    }
  }

  private void quiz() {
    hero(getString(R.string.student_tour_quiz_title),
        getString(R.string.student_tour_desk_subtitle, model.tour.name,
            model.question + 1, model.tour.quiz.size()), false);
    StudentTourCatalog.Question question = model.tour.quiz.get(model.question);
    LinearLayout panel = card(content);
    heading(panel, question.question);
    TextView message = body(panel, "");
    message.setVisibility(View.GONE);
    message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    select(panel, question.options, model.answers[model.question], "student_tour_answer_", choice -> {
      model.answer(choice);
      model.persistDraft();
      message.setVisibility(View.GONE);
    });
    boolean last = model.question == model.tour.quiz.size() - 1;
    button(content, last ? R.string.student_tour_quiz_submit : R.string.student_tour_next, true, () -> {
      if (model.answers[model.question] < 0) {
        message.setText(R.string.student_tour_quiz_answer_required);
        message.setVisibility(View.VISIBLE);
      } else if (last) {
        model.complete();
        render();
      } else {
        model.question++;
        render();
      }
    });
    button(content, R.string.student_tour_previous, false, this::back);
  }

  private void result() {
    hero(getString(R.string.student_tour_result_title), model.tour.name, false);
    LinearLayout summary = card(content);
    ImageView seal = new ImageView(this);
    seal.setImageResource(R.drawable.game_tour_result_seal);
    seal.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.game_reskin_link)));
    seal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(64), dp(64));
    size.gravity = Gravity.START;
    summary.addView(seal, size);
    heading(summary, getString(R.string.student_tour_score,
        model.tour.score(model.answers), model.tour.quiz.size()));
    body(summary, getString(R.string.student_tour_disclosure));
    historyStatus = body(summary, "");
    historyStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    retrySave = button(summary, R.string.student_tour_history_retry, false, model::recordResult);
    showHistory(model.history.getValue());
    for (int index = 0; index < model.tour.quiz.size(); index++) {
      StudentTourCatalog.Question question = model.tour.quiz.get(index);
      LinearLayout explanation = card(content);
      heading(explanation, question.question);
      body(explanation, getString(R.string.student_tour_quiz_your_answer,
          question.options.get(model.answers[index])));
      body(explanation, getString(R.string.student_tour_quiz_correct_answer,
          question.options.get(question.answerIndex)));
      body(explanation, question.explanation);
    }
    button(content, R.string.student_tour_review, true, this::review);
    button(content, R.string.student_tour_retry_quiz, false, () -> {
      model.retryQuiz();
      render();
    });
    button(content, R.string.student_tour_choose_other, false, this::chooseOther);
    button(content, R.string.student_tour_close, false, this::finish);
  }

  private void showHistory(StudentTourViewModel.History state) {
    if (historyStatus == null || state == null) return;
    if (officeMyPage != null) {
      if (!model.ownerStillCurrent()) {
        finish();
        return;
      }
      int message = R.string.software_office_mission_unavailable;
      if (state == StudentTourViewModel.History.PENDING) {
        message = R.string.software_office_mission_pending;
      } else if (state == StudentTourViewModel.History.SAVED) {
        message = model.replayCompleted ? R.string.software_replay_finished : R.string.software_office_mission_saved;
      } else if (state == StudentTourViewModel.History.FAILED) {
        message = R.string.software_office_mission_failed;
      }
      historyStatus.setText(message);
      boolean saved = state == StudentTourViewModel.History.SAVED;
      officeStamp.setVisibility(saved ? View.VISIBLE : View.GONE);
      officeMyPage.setVisibility(saved ? View.VISIBLE : View.GONE);
      officeReplay.setVisibility(saved ? View.VISIBLE : View.GONE);
      retrySave.setVisibility(state == StudentTourViewModel.History.FAILED ? View.VISIBLE : View.GONE);
      return;
    }
    int message = R.string.student_tour_history_unavailable;
    if (state == StudentTourViewModel.History.PENDING) message = R.string.student_tour_history_pending;
    if (state == StudentTourViewModel.History.SAVED) message = R.string.student_tour_history_saved;
    if (state == StudentTourViewModel.History.FAILED) message = R.string.student_tour_history_failed;
    historyStatus.setText(message);
    retrySave.setVisibility(state == StudentTourViewModel.History.FAILED ? View.VISIBLE : View.GONE);
  }

  private void openSource(String url) {
    try {
      startActivity(CampusWebActivity.intent(this, url));
    } catch (ActivityNotFoundException | SecurityException exception) {
      Toast.makeText(this, R.string.student_tour_source_unavailable, Toast.LENGTH_LONG).show();
    }
  }

  private void select(LinearLayout parent, List<String> labels, int current, String tagPrefix,
      IntConsumer selected) {
    RadioGroup group = new RadioGroup(this);
    group.setOrientation(RadioGroup.VERTICAL);
    group.setSaveEnabled(false);
    int[] ids = new int[labels.size()];
    int checked = ContextCompat.getColor(this, R.color.game_reskin_link);
    int unchecked = ContextCompat.getColor(this, R.color.game_reskin_muted);
    ColorStateList tint = new ColorStateList(
        new int[][] {{android.R.attr.state_checked}, {}}, new int[] {checked, unchecked});
    for (int index = 0; index < labels.size(); index++) {
      AppCompatRadioButton option = new AppCompatRadioButton(this);
      option.setId(View.generateViewId());
      ids[index] = option.getId();
      option.setTag(tagPrefix + index);
      option.setSaveEnabled(false);
      option.setText(labels.get(index));
      option.setTextSize(16);
      option.setTextColor(ContextCompat.getColor(this, R.color.game_color_text));
      option.setButtonTintList(tint);
      option.setMinHeight(dp(48));
      option.setGravity(Gravity.CENTER_VERTICAL);
      option.setPaddingRelative(dp(4), dp(8), dp(10), dp(8));
      option.setCompoundDrawablePadding(dp(8));
      RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      group.addView(option, params);
    }
    if (current >= 0) group.check(ids[current]);
    group.setOnCheckedChangeListener((ignored, id) -> {
      for (int index = 0; index < ids.length; index++) {
        if (ids[index] == id) {
          selected.accept(index);
          return;
        }
      }
    });
    parent.addView(group);
  }

  private void hero(String title, String subtitle, boolean showCharacter) {
    LinearLayout hero = (LinearLayout) getLayoutInflater()
        .inflate(R.layout.game_student_tour_hero, content, false);
    View character = hero.findViewById(R.id.game_student_tour_character);
    character.setVisibility(showCharacter ? View.VISIBLE : View.GONE);
    TextView heading = hero.findViewById(R.id.game_student_tour_title);
    heading.setText(title);
    ViewCompat.setAccessibilityHeading(heading, true);
    ((TextView) hero.findViewById(R.id.game_student_tour_subtitle)).setText(subtitle);
    content.addView(hero);
  }

  private LinearLayout card(LinearLayout parent) {
    LinearLayout card = new ArtworkGlassLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    int padding = dp(16);
    card.setPadding(padding, padding, padding, padding);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.topMargin = dp(12);
    parent.addView(card, params);
    return card;
  }

  private void heading(LinearLayout parent, String caption) {
    TextView text = new TextView(this);
    text.setText(caption);
    text.setTextColor(ContextCompat.getColor(this, R.color.game_color_text));
    text.setTextSize(19);
    text.setTypeface(null, Typeface.BOLD);
    ViewCompat.setAccessibilityHeading(text, true);
    parent.addView(text);
  }

  private TextView body(LinearLayout parent, String caption) {
    TextView text = new TextView(this);
    text.setText(caption);
    styleBody(text);
    parent.addView(text);
    return text;
  }

  private void styleBody(TextView text) {
    text.setTextSize(16);
    text.setTextColor(ContextCompat.getColor(this, R.color.game_reskin_muted));
    text.setPadding(0, dp(8), 0, dp(2));
    text.setLineSpacing(dp(2), 1f);
  }

  private MaterialButton button(LinearLayout parent, int label, boolean primary, Runnable click) {
    return button(parent, getString(label), primary, click);
  }

  private MaterialButton button(LinearLayout parent, String label, boolean primary, Runnable click) {
    MaterialButton button = (MaterialButton) getLayoutInflater().inflate(primary
        ? R.layout.game_student_tour_primary : R.layout.game_student_tour_secondary, parent, false);
    button.setText(label);
    button.setOnClickListener(ignored -> click.run());
    parent.addView(button);
    return button;
  }

  private void move(StudentTourViewModel.Page target) {
    model.page = target;
    render();
  }

  private void chooseOther() {
    model.chooseDepartment();
    render();
  }

  private void review() {
    model.section = 0;
    move(StudentTourViewModel.Page.DESK);
  }

  private void back() {
    if (!ready || model.page == StudentTourViewModel.Page.CHOOSER) {
      finish();
      return;
    }
    switch (model.page) {
      case INTRO:
        if (model.directEntry) finish();
        else chooseOther();
        break;
      case KANGRIN:
        if (model.caption == 0) move(StudentTourViewModel.Page.INTRO);
        else {
          model.caption--;
          render();
        }
        break;
      case DISCOVERY:
        move(StudentTourViewModel.Page.INTRO);
        break;
      case DESK:
        if (model.section == 0) move(StudentTourViewModel.Page.INTRO);
        else {
          model.section--;
          render();
        }
        break;
      case QUIZ:
        if (model.question == 0) review();
        else {
          model.question--;
          render();
        }
        break;
      case RESULT:
        review();
        break;
      case OFFICE_FIND:
        hideOfficeKeyboard();
        move(StudentTourViewModel.Page.INTRO);
        break;
      case OFFICE_CONFIRMED:
        finish();
        break;
      default:
        throw new AssertionError(model.page);
    }
  }

  private int dp(int size) {
    return Math.round(size * getResources().getDisplayMetrics().density);
  }
}
