package com.example.firststep.game.ui.identity;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.SystemClock;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.game.auth.Profile;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.auth.ProfilePort;
import com.example.firststep.game.composition.home.entry.LocalCampusChoices;
import com.example.firststep.game.composition.identity.IdentityRuntime;
import com.example.firststep.game.content.academic.AcademicCatalog;
import com.example.firststep.game.presentation.home.entry.CampusChoice;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Synthetic loaders and isolated preferences; no Firebase, accounts, device permissions or user data. */
@RunWith(AndroidJUnit4.class)
public final class AcademicSelectionViewModelTest {
  private static final class IsolatedContext extends ContextWrapper {
    private final String preferences = "picker_model_" + UUID.randomUUID();
    IsolatedContext() { super(ApplicationProvider.getApplicationContext()); }
    @Override public Context getApplicationContext() { return this; }
    @Override public SharedPreferences getSharedPreferences(String name, int mode) {
      return super.getSharedPreferences(preferences, mode);
    }
  }

  private static AcademicCatalog fixture() {
    return new AcademicCatalog(Arrays.asList(
        new AcademicCatalog.Group(CampusChoice.SOFTWARE_COLLEGE,
            Collections.singletonList(CampusChoice.SOFTWARE_DEPARTMENT)),
        new AcademicCatalog.Group(CampusChoice.KOREAN_COLLEGE,
            Collections.singletonList(CampusChoice.KOREAN_DEPARTMENT))));
  }

  private static IdentityRuntime runtime() {
    return new IdentityRuntime() {
      public AuthPort auth() { return new AuthPort() {
        public boolean isConfigured() { return false; }
        public String currentUid() { throw new AssertionError("No auth access expected"); }
        public Subscription observe(AuthObserver observer) { throw new AssertionError("No auth observation expected"); }
        public void signIn(boolean reselect, Completion cb) { throw new AssertionError("No sign-in expected"); }
        public void signOut(Completion cb) { throw new AssertionError("No sign-out expected"); }
      }; }
      public ProfilePort profiles() { return new ProfilePort() {
        public void load(String uid, ProfileCallback cb) { throw new AssertionError("No profile load expected"); }
        public void save(String uid, Profile profile, AuthPort.Completion cb) { throw new AssertionError("No profile save expected"); }
      }; }
      public Kind kind() { return Kind.FAKE; }
      public void attach(android.app.Activity activity) {}
      public void detach(android.app.Activity activity) {}
      public void close() {}
    };
  }

  private static <T> T main(Callable<T> action) throws Exception {
    FutureTask<T> task = new FutureTask<>(action);
    InstrumentationRegistry.getInstrumentation().runOnMainSync(task);
    return task.get();
  }

  private static void await(BooleanSupplier condition) throws Exception {
    long deadline = SystemClock.elapsedRealtime() + 5000;
    do {
      if (main(condition::getAsBoolean)) return;
      SystemClock.sleep(25);
    } while (SystemClock.elapsedRealtime() < deadline);
    fail("Expected model state was not published");
  }

  @Test public void onlyExplicitValidSaveCanonicalizesTheLegacyPair() throws Exception {
    IsolatedContext context = new IsolatedContext();
    LocalCampusChoices store = new LocalCampusChoices(context);
    Profile profile = new Profile("Synthetic guest", "00023", CampusChoice.SOFTWARE_DEPARTMENT);
    CampusChoice legacy = new CampusChoice(CampusChoice.LEGACY_SOFTWARE_COLLEGE,
        CampusChoice.SOFTWARE_DEPARTMENT);
    assertTrue(store.saveGuest(profile, legacy));
    IdentityViewModel model = main(() -> new IdentityViewModel(runtime(), context,
        AcademicSelectionViewModelTest::fixture));
    try {
      main(() -> { model.selectOwner(null); return null; });
      await(() -> model.catalog != null && model.localReady);
      assertEquals(legacy, store.load(null));
      main(() -> {
        assertEquals(CampusChoice.SOFTWARE_COLLEGE, model.displayChoice(profile).getCollege());
        model.collegeDraft = CampusChoice.KOREAN_COLLEGE;
        assertFalse(model.validSelection(profile));
        assertFalse(model.saveLocal(profile, new CampusChoice(CampusChoice.KOREAN_COLLEGE,
            profile.getDepartment())));
        return null;
      });
      assertEquals(legacy, store.load(null));
      main(() -> {
        model.collegeDraft = CampusChoice.LEGACY_SOFTWARE_COLLEGE;
        assertTrue(model.saveLocal(profile, model.displayChoice(profile)));
        return null;
      });
      await(() -> !model.localBusy);
      assertEquals(legacy.canonical(), store.load(null));
      assertEquals(profile, store.loadGuestProfile());
    } finally { main(() -> { model.onCleared(); return null; }); }
  }

  @Test public void errorAndEmptyCatalogBlockSavesAndCanBeRetried() throws Exception {
    AtomicInteger calls = new AtomicInteger();
    IdentityViewModel model = main(() -> new IdentityViewModel(runtime(),
        new IsolatedContext(), () -> {
          int call = calls.incrementAndGet();
          if (call == 1) throw new java.io.IOException("Simulated catalog read failure");
          if (call == 2) return new AcademicCatalog(Collections.emptyList());
          return fixture();
        }));
    Profile empty = new Profile("", "", "");
    try {
      main(() -> { model.selectOwner(null); return null; });
      await(() -> model.catalogFailed && model.localReady);
      main(() -> {
        assertFalse(model.validSelection(empty));
        assertFalse(model.saveLocal(empty, new CampusChoice("", "")));
        model.loadCatalog();
        return null;
      });
      await(() -> !model.catalogLoading && model.catalog != null && model.catalog.groups().isEmpty());
      main(() -> { assertFalse(model.validSelection(empty)); model.loadCatalog(); return null; });
      await(() -> !model.catalogLoading && model.catalog != null && !model.catalog.groups().isEmpty());
      main(() -> { assertFalse(model.catalogFailed); assertTrue(model.validSelection(empty)); return null; });
    } finally { main(() -> { model.onCleared(); return null; }); }
  }

  @Test public void ownerSwitchDropsUnsavedPickerDraftWithoutMigratingAnySelection() throws Exception {
    IsolatedContext context = new IsolatedContext();
    LocalCampusChoices store = new LocalCampusChoices(context);
    CampusChoice saved = new CampusChoice(CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
    assertTrue(store.save("synthetic-owner-A", saved));
    Map<String, ?> before = context.getSharedPreferences("ignored", 0).getAll();
    IdentityViewModel model = main(() -> new IdentityViewModel(runtime(), context,
        AcademicSelectionViewModelTest::fixture));
    try {
      main(() -> { model.selectOwner("synthetic-owner-A"); return null; });
      await(() -> model.localReady && "synthetic-owner-A".equals(model.localUid));
      main(() -> {
        model.collegeDraft = CampusChoice.KOREAN_COLLEGE;
        model.selectOwner("synthetic-owner-B");
        assertEquals("", model.collegeDraft);
        assertEquals(new CampusChoice("", ""), model.choice);
        return null;
      });
      await(() -> model.localReady && "synthetic-owner-B".equals(model.localUid));
      assertEquals(saved, store.load("synthetic-owner-A"));
      assertEquals(new CampusChoice("", ""), store.load("synthetic-owner-B"));
      assertEquals(new CampusChoice("", ""), store.load(null));
      assertEquals(before, context.getSharedPreferences("ignored", 0).getAll());
    } finally { main(() -> { model.onCleared(); return null; }); }
  }
}
