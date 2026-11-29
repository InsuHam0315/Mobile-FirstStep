package com.example.firststep.game.ui.identity;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.example.firststep.game.auth.Profile;
import com.example.firststep.game.auth.SessionController;
import com.example.firststep.game.content.academic.AcademicCatalog;
import com.example.firststep.game.content.academic.AcademicCatalogRepository;
import com.example.firststep.game.composition.identity.IdentityRuntime;
import com.example.firststep.game.composition.home.entry.LocalCampusChoices;
import com.example.firststep.game.presentation.home.entry.CampusChoice;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Retains identity drafts and explicit local selection; neither promotes local progress. */
public final class IdentityViewModel extends ViewModel {
  interface CatalogLoader { AcademicCatalog load() throws java.io.IOException; }
  final IdentityRuntime runtime;
  final SessionController controller;
  final MutableLiveData<Integer> localChanges = new MutableLiveData<>(0);
  private final LocalCampusChoices choices;
  private final CatalogLoader catalogs;
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  private boolean scoped, closed;
  private long generation;
  private final AtomicInteger pendingWrites = new AtomicInteger();
  String localUid, collegeDraft = "";
  Profile guestDraft = new Profile("", "", "");
  CampusChoice choice = new CampusChoice("", "");
  boolean localReady, localBusy, localFailed, localSaved;
  AcademicCatalog catalog;
  boolean catalogLoading, catalogFailed;

  IdentityViewModel(IdentityRuntime runtime, Context context) {
    this(runtime, context, new AcademicCatalogRepository(context)::load);
  }

  IdentityViewModel(IdentityRuntime runtime, Context context, CatalogLoader catalogs) {
    this.runtime = runtime;
    controller = new SessionController(runtime.auth(), runtime.profiles(), runtime.confirmedOwnerObserver());
    choices = new LocalCampusChoices(context);
    this.catalogs = Objects.requireNonNull(catalogs);
    loadCatalog();
  }

  void loadCatalog() {
    if (catalogLoading || closed) return;
    catalogLoading = true;
    catalogFailed = false;
    worker.execute(() -> {
      AcademicCatalog loaded;
      try { loaded = catalogs.load(); }
      catch (java.io.IOException | RuntimeException unavailable) { loaded = null; }
      final AcademicCatalog result = loaded;
      main.post(() -> {
        if (closed) return;
        catalog = result;
        catalogLoading = false;
        catalogFailed = result == null;
        changed();
      });
    });
    changed();
  }

  CampusChoice displayChoice(Profile profile) {
    return new CampusChoice(displayCollege(profile), profile.getDepartment());
  }

  String displayCollege(Profile profile) {
    return CampusChoice.LEGACY_SOFTWARE_COLLEGE.equals(collegeDraft)
        && CampusChoice.SOFTWARE_DEPARTMENT.equals(profile.getDepartment())
        ? CampusChoice.SOFTWARE_COLLEGE : collegeDraft;
  }

  boolean validSelection(Profile profile) {
    if (catalogLoading || catalog == null || catalog.groups().isEmpty()
        || collegeDraft.length() > CampusChoice.MAX_LENGTH
        || profile.getDepartment().length() > CampusChoice.MAX_LENGTH) return false;
    CampusChoice selected = displayChoice(profile);
    return selected.getCollege().isEmpty() && selected.getDepartment().isEmpty()
        || catalog.contains(selected.getCollege(), selected.getDepartment());
  }

  void selectOwner(String uid) {
    if (scoped && Objects.equals(uid, localUid)) return;
    scoped = true;
    localUid = uid;
    final long token = ++generation;
    localReady = localBusy = localFailed = localSaved = false;
    choice = new CampusChoice("", "");
    collegeDraft = "";
    guestDraft = new Profile("", "", "");
    worker.execute(() -> {
      CampusChoice loaded = null;
      Profile guest = null;
      try {
        loaded = choices.load(uid);
        if (uid == null) guest = choices.loadGuestProfile();
      } catch (RuntimeException unavailable) { loaded = null; /* Preserve invalid existing data. */ }
      final CampusChoice selected = loaded;
      final Profile profile = guest;
      main.post(() -> {
        if (closed || token != generation) return;
        localReady = selected != null;
        localFailed = !localReady;
        if (localReady) {
          choice = selected;
          collegeDraft = selected.getCollege();
          if (profile != null) guestDraft = profile;
        }
        changed();
      });
    });
  }

  boolean saveLocal(Profile profile, CampusChoice selected) {
    if (!localReady || localBusy || !validSelection(profile)) return false;
    CampusChoice canonical = selected.canonical();
    if (!canonical.equals(displayChoice(profile))) return false;
    final String owner = localUid;
    final long token = generation;
    localBusy = true;
    localFailed = localSaved = false;
    pendingWrites.incrementAndGet();
    worker.execute(() -> {
      boolean saved;
      try {
        saved = owner == null ? choices.saveGuest(profile, canonical) : choices.save(owner, canonical);
      } catch (RuntimeException unavailable) { saved = false; }
      finally { pendingWrites.decrementAndGet(); }
      final boolean success = saved;
      main.post(() -> {
        if (closed || token != generation || !Objects.equals(owner, localUid)) return;
        localBusy = false;
        localFailed = !success;
        localSaved = success;
        if (success) {
          choice = canonical;
          collegeDraft = canonical.getCollege();
        }
        changed();
      });
    });
    changed();
    return true;
  }

  private void changed() { localChanges.setValue(localChanges.getValue() + 1); }

  boolean hasPendingLocalWrites() { return pendingWrites.get() != 0; }

  @Override protected void onCleared() {
    closed = true;
    ++generation;
    worker.shutdown();
    controller.pause();
    runtime.close();
  }
}
