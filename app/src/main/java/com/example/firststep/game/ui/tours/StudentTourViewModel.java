package com.example.firststep.game.ui.tours;

import android.app.Application;
import android.os.Bundle;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.StudentLearningHistory;
import com.example.firststep.game.content.AssetStudentTours;
import com.example.firststep.game.content.StudentTourCatalog;
import java.io.IOException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StudentTourViewModel extends AndroidViewModel {
  enum Screen { OVERVIEW, DESTINATION, RESOURCES, LEARNING, FIELD_INTRO }
  enum Page { CHOOSER, INTRO, KANGRIN, DISCOVERY, DESK, QUIZ, RESULT, OFFICE_FIND, OFFICE_CONFIRMED }
  enum History { UNAVAILABLE, READY, PENDING, SAVED, FAILED }

  final MutableLiveData<Boolean> loaded = new MutableLiveData<>();
  final MutableLiveData<History> history = new MutableLiveData<>(History.UNAVAILABLE);
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private StudentLearningHistory.Recording recording;
  StudentTourCatalog catalog;
  StudentTourCatalog.Tour tour;
  Page page = Page.CHOOSER;
  int section;
  int question;
  int caption;
  boolean discovered;
  int[] observations = new int[0];
  int[] answers = new int[0];
  boolean directEntry;
  private boolean usesOnlineDraft;
  private boolean softwareFieldVisit;
  private SoftwareFieldJourney fieldJourney;
  boolean replayCompleted;
  String officeAnswer = "";
  boolean officeAnswerRejected;
  int officeHintLevel;
  private boolean submitted;
  private boolean initialized;

  public StudentTourViewModel(@NonNull Application application) {
    super(application);
  }

  void initialize(String initialDepartment, Bundle saved, Screen screen, SoftwareFieldJourney fieldJourney) {
    if (initialized) return;
    initialized = true;
    this.fieldJourney = fieldJourney;
    usesOnlineDraft = screen == Screen.LEARNING;
    softwareFieldVisit = screen == Screen.FIELD_INTRO
        && StudentTourCatalog.departmentNameForId("software").equals(initialDepartment);
    String savedOwner = saved == null ? null : saved.getString("history_owner");
    StudentLearningHistory store = (usesOnlineDraft || softwareFieldVisit)
        ? learningHistory() : null;
    if (store != null) {
      if (saved == null) recording = store.begin();
      else if (savedOwner != null) recording = store.begin(savedOwner);
    }
    // A saved Activity state is scoped to the account that created it.
    if (saved != null && saved.getString("history_owner") != null && recording == null) {
      saved = null;
      initialDepartment = null;
    }
    history.setValue(recording == null ? History.UNAVAILABLE : History.READY);
    worker.execute(() -> {
      try {
        catalog = AssetStudentTours.load(getApplication());
        loaded.postValue(true);
      } catch (IOException invalid) {
        Log.w("StudentTour", "Bundled tour catalog unavailable", invalid);
        loaded.postValue(false);
      }
    });
    pendingDepartment = initialDepartment;
    pendingState = saved;
    if (usesOnlineDraft && saved == null && recording != null
        && StudentTourCatalog.departmentNameForId("software").equals(initialDepartment)) {
      pendingState = StudentTourDraft.read(getApplication(), recording.sessionKey());
      pendingDirectDraft = pendingState != null;
    }
  }

  private String pendingDepartment;
  private Bundle pendingState;
  private boolean pendingDirectDraft;
  private boolean routeRestored;

  void restoreRoute() {
    if (routeRestored) return;
    routeRestored = true;
    Bundle saved = pendingState;
    String name = softwareFieldVisit || saved == null ? pendingDepartment : saved.getString("department");
    pendingDepartment = null;
    pendingState = null;
    StudentTourCatalog.Tour selected = catalog.byName(name);
    if (selected == null) return;
    resetTour(selected);
    directEntry = pendingDirectDraft || saved == null || saved.getBoolean("direct_entry");
    pendingDirectDraft = false;
    if (softwareFieldVisit) {
      directEntry = true;
      restoreOfficeVisit(saved);
      if (fieldJourney.stage() == SoftwareFieldJourney.Stage.COMPLETE) {
        page = Page.OFFICE_CONFIRMED;
        history.setValue(History.SAVED);
      } else if (saved == null && recording != null
          && SoftwareFieldJourney.stage(getApplication()) == SoftwareFieldJourney.Stage.OFFICE) {
        page = Page.OFFICE_FIND;
      }
      return;
    }
    if (saved == null) return;
    submitted = saved.getBoolean("submitted");
    discovered = saved.getBoolean("discovered");
    section = validPosition(saved.getInt("section"), tour.sections.size());
    question = validPosition(saved.getInt("question"), tour.quiz.size());
    caption = validPosition(saved.getInt("caption"), captionCount());
    int[] savedObservations = saved.getIntArray("observations");
    if (savedObservations != null && savedObservations.length == observations.length) {
      for (int index = 0; index < observations.length; index++) {
        observations[index] = validSelection(savedObservations[index],
            tour.sections.get(index).observations.size());
      }
    }
    int[] savedAnswers = saved.getIntArray("answers");
    if (savedAnswers != null && savedAnswers.length == answers.length) {
      for (int index = 0; index < answers.length; index++) {
        answers[index] = validSelection(savedAnswers[index], tour.quiz.get(index).options.size());
      }
    }
    page = Page.valueOf(saved.getString("page", Page.INTRO.name()));
    if (page == Page.RESULT && !tour.hasAllAnswers(answers)) page = Page.QUIZ;
    if (page == Page.RESULT && recording != null) {
      History previous = History.valueOf(saved.getString("history_state", History.READY.name()));
      history.setValue(previous == History.SAVED ? History.SAVED : History.FAILED);
    }
  }

  void save(Bundle out) {
    if (!routeRestored) {
      if (pendingState != null) out.putAll(pendingState);
      else out.putString("department", pendingDepartment);
      if (pendingDirectDraft || (pendingState == null && pendingDepartment != null)) out.putBoolean("direct_entry", true);
      if (recording != null) out.putString("history_owner", recording.sessionKey());
      else out.remove("history_owner");
      return;
    }
    out.putString("department", tour == null ? null : tour.name);
    if (softwareFieldVisit) {
      out.putString("office_page", page.name());
      out.putInt("office_hint", officeHintLevel);
      out.putString("office_answer", officeAnswer);
      out.putBoolean("office_answer_rejected", officeAnswerRejected);
      if (recording != null) out.putString("history_owner", recording.sessionKey());
      out.putBoolean("replay_completed", replayCompleted);
      out.putBoolean("office_saved", history.getValue() == History.SAVED);
      return;
    }
    out.putString("page", page.name());
    out.putInt("section", section);
    out.putInt("question", question);
    out.putInt("caption", caption);
    out.putIntArray("observations", observations);
    out.putIntArray("answers", answers);
    out.putBoolean("direct_entry", directEntry);
    out.putBoolean("submitted", submitted);
    out.putBoolean("discovered", discovered);
    out.putString("history_state", history.getValue().name());
    if (recording != null) out.putString("history_owner", recording.sessionKey());
  }

  void open(StudentTourCatalog.Tour selected) {
    Bundle draft = usesOnlineDraft && recording != null && "software".equals(selected.id)
        ? StudentTourDraft.read(getApplication(), recording.sessionKey()) : null;
    if (draft != null) {
      pendingState = draft;
      routeRestored = false;
      restoreRoute();
      directEntry = false;
    } else {
      resetTour(selected);
    }
  }

  private void resetTour(StudentTourCatalog.Tour selected) {
    tour = selected;
    section = 0;
    question = 0;
    caption = 0;
    discovered = false;
    observations = new int[tour.sections.size()];
    answers = new int[tour.quiz.size()];
    Arrays.fill(observations, -1);
    Arrays.fill(answers, -1);
    submitted = false;
    page = Page.INTRO;
    resetHistory();
  }

  void chooseDepartment() {
    tour = null;
    directEntry = false;
    page = Page.CHOOSER;
    resetHistory();
  }

  void beginKangrin() {
    caption = 0;
    page = Page.KANGRIN;
  }

  int captionCount() {
    return tour.sections.size() + 1;
  }

  void chooseObservation(int choice) {
    observations[section] = validSelection(choice, tour.sections.get(section).observations.size());
  }

  void answer(int choice) {
    answers[question] = validSelection(choice, tour.quiz.get(question).options.size());
  }

  void retryQuiz() {
    Arrays.fill(answers, -1);
    submitted = false;
    question = 0;
    page = Page.QUIZ;
    resetHistory();
  }

  void beginQuiz() {
    if (submitted) retryQuiz();
    else {
      question = 0;
      page = Page.QUIZ;
    }
  }

  void complete() {
    if (softwareFieldVisit || page != Page.QUIZ || !tour.hasAllAnswers(answers)) return;
    page = Page.RESULT;
    submitted = true;
    if (usesOnlineDraft && "software".equals(tour.id)) StudentTourDraft.clear(getApplication(), recording);
    recordResult();
  }

  boolean ownerStillCurrent() {
    return (fieldJourney == null || fieldJourney.isCurrent()) && (recording == null || recording.isCurrent());
  }

  private StudentLearningHistory learningHistory() {
    return H07VariantFactory.create(getApplication()).learningHistory().orElse(null);
  }

  void persistDraft() {
    if (!usesOnlineDraft || recording == null || !routeRestored || tour == null || !"software".equals(tour.id) || submitted
        || page == Page.RESULT || page == Page.CHOOSER) return;
    Bundle state = new Bundle();
    save(state);
    StudentTourDraft.write(getApplication(), recording, state);
  }

  void recordResult() {
    if (softwareFieldVisit || recording == null || page != Page.RESULT || history.getValue() == History.PENDING
        || history.getValue() == History.SAVED) return;
    final long request = ++recordRequest;
    history.setValue(History.PENDING);
    recording.complete(tour.id, StudentTourCatalog.VERSION, tour.score(answers), answers.length,
        saved -> {
          if (request == recordRequest) history.setValue(saved ? History.SAVED : History.FAILED);
        });
  }

  private void restoreOfficeVisit(Bundle saved) {
    if (saved == null) return;
    replayCompleted = saved.getBoolean("replay_completed");
    officeHintLevel = Math.max(0, Math.min(2, saved.getInt("office_hint")));
    String previousPage = saved.getString("office_page");
    if (Page.OFFICE_FIND.name().equals(previousPage)) {
      page = Page.OFFICE_FIND;
      officeAnswer = saved.getString("office_answer", "");
      officeAnswerRejected = saved.getBoolean("office_answer_rejected");
    } else if (Page.OFFICE_CONFIRMED.name().equals(previousPage)) {
      page = Page.OFFICE_CONFIRMED;
      if (recording != null) {
        history.setValue(saved.getBoolean("office_saved") ? History.SAVED : History.FAILED);
      }
    }
  }

  void confirmOfficeVisit() {
    if (!softwareFieldVisit || page != Page.OFFICE_FIND || !ownerStillCurrent()) return;
    String room = Normalizer.normalize(officeAnswer, Normalizer.Form.NFKC).trim()
        .replace('–', '-').replace('—', '-').replace('−', '-');
    if (!room.matches("(151\\s*-\\s*)?104(\\s*호)?")) {
      officeAnswerRejected = true;
      return;
    }
    page = Page.OFFICE_CONFIRMED;
    officeAnswer = "";
    officeAnswerRejected = false;
    recordOfficeVisit();
  }

  void recordOfficeVisit() {
    if (!softwareFieldVisit || page != Page.OFFICE_CONFIRMED
        || history.getValue() == History.PENDING || history.getValue() == History.SAVED) return;
    if (recording == null || !ownerStillCurrent()) {
      history.setValue(History.UNAVAILABLE);
      return;
    }
    if (fieldJourney.isReplay()) {
      replayCompleted = fieldJourney.finishReplay();
      history.setValue(replayCompleted ? History.SAVED : History.FAILED);
      return;
    }
    long request = ++recordRequest;
    history.setValue(History.PENDING);
    recording.completeSoftwareOfficeVisit(saved -> {
      if (request == recordRequest) history.setValue(saved && ownerStillCurrent()
          ? History.SAVED : History.FAILED);
    });
  }

  private long recordRequest;

  private void resetHistory() {
    recordRequest++;
    history.setValue(recording == null ? History.UNAVAILABLE : History.READY);
  }

  private static int validPosition(int index, int size) {
    return Math.max(0, Math.min(index, size - 1));
  }

  private static int validSelection(int index, int size) {
    return index >= 0 && index < size ? index : -1;
  }

  @Override
  protected void onCleared() {
    worker.shutdownNow();
  }
}
