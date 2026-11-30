package com.example.firststep.game.identity;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static org.junit.Assert.*;

import android.app.Instrumentation;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import com.example.firststep.CampusWebActivity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.R;
import com.example.firststep.game.auth.*;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.presentation.home.entry.CampusChoice;
import com.example.firststep.game.tours.CampusJourneyStore;
import com.example.firststep.game.ui.tours.CommonLibraryActivity;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import com.example.firststep.game.ui.identity.IdentityActivity;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.io.File;
import java.io.FileOutputStream;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class IdentityFakeSmokeTest {
  private final FakeIdentityRuntime fake = new FakeIdentityRuntime();
  private SharedPreferences prefs;
  private Map<String, ?> original;
  private IdentityActivity launched;
  private static Profile profile(String name) { return new Profile(name, "00123", CampusChoice.SOFTWARE_DEPARTMENT); }
  private static void main(Runnable r) { InstrumentationRegistry.getInstrumentation().runOnMainSync(r); }

  @Before public void setup() {
    Context c = ApplicationProvider.getApplicationContext();
    prefs = c.getSharedPreferences("local_campus_choices", Context.MODE_PRIVATE);
    original = new HashMap<>(prefs.getAll());
    assertTrue(prefs.edit().clear().commit());
    main(() -> H07VariantFactory.setTestFactory(() -> fake));
  }
  @After public void reset() {
    long deadline = SystemClock.elapsedRealtime() + 5000;
    while (launched != null && launched.hasPendingLocalWritesForTest()
        && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(40);
    assertFalse("Local writes must finish before restoring the preference snapshot",
        launched != null && launched.hasPendingLocalWritesForTest());
    main(() -> H07VariantFactory.setTestFactory(null));
    SharedPreferences.Editor e = prefs.edit().clear();
    for (Map.Entry<String, ?> entry : original.entrySet()) {
      Object v = entry.getValue(); String k = entry.getKey();
      if (v instanceof String) e.putString(k, (String) v);
      else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
      else if (v instanceof Integer) e.putInt(k, (Integer) v);
      else if (v instanceof Long) e.putLong(k, (Long) v);
      else if (v instanceof Float) e.putFloat(k, (Float) v);
      else if (v instanceof java.util.Set) {
        @SuppressWarnings("unchecked") java.util.Set<String> set = (java.util.Set<String>) v;
        e.putStringSet(k, set);
      }
    }
    assertTrue(e.commit());
  }
  private ActivityScenario<IdentityActivity> launch() {
    ActivityScenario<IdentityActivity> screen = ActivityScenario.launch(
        new Intent(ApplicationProvider.getApplicationContext(), IdentityActivity.class));
    screen.onActivity(a -> launched = a);
    String orientation = InstrumentationRegistry.getArguments().getString("h07Orientation");
    if (orientation != null) {
      int expected = Integer.parseInt(orientation);
      assertTrue(expected == 1 || expected == 2);
      screen.onActivity(a -> a.setRequestedOrientation(expected == 2
          ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
          : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
      long end = SystemClock.elapsedRealtime() + 5000;
      int[] actual = {0};
      do {
        screen.onActivity(a -> actual[0] = a.getResources().getConfiguration().orientation);
        if (actual[0] == expected) break;
        SystemClock.sleep(40);
      } while (SystemClock.elapsedRealtime() < end);
      assertEquals(expected, actual[0]);
    }
    String fontScale = InstrumentationRegistry.getArguments().getString("h07FontScale");
    if (fontScale != null) screen.onActivity(a -> assertEquals(Float.parseFloat(fontScale),
        a.getResources().getConfiguration().fontScale, 0.01f));
    return screen;
  }
  private static ViewAction reveal() {
    return new ViewAction() {
      public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
      public String getDescription() { return "reveal reachable shell control"; }
      public void perform(UiController ui, View v) {
        ViewParent p = v.getParent();
        while (p != null && !(p instanceof ScrollView)) p = p.getParent();
        if (p instanceof ScrollView) {
          ScrollView s = (ScrollView) p; Rect r = new Rect(); v.getDrawingRect(r);
          s.offsetDescendantRectToMyCoords(v, r);
          s.scrollTo(0, Math.max(0, r.centerY() - s.getHeight() / 2));
          ui.loopMainThreadForAtLeast(150);
        }
        assertTrue(isDisplayingAtLeast(90).matches(v));
      }
    };
  }
  private static void tap(int id) { onView(withId(id)).perform(reveal(), click()); }
  private static <T extends Activity> T awaitFocusedActivity(Class<T> type, int expectedView) {
    long deadline = SystemClock.elapsedRealtime() + 10000;
    AtomicReference<T> focused = new AtomicReference<>();
    do {
      main(() -> {
        for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(Stage.RESUMED)) {
          if (!type.isInstance(activity) || activity.isFinishing() || activity.isDestroyed()) continue;
          View decor = activity.getWindow().getDecorView();
          View target = activity.findViewById(expectedView);
          if (decor.isShown() && decor.hasWindowFocus() && target != null && target.isShown()) {
            focused.set(type.cast(activity));
            break;
          }
        }
      });
      if (focused.get() != null) return focused.get();
      SystemClock.sleep(40);
    } while (SystemClock.elapsedRealtime() < deadline);
    throw new AssertionError("Expected focused " + type.getSimpleName() + " view " + expectedView);
  }
  private static Matcher<androidx.test.espresso.Root> activityRoot(Activity activity) {
    View[] decor = {null};
    main(() -> decor[0] = activity.getWindow().getDecorView());
    return withDecorView(org.hamcrest.Matchers.is(decor[0]));
  }
  private static void tap(Activity activity, int id) {
    onView(withId(id)).inRoot(activityRoot(activity)).perform(reveal(), click());
  }
  private static void displayed(Activity activity, int id) {
    onView(withId(id)).inRoot(activityRoot(activity)).check(matches(isDisplayed()));
  }
  private static void fill(int id, String value) {
    onView(withId(id)).perform(reveal(), replaceText(value), closeSoftKeyboard());
  }
  private static void waitEnabled(ActivityScenario<IdentityActivity> screen, int id) {
    long end = SystemClock.elapsedRealtime() + 5000;
    boolean[] ready = {false};
    do {
      screen.onActivity(a -> ready[0] = a.findViewById(id).isEnabled());
      if (ready[0]) return;
      SystemClock.sleep(40);
    } while (SystemClock.elapsedRealtime() < end);
    assertTrue("control not enabled: " + id, ready[0]);
  }
  private static void waitLocalSaved(ActivityScenario<IdentityActivity> screen) {
    long deadline = SystemClock.elapsedRealtime() + 5000;
    boolean[] saved = {false};
    do {
      screen.onActivity(a -> saved[0] = !a.hasPendingLocalWritesForTest()
          && a.getString(R.string.game_main_local_saved).contentEquals(
              ((android.widget.TextView) a.findViewById(R.id.game_main_local_status)).getText()));
      if (saved[0]) return;
      SystemClock.sleep(40);
    } while (SystemClock.elapsedRealtime() < deadline);
    assertTrue("Explicit local selection save must complete", saved[0]);
  }
  private void login() {
    tap(R.id.game_identity_welcome_login);
    assertNotNull(fake.login);
    main(() -> fake.loginAs("fake-A"));
    onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed()));
  }
  private static void my() { tap(R.id.game_nav_my); }
  private static void choose(int id, String value) {
    tap(id);
    androidx.test.espresso.Espresso.onData(org.hamcrest.Matchers.is(value))
        .inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup()).perform(click());
  }
  private static void form(ActivityScenario<IdentityActivity> screen) {
    tap(R.id.game_identity_begin_edit);
    fill(R.id.game_identity_name, "Sample");
    fill(R.id.game_identity_student, "00123");
    waitEnabled(screen, R.id.game_identity_college);
    choose(R.id.game_identity_college, CampusChoice.SOFTWARE_COLLEGE);
    waitEnabled(screen, R.id.game_identity_department);
    choose(R.id.game_identity_department, CampusChoice.SOFTWARE_DEPARTMENT);
  }
  @Test public void optionalLoginAndMatchingServerConfirmation() {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      evidence("start");
      screen.onActivity(a -> {
        com.google.android.material.button.MaterialButton button =
            a.findViewById(R.id.game_identity_welcome_login);
        assertEquals("Google로 계속하기", button.getText().toString());
        assertNotNull(button.getIcon());
        assertNull(button.getIconTint());
        assertTrue(button.getHeight() >= 48 * a.getResources().getDisplayMetrics().density);
      });
      login();
      screen.onActivity(a -> assertEquals(SessionState.Stage.PROFILE_LOADING, a.stateForTest().getStage()));
      my(); main(() -> fake.serverLatest(null));
      waitEnabled(screen, R.id.game_identity_name); form(screen);
      onView(withId(R.id.game_identity_student)).check(matches(withText("00123")));
      tap(R.id.game_identity_save); waitLocalSaved(screen); main(() -> fake.saves.get(0).onResult(null));
      main(() -> fake.latestLoad().onResult(profile("Sample"), ProfilePort.Source.CACHE, null));
      screen.onActivity(a -> assertEquals(SessionState.Stage.SAVING, a.stateForTest().getStage()));
      main(() -> fake.serverLatest(profile("Different")));
      screen.onActivity(a -> assertEquals(SessionState.Stage.PENDING_FAILURE, a.stateForTest().getStage()));
      tap(R.id.game_nav_home);
      onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed()));
      my(); tap(R.id.game_identity_retry); main(() -> fake.saves.get(1).onResult(null));
      main(() -> fake.serverLatest(profile("Sample")));
      screen.onActivity(a -> assertEquals(SessionState.Stage.COMPLETE, a.stateForTest().getStage()));
      onView(withId(R.id.game_identity_begin_edit)).check(matches(isDisplayed()));
      onView(withId(R.id.game_identity_name)).check(matches(notEnabled()));
      tap(R.id.game_identity_begin_edit); waitEnabled(screen, R.id.game_identity_name);
      fill(R.id.game_identity_name, "Updated");
      tap(R.id.game_identity_save); waitLocalSaved(screen); main(() -> fake.saves.get(2).onResult(null));
      main(() -> fake.serverLatest(profile("Updated")));
      screen.onActivity(a -> assertEquals(SessionState.Stage.COMPLETE, a.stateForTest().getStage()));
      evidence("profile");
    }
  }
  private static Matcher<View> notEnabled() { return org.hamcrest.Matchers.not(isEnabled()); }

  private static void evidence(String name) {
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    instrumentation.waitForIdleSync();
    Context context = ApplicationProvider.getApplicationContext();
    File folder = new File(context.getExternalFilesDir(null), "h07-evidence");
    assertTrue(folder.isDirectory() || folder.mkdirs());
    String prefix = InstrumentationRegistry.getArguments().getString("h07EvidencePrefix", "default")
        .replaceAll("[^A-Za-z0-9_-]", "_");
    Bitmap bitmap = instrumentation.getUiAutomation().takeScreenshot();
    assertNotNull(bitmap);
    try (FileOutputStream out = new FileOutputStream(new File(folder, prefix + "-main-" + name + ".png"))) {
      assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
    } catch (java.io.IOException unavailable) { throw new AssertionError(unavailable); }
    finally { bitmap.recycle(); }
  }
  @Test public void cacheAndReadFailureNeverConfirmButBrowsingRemainsAvailable() {
    fake.uid = "fake-A";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed())); my();
      main(() -> fake.latestLoad().onResult(profile("Cached"), ProfilePort.Source.CACHE, null));
      main(() -> fake.latestLoad().onResult(null, ProfilePort.Source.SERVER, Failure.UNAVAILABLE));
      screen.onActivity(a -> { assertEquals(SessionState.Stage.PENDING_FAILURE, a.stateForTest().getStage()); assertTrue(a.stateForTest().isCached()); });
      onView(withId(R.id.game_identity_name)).check(matches(notEnabled()));
      tap(R.id.game_nav_home); onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed()));
      my(); tap(R.id.game_identity_retry); main(() -> fake.serverLatest(profile("Returning")));
      screen.onActivity(a -> assertEquals(SessionState.Stage.COMPLETE, a.stateForTest().getStage()));
      tap(R.id.game_identity_begin_edit); waitEnabled(screen, R.id.game_identity_name);
      onView(withId(R.id.game_identity_name)).check(matches(withText("Returning")));
    }
  }
  @Test public void kakaoSignInOpensHomeAndOwnerProfile() {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      tap(R.id.game_identity_welcome_kakao);
      main(() -> { fake.uid = "kakao-test-owner"; fake.kakaoLogin.onResult(null); });
      main(() -> fake.serverLatest(profile("Kakao Owner")));
      onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed()));
      my();
      onView(withId(R.id.game_identity_begin_edit)).check(matches(withText(org.hamcrest.Matchers.containsString("Kakao Owner"))));
      onView(withId(R.id.game_identity_form)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      screen.onActivity(a -> {
        View visits = a.findViewById(R.id.student_visit_history);
        View learning = a.findViewById(R.id.student_tour_history);
        assertTrue(visits.isShown() && learning.isShown());
      });
      onView(withId(R.id.student_visit_history)).check(matches(isDisplayed()));
      onView(withId(R.id.student_tour_history)).check(matches(isDisplayed()));
      evidence("my-overview");
      tap(R.id.game_identity_begin_edit);
      onView(withId(R.id.game_identity_name)).check(matches(withText("Kakao Owner")));
      androidx.test.espresso.Espresso.pressBack();
      onView(withId(R.id.my_page_overview)).check(matches(isDisplayed()));
      screen.onActivity(a -> assertEquals("kakao-test-owner", a.stateForTest().getUid()));
    }
  }

  @Test public void kakaoCollisionExplainsOriginalLogin() {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      tap(R.id.game_identity_welcome_kakao);
      main(() -> fake.kakaoLogin.onResult(Failure.ACCOUNT_COLLISION));
      onView(withId(R.id.game_main_welcome_status)).check(matches(withText(
          org.hamcrest.Matchers.containsString(screenResult(screen, R.string.game_identity_collision)))));
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
    }
  }

  private static String screenResult(ActivityScenario<IdentityActivity> screen, int id) {
    String[] result = {""}; screen.onActivity(a -> result[0] = a.getString(id)); return result[0];
  }

  @Test public void kakaoCancelRecreateAndReturnIntentStaySignedOut() {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      tap(R.id.game_identity_welcome_kakao);
      main(() -> fake.kakaoLogin.onResult(Failure.CANCELED));
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
      screen.recreate();
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
      screen.onActivity(a -> a.startActivity(IdentityActivity.tabIntent(a, true)));
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
      onView(withId(R.id.game_main_dashboard)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
    }
  }

  @Test public void canceledLoginAndFailedSaveCanRetry() {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      tap(R.id.game_identity_welcome_login); main(() -> fake.login.onResult(Failure.CANCELED));
      screen.onActivity(a -> assertEquals(Failure.CANCELED, a.stateForTest().getFailure()));
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
      tap(R.id.game_identity_welcome_login); main(() -> fake.loginAs("fake-A")); my();
      main(() -> fake.serverLatest(null)); waitEnabled(screen, R.id.game_identity_name); form(screen);
      tap(R.id.game_identity_save); waitLocalSaved(screen); main(() -> fake.saves.get(0).onResult(Failure.PERMISSION_DENIED));
      onView(withId(R.id.game_identity_student)).check(matches(withText("00123")));
      screen.onActivity(a -> assertEquals(Failure.PERMISSION_DENIED, a.stateForTest().getFailure()));
      tap(R.id.game_identity_retry); main(() -> fake.saves.get(1).onResult(null));
      main(() -> fake.serverLatest(profile("Sample")));
      screen.onActivity(a -> assertEquals(SessionState.Stage.COMPLETE, a.stateForTest().getStage()));
    }
  }
  @Test public void staleUidAndLogoutCallbacksCannotRestoreOldProfile() {
    fake.uid = "fake-A";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      ProfilePort.ProfileCallback late = fake.latestLoad();
      main(() -> fake.switchTo("fake-B")); main(() -> late.onResult(profile("Old"), ProfilePort.Source.SERVER, null));
      main(() -> fake.serverLatest(profile("New"))); my();
      screen.onActivity(a -> { assertEquals("fake-B", a.stateForTest().getUid()); assertEquals("New", a.stateForTest().getDraft().getName()); });
      tap(R.id.game_identity_logout);
      main(() -> { fake.uid = null; fake.logout.onResult(null); late.onResult(profile("Old"), ProfilePort.Source.SERVER, null); });
      screen.onActivity(a -> assertNull(a.stateForTest().getDraft()));
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
      screen.recreate();
      onView(withId(R.id.game_identity_welcome)).check(matches(isDisplayed()));
    }
  }
  @Test public void draftSurvivesRecreationAndClearsOnSwitch() {
    fake.uid = "fake-A";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      my(); main(() -> fake.serverLatest(null)); waitEnabled(screen, R.id.game_identity_name);
      tap(R.id.game_identity_begin_edit);
      fill(R.id.game_identity_name, "Draft"); fill(R.id.game_identity_student, "00123");
      screen.moveToState(Lifecycle.State.CREATED); screen.moveToState(Lifecycle.State.RESUMED);
      main(() -> fake.serverLatest(null)); screen.recreate(); main(() -> fake.serverLatest(null));
      waitEnabled(screen, R.id.game_identity_name);
      onView(withId(R.id.game_identity_name)).check(matches(withText("Draft")));
      main(() -> fake.switchTo("fake-B")); main(() -> fake.serverLatest(null));
      waitEnabled(screen, R.id.game_identity_name);
      onView(withId(R.id.game_identity_name)).check(matches(withText("")));
      screen.onActivity(a -> assertEquals("fake-B", a.stateForTest().getUid()));
    }
  }
  @Test public void recreatedShellBrowsesDuringNewAccountConfirmation() {
    fake.uid = "fake-A";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      ProfilePort.ProfileCallback old = fake.latestLoad(); main(() -> fake.serverLatest(profile("A")));
      screen.moveToState(Lifecycle.State.CREATED); main(() -> fake.uid = "fake-B");
      screen.moveToState(Lifecycle.State.RESUMED); screen.recreate();
      main(() -> old.onResult(profile("A"), ProfilePort.Source.SERVER, null));
      main(() -> fake.latestLoad().onResult(profile("Cached B"), ProfilePort.Source.CACHE, null));
      onView(withId(R.id.game_main_dashboard)).check(matches(isDisplayed()));
      screen.onActivity(a -> assertEquals(SessionState.Stage.PROFILE_LOADING, a.stateForTest().getStage()));
      main(() -> fake.serverLatest(profile("B")));
      screen.onActivity(a -> { assertEquals("fake-B", a.stateForTest().getUid()); assertEquals("B", a.stateForTest().getDraft().getName()); });
    }
  }
  private static void awaitView(Matcher<View> matcher) {
    long end = SystemClock.elapsedRealtime() + 15000;
    while (true) {
      try {
        onView(matcher).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
        return;
      } catch (androidx.test.espresso.NoMatchingViewException | AssertionError pending) {
        if (SystemClock.elapsedRealtime() >= end) throw pending;
        SystemClock.sleep(50);
      }
    }
  }

  private static void chooseSection(String query, String expectedTitle) {
    onView(withId(R.id.timetable_query)).perform(replaceText(query), closeSoftKeyboard());
    Matcher<View> row = org.hamcrest.Matchers.allOf(withId(R.id.course_row_title), withText(expectedTitle));
    awaitView(row);
    onView(row).perform(click());
  }

  @Test public void changingAccountDismissesOpenPickerAndClearsPreviousSchedule() {
    Context context = ApplicationProvider.getApplicationContext();
    fake.uid = "timetable-switch-with-course";
    com.example.firststep.game.timetable.StudentTimetable stored =
        new com.example.firststep.game.timetable.StudentTimetable(context, fake.uid);
    int course = new com.example.firststep.game.timetable.CourseCatalog(context)
        .search("117655", 1).get(0).id;
    stored.setRegistered(course, true);
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(profile("First")));
      awaitView(withId(R.id.student_next_class));
      tap(R.id.timetable_manage);
      awaitView(withId(R.id.timetable_query));
      main(() -> fake.switchTo("timetable-switch-empty"));
      main(() -> fake.serverLatest(profile("Second")));
      onView(withId(R.id.timetable_query)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
      onView(withId(R.id.student_next_class)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      awaitView(withId(R.id.timetable_sync_status));
      assertTrue(stored.registeredIds().contains(course));
    } finally {
      stored.setRegistered(course, false);
    }
  }

  @Test public void timetableRegistrationRoomCheckAndRemovalAreOwnerScoped() {
    Context context = ApplicationProvider.getApplicationContext();
    fake.uid = "timetable-ui-owner-" + java.util.UUID.randomUUID();
    com.example.firststep.game.timetable.StudentTimetable stored =
        new com.example.firststep.game.timetable.StudentTimetable(context, fake.uid);
    for (int id : stored.registeredIds()) stored.setRegistered(id, false);
    stored.setChecked("151-102", false);
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(profile("Student")));
      tap(R.id.timetable_manage);
      onView(withId(R.id.timetable_query)).perform(replaceText("xyzxyzxyz"), closeSoftKeyboard());
      awaitView(withText(R.string.timetable_empty_search));
      chooseSection("151-102", "AI기반모바일프로그래밍");
      onView(withText(R.string.timetable_add)).perform(click());

      tap(R.id.timetable_manage);
      chooseSection("빅 데이터 프로젝", "AI기반빅데이터프로젝트");
      onView(withText(R.string.timetable_add)).perform(click());
      assertEquals(2, stored.registeredIds().size());
      screen.recreate();
      awaitView(withId(R.id.student_next_class));
      Matcher<View> tuesday = withContentDescription("AI기반모바일프로그래밍 01분반, 화요일 3–4교시, 디지털정보관 151-102");
      for (String day : new String[]{"월", "수"}) {
        onView(withContentDescription("AI기반빅데이터프로젝트 01분반, " + day + "요일 3–4교시, 디지털정보관 151-101"))
            .check(matches(isClickable()));
      }
      onView(tuesday).perform(reveal()).check(matches(isClickable()));
      evidence("weekly-enrolled");
      tap(R.id.timetable_map);
      onView(withText(org.hamcrest.Matchers.containsString("151-101")))
              .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
      awaitView(withId(R.id.map_building_selection));
      onView(withId(R.id.map_building_selection)).check(matches(withText(
              org.hamcrest.Matchers.containsString("AI기반빅데이터프로젝트"))));
      androidx.test.espresso.Espresso.pressBack();
      onView(withContentDescription("AI기반모바일프로그래밍 01분반, 목요일 3–4교시, 디지털정보관 151-102"))
          .check(matches(isClickable()));
      onView(withId(R.id.home_checklist_toggle)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      tap(R.id.game_nav_tour);
      onView(withId(R.id.home_checklist_items)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      tap(R.id.home_checklist_toggle);
      Matcher<View> classroomCheck = androidx.test.espresso.matcher.ViewMatchers.withTagValue(
          org.hamcrest.Matchers.is((Object) "151-102"));
      onView(classroomCheck).perform(reveal(), click()).check(matches(isChecked()));
      onView(withId(R.id.home_checklist_toggle)).check(matches(withText(
          org.hamcrest.Matchers.containsString("1/4"))));
      Matcher<View> libraryCheck = androidx.test.espresso.matcher.ViewMatchers.withTagValue(
          org.hamcrest.Matchers.is((Object) "central-library"));
      onView(libraryCheck).perform(reveal(), click()).check(matches(isChecked()));
      onView(libraryCheck).perform(click()).check(matches(org.hamcrest.Matchers.not(isChecked())));
      tap(R.id.home_checklist_toggle);
      my();
      onView(withId(R.id.album_count)).check(matches(withText(R.string.stamp_album_empty)));
      tap(R.id.game_nav_home);
      onView(tuesday).perform(reveal(), click());
      onView(withText(R.string.timetable_remove)).perform(click());
      assertEquals(1, stored.registeredIds().size());
      tap(R.id.timetable_manage);
      chooseSection("117654", "AI기반빅데이터프로젝트");
      onView(withText(R.string.timetable_remove)).perform(click());
      onView(withId(R.id.student_next_class)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      assertTrue(stored.checked("151-102"));
      com.example.firststep.game.timetable.StudentTimetable other =
          new com.example.firststep.game.timetable.StudentTimetable(context, "timetable-ui-other");
      assertFalse(other.checked("151-102"));
      assertTrue(other.registeredIds().isEmpty());
    } finally {
      for (int id : stored.registeredIds()) stored.setRegistered(id, false);
      stored.setChecked("151-102", false);
    }
  }
  @Test public void campusLifeLinksOpenTheMatchingUniversityService() {
    fake.uid = "campus-life-reader";
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    AtomicReference<Intent> opened = new AtomicReference<>();
    Instrumentation.ActivityMonitor browser = new Instrumentation.ActivityMonitor() {
      @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
        if (intent.getComponent() == null
            || !CampusWebActivity.class.getName().equals(intent.getComponent().getClassName())) return null;
        opened.set(new Intent(intent));
        throw new android.content.ActivityNotFoundException("Simulated missing browser");
      }
    };
    instrumentation.addMonitor(browser);
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(null));
      onView(withId(R.id.student_home_title)).check(matches(withText("국립군산대학교 첫발자국")));
      int[] buttons = {R.id.student_home_canteen, R.id.student_home_bus, R.id.student_home_calendar};
      String[] menus = {"DOM_000000105006001000", "DOM_000000105006002003", "DOM_000000103001000000"};
      for (int i = 0; i < buttons.length; i++) {
        tap(buttons[i]);
        Intent visit = opened.getAndSet(null);
        assertNotNull(visit);
        assertEquals("https", visit.getData().getScheme());
        assertEquals("www.kunsan.ac.kr", visit.getData().getHost());
        assertEquals(menus[i], visit.getData().getQueryParameter("menuCd"));
        if (i == 0) assertEquals("BBS_0000641", visit.getData().getQueryParameter("boardId"));
      }
    } finally {
      instrumentation.removeMonitor(browser);
    }
  }

  // Only fake the two child activity results. Exercise the mission's actual
  // launchers, lifecycle, UI, progress store and stamp logic end to end.
  private static void libraryGate(Class<? extends Activity> child, int action, int result) {
    Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
        child.getName(), new Instrumentation.ActivityResult(result, null), true);
    try {
      onView(withId(R.id.library_primary)).check(matches(withText(action)));
      tap(R.id.library_primary);
      instrumentation.waitForIdleSync();
      assertEquals("Exactly one expected gate should be launched", 1, monitor.getHits());
    } finally {
      instrumentation.removeMonitor(monitor);
    }
  }

  private static void libraryArrival(int result) {
    libraryGate(com.example.firststep.RouteMapActivity.class, R.string.library_arrival_action, result);
  }

  private static void libraryDiscovery(int result) {
    libraryGate(com.example.firststep.game.ui.tours.SoftwareFieldDiscoveryActivity.class,
        R.string.library_discovery_action, result);
  }

  private static void enterLibrary() {
    libraryArrival(Activity.RESULT_OK);
    libraryDiscovery(Activity.RESULT_OK);
  }

  @Test public void hwangryongVisitResumesServiceQuestionAndShowsStampOnMyMap() {
    String uid = "library-ui-" + java.util.UUID.randomUUID();
    fake.uid = uid;
    Context context = ApplicationProvider.getApplicationContext();
    CampusJourneyStore progress =
        new CampusJourneyStore(context, uid);
    String course = CampusJourneyStore.LIBRARY;
    Class<CommonLibraryActivity> type =
        CommonLibraryActivity.class;
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(profile("Student")));
      my();
      onView(withId(R.id.album_count)).check(matches(withText(R.string.stamp_album_empty)));
      onView(withContentDescription("1번째 빈 도장 칸")).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      tap(R.id.game_nav_tour);
      tap(R.id.journey_library_start);
      Activity mission = awaitFocusedActivity(type, R.id.library_primary);
      tap(mission, R.id.library_open_map);
      Activity targetMap = awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      main(() -> {
        assertFalse(targetMap.findViewById(R.id.map_building_lookup).isShown());
        assertFalse(targetMap.findViewById(R.id.map_official_tour).isShown());
      });
      androidx.test.espresso.Espresso.pressBack();
      mission = awaitFocusedActivity(type, R.id.library_primary);
      enterLibrary();
      tap(mission, R.id.library_mission_solo);
      tap(mission, R.id.library_room_group);
      displayed(mission, R.id.library_task_feedback);
      assertEquals(1, progress.step(course));
      tap(mission, R.id.library_hint);
      displayed(mission, R.id.library_clue);
      String firstClue = ((android.widget.TextView) mission.findViewById(R.id.library_clue)).getText().toString();
      tap(mission, R.id.library_hint);
      onView(withId(R.id.library_clue)).check(matches(org.hamcrest.Matchers.not(withText(firstClue))));
      onView(withId(R.id.library_hint)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      tap(mission, R.id.library_room_seat);
      tap(mission, R.id.library_room_continue);
      main(() -> assertEquals(2, progress.step(course)));
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.journey_library_start);
      tap(R.id.journey_library_start);
      awaitFocusedActivity(type, R.id.library_primary);
      enterLibrary();
      mission = awaitFocusedActivity(type, R.id.library_choose_two);
      tap(mission, R.id.library_choose_three);
      displayed(mission, R.id.library_task_feedback);
      main(() -> assertEquals(0, progress.completedAt(course)));
      tap(mission, R.id.library_choose_two);
      displayed(mission, R.id.library_seal);
      main(() -> assertTrue(progress.completedAt(course) > 0));
      tap(mission, R.id.library_primary);
      awaitFocusedActivity(IdentityActivity.class, R.id.journey_library_start);
      onView(withId(R.id.journey_library_start)).check(matches(withText(R.string.journey_replay)));
      onView(withId(R.id.journey_library_detail)).check(matches(withText(R.string.journey_library_recap)));
      long firstStamp = progress.completedAt(course);
      onView(withId(R.id.journey_passport)).check(matches(withText("내 방문 도장 1개")));
      tap(R.id.journey_library_history);
      awaitFocusedActivity(type, R.id.library_seal);
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.journey_library_start);
      tap(R.id.journey_library_start);
      awaitFocusedActivity(type, R.id.library_primary);
      enterLibrary();
      displayed(awaitFocusedActivity(type, R.id.library_mission_team), R.id.library_mission_solo);
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.journey_library_start);
      assertEquals(firstStamp, progress.completedAt(course));
      my();
      onView(withId(R.id.album_count)).check(matches(withText("1번째 발자국")));
      onView(withContentDescription("2번째 빈 도장 칸")).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      onView(withContentDescription(org.hamcrest.Matchers.startsWith("1번째 발자국, 황룡도서관, ")))
          .perform(reveal()).check(matches(isDisplayed()));
      evidence("stamp-album");
      onView(withId(R.id.my_library_stamp)).perform(reveal())
          .check(matches(withText(org.hamcrest.Matchers.containsString("황룡도서관 · 방문 도장"))));
      tap(R.id.my_library_map);
      Activity map = awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      onView(withId(R.id.map_building_selection)).inRoot(activityRoot(map))
          .check(matches(withText(org.hamcrest.Matchers.containsString("황룡도서관"))));
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.my_library_stamp);
      main(() -> fake.switchTo("other-" + uid));
      main(() -> fake.serverLatest(profile("Other")));
      my();
      onView(withId(R.id.my_library_stamp)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      onView(withId(R.id.my_library_map)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }
  }

  @Test public void hwangryongReplayRequiresBothGatesAndPreservesOriginalStamp() {
    fake.uid = "hwangryong-replay-" + java.util.UUID.randomUUID();
    Context context = ApplicationProvider.getApplicationContext();
    CampusJourneyStore progress = new CampusJourneyStore(context, fake.uid);
    String course = CampusJourneyStore.LIBRARY;
    for (int step = 0; step < 3; step++) progress.advance(course, step);
    long firstVisit = progress.completedAt(course);
    assertTrue(firstVisit > 0);
    try (ActivityScenario<CommonLibraryActivity> recap = ActivityScenario.launch(
        CommonLibraryActivity.intent(context, fake.uid))) {
      onView(withId(R.id.library_seal)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      tap(R.id.library_replay);
      awaitFocusedActivity(CommonLibraryActivity.class, R.id.library_primary);
      libraryArrival(Activity.RESULT_CANCELED);
      libraryArrival(Activity.RESULT_OK);
      libraryDiscovery(Activity.RESULT_CANCELED);
      libraryDiscovery(Activity.RESULT_OK);
      tap(R.id.library_mission_team);
      tap(R.id.library_room_seat);
      onView(withId(R.id.library_task_feedback)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      tap(R.id.library_room_group);
      tap(R.id.library_room_continue);
      tap(R.id.library_choose_two);
      onView(withId(R.id.library_task_feedback)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      tap(R.id.library_choose_three);
      onView(withId(R.id.library_seal)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      assertEquals(firstVisit, progress.completedAt(course));
    }
  }

  @Test public void pendingServiceQuestionCannotAwardStampUntilArrivalAndDiscoverySucceed() {
    Context context = ApplicationProvider.getApplicationContext();
    fake.uid = "library-denied-" + java.util.UUID.randomUUID();
    CampusJourneyStore progress = new CampusJourneyStore(context, fake.uid);
    Intent visit = CommonLibraryActivity.intent(context, fake.uid);
    try (ActivityScenario<CommonLibraryActivity> first = ActivityScenario.launch(visit)) {
      enterLibrary();
      tap(R.id.library_mission_solo);
      tap(R.id.library_room_seat);
      first.recreate();
      tap(R.id.library_room_continue);
      onView(withId(R.id.library_choose_three)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      assertEquals(2, progress.step(CampusJourneyStore.LIBRARY));
    }
    try (ActivityScenario<CommonLibraryActivity> screen = ActivityScenario.launch(visit)) {
      // A denied location check or a backed-out map returns RESULT_CANCELED.
      libraryArrival(Activity.RESULT_CANCELED);
      onView(withId(R.id.library_primary)).check(matches(withText(R.string.library_arrival_action)));
      assertLibraryGateLocked(screen, progress);
      libraryArrival(Activity.RESULT_OK);
      screen.recreate();
      libraryDiscovery(Activity.RESULT_CANCELED);
      onView(withId(R.id.library_primary)).check(matches(withText(R.string.library_discovery_action)));
      assertLibraryGateLocked(screen, progress);
      libraryDiscovery(Activity.RESULT_OK);
      tap(R.id.library_choose_two);
      assertTrue(progress.completedAt(CampusJourneyStore.LIBRARY) > 0);
    }
  }

  private static void assertLibraryGateLocked(ActivityScenario<CommonLibraryActivity> screen,
                                              CampusJourneyStore progress) {
    screen.onActivity(a -> {
      assertFalse(a.findViewById(R.id.library_answers).isShown());
      a.findViewById(R.id.library_choose_two).performClick();
      assertFalse(a.findViewById(R.id.library_seal).isShown());
      assertEquals(2, progress.step(CampusJourneyStore.LIBRARY));
      assertEquals(0, progress.completedAt(CampusJourneyStore.LIBRARY));
    });
  }

  @Test public void centralLibraryLegacyStampDoesNotUnlockHwangryong() {
    fake.uid = "different-library-" + java.util.UUID.randomUUID();
    Context context = ApplicationProvider.getApplicationContext();
    CampusJourneyStore store = new CampusJourneyStore(context, fake.uid);
    // Seed old device data in its original namespace, exactly as a previous APK did.
    context.getSharedPreferences("campus_journeys_v1_" + fake.uid, Context.MODE_PRIVATE).edit()
        .putInt("central-library-v1.step", 3)
        .putLong("central-library-v1.date", 123456L).apply();
    assertEquals(0, store.completedAt(CampusJourneyStore.LIBRARY));
    try (ActivityScenario<CommonLibraryActivity> screen = ActivityScenario.launch(
        CommonLibraryActivity.intent(context, fake.uid))) {
      onView(withId(R.id.library_primary)).check(matches(withText(R.string.library_arrival_action)));
      onView(withId(R.id.library_seal)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(profile("Student")));
      my();
      onView(withId(R.id.album_count)).check(matches(withText("1번째 발자국")));
      onView(withId(R.id.my_library_stamp)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      onView(withId(R.id.my_central_library_stamp)).perform(reveal())
          .check(matches(withText(org.hamcrest.Matchers.containsString("중앙도서관 · 이전 탐방 기록"))));
      tap(R.id.my_central_library_map);
      Activity map = awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      onView(withId(R.id.map_building_selection)).inRoot(activityRoot(map))
          .check(matches(withText(org.hamcrest.Matchers.containsString("중앙도서관"))));
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.my_central_library_stamp);
      main(() -> fake.switchTo("another-" + fake.uid));
      main(() -> fake.serverLatest(profile("Other")));
      my();
      onView(withId(R.id.my_central_library_stamp)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }
  }

  @Test public void exploreWithoutDepartmentShowsLibraryFirstAndOffersProfileSetup() {
    fake.uid = "explore-new-student";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(null));
      tap(R.id.game_nav_tour);
      awaitView(withId(R.id.student_explore_choose));
      screen.onActivity(activity -> {
        View library = activity.findViewById(R.id.journey_library_card);
        View department = activity.findViewById(R.id.journey_department_card);
        assertTrue(library.getTop() < department.getTop());
        assertTrue(activity.findViewById(R.id.journey_library_start).isSelected());
      });
      tap(R.id.student_explore_choose);
      waitEnabled(screen, R.id.game_identity_name);
    }
  }

  @Test public void exploreLandingOpensSoftwareFieldMapAndKeepsLibraryVisible() {
    fake.uid = "explore-landing-student";
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      main(() -> fake.serverLatest(profile("Student")));
      tap(R.id.game_nav_tour);
      awaitView(withId(R.id.student_explore_destination));
      onView(withId(R.id.journey_library_start)).check(matches(isDisplayed()));
      onView(withId(R.id.journey_extras)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      onView(withId(R.id.journey_mascot)).check(matches(isDisplayed()));
      onView(withId(R.id.journey_department_progress)).check(matches(withText(org.hamcrest.Matchers.containsString("방문 도장"))));
      evidence("explore-landing");
      tap(R.id.student_explore_destination);
      awaitView(withId(R.id.campus_map));
    }
  }

  @Test public void accountChoiceRoutesToDepartmentAndTabsReturn() throws java.util.concurrent.TimeoutException {
    try (ActivityScenario<IdentityActivity> screen = launch()) {
      tap(R.id.game_identity_welcome_login); main(() -> fake.loginAs("route-account"));
      main(() -> fake.serverLatest(null)); my(); waitEnabled(screen, R.id.game_identity_name);
      tap(R.id.game_identity_begin_edit);
      fill(R.id.game_identity_name, "Account"); fill(R.id.game_identity_student, "00001");
      waitEnabled(screen, R.id.game_identity_college);
      choose(R.id.game_identity_college, "사회과학대학");
      waitEnabled(screen, R.id.game_identity_department);
      choose(R.id.game_identity_department, "경영학과");
      tap(R.id.game_identity_save); waitLocalSaved(screen);
      main(() -> { int last = fake.saves.size() - 1; fake.saves.get(last).onResult(null); fake.serverLatest(fake.savedProfiles.get(last)); });
      tap(R.id.game_nav_tour);
      onView(withId(R.id.student_explore_selected)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      onView(withId(R.id.journey_library_start)).check(matches(isEnabled()));
      my(); tap(R.id.game_identity_begin_edit); choose(R.id.game_identity_college, CampusChoice.SOFTWARE_COLLEGE);
      waitEnabled(screen, R.id.game_identity_department);
      choose(R.id.game_identity_department, CampusChoice.SOFTWARE_DEPARTMENT);
      tap(R.id.game_identity_save); waitLocalSaved(screen);
      main(() -> { int last = fake.saves.size() - 1; fake.saves.get(last).onResult(null); fake.serverLatest(fake.savedProfiles.get(last)); });
      screen.recreate(); tap(R.id.game_nav_tour); tap(R.id.journey_more); waitEnabled(screen, R.id.student_explore_selected);
      Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
      Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(StudentTourActivity.class.getName(), null, false);
      try {
        tap(R.id.student_explore_selected);
        Activity tour = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
        assertNotNull(tour);
        assertSame(tour, awaitFocusedActivity(StudentTourActivity.class, R.id.game_student_tour_title));
        onView(withId(R.id.game_student_tour_title))
            .check(matches(withText(CampusChoice.SOFTWARE_DEPARTMENT)));
        androidx.test.espresso.Espresso.pressBack();
        // Focus can return to the shell while the outgoing window still intercepts pointer input.
        instrumentation.getUiAutomation().waitForIdle(350, 5000);
      } finally { instrumentation.removeMonitor(monitor); }
      IdentityActivity home = awaitFocusedActivity(IdentityActivity.class, R.id.student_explore_tab);
      // Returning from the department Activity starts a fresh asynchronous profile read.
      main(() -> fake.serverLatest(fake.savedProfiles.get(fake.savedProfiles.size() - 1)));
      displayed(home, R.id.student_explore_tab);
      tap(home, R.id.game_nav_map);
      com.example.firststep.RouteMapActivity map = awaitFocusedActivity(
          com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      displayed(map, R.id.campus_map);
      evidence("map");
      tap(map, R.id.game_nav_my);
      home = awaitFocusedActivity(IdentityActivity.class, R.id.game_identity_root);
      displayed(home, R.id.game_identity_root);
      tap(home, R.id.game_nav_home); screen.recreate();
      home = awaitFocusedActivity(IdentityActivity.class, R.id.game_main_dashboard);
      displayed(home, R.id.game_main_dashboard);
      tap(home, R.id.game_nav_map);
      map = awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      displayed(map, R.id.campus_map);
      tap(map, R.id.game_nav_home);
      home = awaitFocusedActivity(IdentityActivity.class, R.id.game_main_dashboard);
      displayed(home, R.id.game_main_dashboard);
      tap(home, R.id.game_nav_my); screen.recreate();
      home = awaitFocusedActivity(IdentityActivity.class, R.id.game_identity_root);
      displayed(home, R.id.game_identity_root);
      tap(home, R.id.game_nav_home); evidence("home");
    }
  }
}
