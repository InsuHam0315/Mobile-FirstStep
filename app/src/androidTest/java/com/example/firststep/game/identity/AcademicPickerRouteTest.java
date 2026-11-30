package com.example.firststep.game.identity;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

import android.app.Instrumentation;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.view.ViewParent;
import android.widget.AutoCompleteTextView;
import android.widget.ScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.example.firststep.R;
import com.example.firststep.game.auth.*;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.presentation.home.entry.CampusChoice;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import com.example.firststep.game.ui.identity.IdentityActivity;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.hamcrest.Matcher;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class AcademicPickerRouteTest {
  private final FakeIdentityRuntime fake = new FakeIdentityRuntime();
  private SharedPreferences prefs;
  private Map<String, ?> original;
  private IdentityActivity launched;
  private static void main(Runnable r) { InstrumentationRegistry.getInstrumentation().runOnMainSync(r); }
  @Before public void setup() {
    Context c = ApplicationProvider.getApplicationContext();
    prefs = c.getSharedPreferences("local_campus_choices", Context.MODE_PRIVATE);
    original = new HashMap<>(prefs.getAll()); assertTrue(prefs.edit().clear().commit());
    main(() -> H07VariantFactory.setTestFactory(() -> fake));
  }
  @After public void cleanup() {
    long end = SystemClock.elapsedRealtime() + 5000;
    while (launched != null && launched.hasPendingLocalWritesForTest() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(40);
    assertFalse(launched != null && launched.hasPendingLocalWritesForTest());
    main(() -> H07VariantFactory.setTestFactory(null));
    SharedPreferences.Editor e = prefs.edit().clear();
    for (Map.Entry<String, ?> entry : original.entrySet()) {
      String k = entry.getKey(); Object v = entry.getValue();
      if (v instanceof String) e.putString(k, (String) v);
      else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
      else if (v instanceof Integer) e.putInt(k, (Integer) v);
      else if (v instanceof Long) e.putLong(k, (Long) v);
      else if (v instanceof Float) e.putFloat(k, (Float) v);
      else if (v instanceof java.util.Set) { @SuppressWarnings("unchecked") java.util.Set<String> set = (java.util.Set<String>) v; e.putStringSet(k, set); }
    }
    assertTrue(e.commit());
  }
  private ActivityScenario<IdentityActivity> signedInForm() {
    fake.uid = "picker-account";
    ActivityScenario<IdentityActivity> s = ActivityScenario.launch(new Intent(ApplicationProvider.getApplicationContext(), IdentityActivity.class));
    s.onActivity(a -> launched = a);
    main(() -> fake.serverLatest(new Profile("", "", prefs.getString("fixture.profile.department", "")))); tap(R.id.game_nav_my);
    tap(R.id.game_identity_begin_edit);
    waitEnabled(s, R.id.game_identity_name);
    identityView(R.id.game_identity_name).perform(reveal(), replaceText("Picker"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
    identityView(R.id.game_identity_student).perform(reveal(), replaceText("00001"), androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
    waitEnabled(s, R.id.game_identity_college);
    return s;
  }
  private static ViewAction reveal() { return new ViewAction() {
    public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
    public String getDescription() { return "reveal picker control"; }
    public void perform(UiController ui, View v) {
      ViewParent p = v.getParent(); while (p != null && !(p instanceof ScrollView)) p = p.getParent();
      // Let the hierarchy settle after switching tabs or returning from another Activity.
      // Ask Android to reveal the actual descendant rectangle instead of calculating a
      // scroll offset from a potentially stale, padded ScrollView viewport.
      for (int attempt = 0; attempt < 20; attempt++) {
        if (isDisplayingAtLeast(90).matches(v)) return;
        if (p instanceof ScrollView) {
          Rect r = new Rect();
          v.getDrawingRect(r);
          v.requestRectangleOnScreen(r, true);
        }
        ui.loopMainThreadForAtLeast(100);
      }
      assertTrue("Control must be at least 90% visible before the real click", isDisplayingAtLeast(90).matches(v));
    }
  }; }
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
  private static ViewInteraction identityView(int id) {
    IdentityActivity identity = awaitFocusedActivity(IdentityActivity.class, id);
    View[] decor = {null};
    main(() -> decor[0] = identity.getWindow().getDecorView());
    return onView(withId(id)).inRoot(withDecorView(is(decor[0])));
  }
  private static void tap(int id) { identityView(id).perform(reveal(), click()); }
  private static void choose(int id, String value) {
    awaitFocusedActivity(IdentityActivity.class, R.id.game_identity_root);
    // Material ignores another tap for a short interval after a menu dismisses.
    // The cascade test repeatedly opens the same field faster than a person can.
    SystemClock.sleep(android.view.ViewConfiguration.getDoubleTapTimeout() + 100L);
    tap(id);
    onData(is(value)).inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup()).perform(click());
    awaitFocusedActivity(IdentityActivity.class, R.id.game_identity_root);
  }
  private static void waitEnabled(ActivityScenario<IdentityActivity> s, int id) {
    long end = SystemClock.elapsedRealtime() + 5000; boolean[] ok = {false};
    do { s.onActivity(a -> ok[0] = a.findViewById(id).isEnabled()); if (ok[0]) return; SystemClock.sleep(40); } while (SystemClock.elapsedRealtime() < end);
    assertTrue("picker not ready", ok[0]);
  }
  private void confirmResumedProfile(int previousLoads, Profile serverProfile) {
    long end = SystemClock.elapsedRealtime() + 5000;
    int[] count = {0};
    do {
      main(() -> count[0] = fake.loads.size());
      if (count[0] > previousLoads) break;
      SystemClock.sleep(40);
    } while (SystemClock.elapsedRealtime() < end);
    assertTrue("resumed account must request its server profile", count[0] > previousLoads);
    main(() -> fake.serverLatest(serverProfile));
  }
  private void waitSaved(ActivityScenario<IdentityActivity> s) {
    long end = SystemClock.elapsedRealtime() + 5000; boolean[] ok = {false};
    do { s.onActivity(a -> ok[0] = !a.hasPendingLocalWritesForTest() && a.getString(R.string.game_main_local_saved).contentEquals(((android.widget.TextView)a.findViewById(R.id.game_main_local_status)).getText())); if (ok[0]) return; SystemClock.sleep(40); } while (SystemClock.elapsedRealtime() < end);
    assertTrue("local selection not saved", ok[0]);
    main(() -> { int last = fake.saves.size() - 1; fake.saves.get(last).onResult(null); fake.serverLatest(fake.savedProfiles.get(last)); });
  }
  private static void pair(ActivityScenario<IdentityActivity> s, String college, String department) {
    choose(R.id.game_identity_college, college); waitEnabled(s, R.id.game_identity_department); choose(R.id.game_identity_department, department);
  }
  private void route(ActivityScenario<IdentityActivity> s, String college, String dept) {
    pair(s, college, dept); tap(R.id.game_identity_save); waitSaved(s); tap(R.id.game_nav_tour); waitEnabled(s, R.id.student_explore_selected);
    int previousLoads = fake.loads.size();
    Profile savedProfile = fake.savedProfiles.get(fake.savedProfiles.size() - 1);
    Instrumentation inst = InstrumentationRegistry.getInstrumentation();
    Instrumentation.ActivityMonitor m = inst.addMonitor(StudentTourActivity.class.getName(), null, false);
    try {
      tap(R.id.student_explore_selected);
      Activity tour = inst.waitForMonitorWithTimeout(m, 5000);
      assertNotNull(tour);
      try {
        assertSame(tour, awaitFocusedActivity(StudentTourActivity.class, R.id.game_student_tour_title));
        onView(withId(R.id.game_student_tour_title)).check(matches(withText(dept)));
      } finally { main(tour::finish); inst.waitForIdleSync(); }
    } finally { inst.removeMonitor(m); }
    awaitFocusedActivity(IdentityActivity.class, R.id.student_explore_tab);
    confirmResumedProfile(previousLoads, savedProfile);
    tap(R.id.game_nav_my);
    awaitFocusedActivity(IdentityActivity.class, R.id.game_identity_root);
    identityView(R.id.game_identity_root).check(matches(isDisplayed()));
    tap(R.id.game_identity_begin_edit);
    waitEnabled(s, R.id.game_identity_college);
  }
  @Test public void catalogCascadeNoKeyboardAndSelectedDepartmentRoutes() {
    try (ActivityScenario<IdentityActivity> s = signedInForm()) {
      s.onActivity(a -> {
        AutoCompleteTextView c = a.findViewById(R.id.game_identity_college), d = a.findViewById(R.id.game_identity_department);
        assertEquals(7, c.getAdapter().getCount()); assertFalse(d.isEnabled());
        for (AutoCompleteTextView v : new AutoCompleteTextView[]{c,d}) { assertEquals(InputType.TYPE_NULL, v.getInputType()); assertNull(v.getKeyListener()); assertFalse(v.getShowSoftInputOnFocus()); }
      });
      String[] groups = {CampusChoice.KOREAN_COLLEGE, "사회과학대학", CampusChoice.SOFTWARE_COLLEGE,
          "해양과학대학", "공과대학", "자연예술대학", "대학원"};
      int[] counts = {9, 12, 10, 11, 8, 8, 4};
      for (int i = 0; i < groups.length; i++) {
        choose(R.id.game_identity_college, groups[i]);
        final int expected = counts[i];
        s.onActivity(a -> assertEquals(expected, ((AutoCompleteTextView)a.findViewById(R.id.game_identity_department)).getAdapter().getCount()));
      }
      pair(s, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      s.onActivity(a -> assertEquals(10, ((AutoCompleteTextView)a.findViewById(R.id.game_identity_department)).getAdapter().getCount()));
      choose(R.id.game_identity_college, CampusChoice.KOREAN_COLLEGE);
      identityView(R.id.game_identity_department).check(matches(withText("")));
      identityView(R.id.game_identity_save).check(matches(not(isEnabled())));
      s.onActivity(a -> assertEquals(9, ((AutoCompleteTextView)a.findViewById(R.id.game_identity_department)).getAdapter().getCount()));
      choose(R.id.game_identity_department, CampusChoice.KOREAN_DEPARTMENT);
      int beforeRecreate = fake.loads.size();
      s.recreate(); s.onActivity(a -> launched = a);
      confirmResumedProfile(beforeRecreate, null);
      waitEnabled(s, R.id.game_identity_college);
      identityView(R.id.game_identity_department).check(matches(withText(CampusChoice.KOREAN_DEPARTMENT)));
      route(s, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      route(s, CampusChoice.KOREAN_COLLEGE, CampusChoice.KOREAN_DEPARTMENT);
      choose(R.id.game_identity_college, "대학원");
      s.onActivity(a -> assertEquals(4, ((AutoCompleteTextView)a.findViewById(R.id.game_identity_department)).getAdapter().getCount()));
      tap(R.id.game_academic_clear);
      identityView(R.id.game_identity_college).check(matches(withText("")));
      identityView(R.id.game_identity_department).check(matches(withText("")));
      identityView(R.id.game_identity_department).check(matches(not(isEnabled())));
      identityView(R.id.game_identity_save).check(matches(not(isEnabled())));
      pair(s, CampusChoice.KOREAN_COLLEGE, CampusChoice.KOREAN_DEPARTMENT);
      identityView(R.id.game_identity_save).check(matches(isEnabled()));
      tap(R.id.game_identity_save); waitSaved(s);
    }
  }
  @Test public void legacyAliasIsDisplayedWithoutImplicitRewriteAndUnknownPreserved() {
    assertTrue(prefs.edit().putString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.college", CampusChoice.LEGACY_SOFTWARE_COLLEGE)
        .putString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.department", CampusChoice.SOFTWARE_DEPARTMENT)
        .putString("fixture.profile.department", CampusChoice.SOFTWARE_DEPARTMENT).commit());
    try (ActivityScenario<IdentityActivity> s = signedInForm()) {
      identityView(R.id.game_identity_college).check(matches(withText(CampusChoice.SOFTWARE_COLLEGE)));
      assertEquals(CampusChoice.LEGACY_SOFTWARE_COLLEGE, prefs.getString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.college", null));
      tap(R.id.game_identity_save); waitSaved(s);
      assertEquals(CampusChoice.SOFTWARE_COLLEGE, prefs.getString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.college", null));
    }
    assertTrue(prefs.edit().putString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.college", "이전 단과대학")
        .putString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.department", "이전 학과")
        .putString("fixture.profile.department", "이전 학과").commit());
    try (ActivityScenario<IdentityActivity> s = signedInForm()) {
      identityView(R.id.game_identity_college).check(matches(withText("이전 단과대학")));
      identityView(R.id.game_identity_department).check(matches(withText("이전 학과")));
      identityView(R.id.game_identity_department).check(matches(not(isEnabled())));
      identityView(R.id.game_identity_save).check(matches(not(isEnabled())));
      assertEquals("이전 학과", prefs.getString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.department", null));
      pair(s, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      tap(R.id.game_identity_save); waitSaved(s);
      assertEquals(CampusChoice.SOFTWARE_DEPARTMENT, prefs.getString("account.007000690063006b00650072002d006100630063006f0075006e0074.choice.department", null));
    }
  }
  @Test public void softwareHomeAndIndependentTabsKeepTheirDestinations() {
    try (ActivityScenario<IdentityActivity> scenario = signedInForm()) {
      pair(scenario, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      tap(R.id.game_identity_save);
      waitSaved(scenario);
      tap(R.id.game_nav_home);
      identityView(R.id.student_home_title).check(matches(withText(R.string.student_home_default_title)));
      identityView(R.id.student_home_search).perform(reveal()).check(matches(isDisplayed()));
      tap(R.id.student_home_search);
      onView(withId(R.id.map_building_category)).check(matches(isDisplayed()));
      onView(withText(R.string.map_dialog_close)).perform(click());
      awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.game_main_dashboard);
      scenario.onActivity(a -> assertTrue(((android.widget.TextView) a.findViewById(R.id.game_main_choice))
          .getText().toString().contains(CampusChoice.SOFTWARE_DEPARTMENT)));
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.game_main_choose).isShown()));
      tap(R.id.game_nav_tour);
      identityView(R.id.student_explore_department).check(matches(withText(CampusChoice.SOFTWARE_DEPARTMENT)));
      identityView(R.id.student_explore_selected).check(matches(withText(R.string.student_explore_department_info)));
      identityView(R.id.student_explore_destination).check(matches(withText(R.string.student_explore_destination)));
      identityView(R.id.student_explore_catalog).check(matches(isEnabled()));
      tap(R.id.game_nav_map);
      awaitFocusedActivity(com.example.firststep.RouteMapActivity.class, R.id.campus_map);
      onView(withId(R.id.game_nav_tour)).perform(click());
      awaitFocusedActivity(IdentityActivity.class, R.id.student_explore_tab);
      scenario.onActivity(a -> assertTrue(a.findViewById(R.id.game_nav_tour).isSelected()));
      androidx.test.espresso.Espresso.pressBack();
      awaitFocusedActivity(IdentityActivity.class, R.id.game_main_dashboard);
    }
  }

  @Test public void accountSwitchClearsPickerDraftAndBlocksIncompleteSelection() {
    fake.uid = "catalog-A";
    try (ActivityScenario<IdentityActivity> s = ActivityScenario.launch(new Intent(ApplicationProvider.getApplicationContext(), IdentityActivity.class))) {
      s.onActivity(a -> launched = a); tap(R.id.game_nav_my); main(() -> fake.serverLatest(null)); tap(R.id.game_identity_begin_edit); waitEnabled(s, R.id.game_identity_college);
      pair(s, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      main(() -> fake.switchTo("catalog-B")); main(() -> fake.serverLatest(null)); tap(R.id.game_identity_begin_edit); waitEnabled(s, R.id.game_identity_college);
      identityView(R.id.game_identity_college).check(matches(withText("")));
      identityView(R.id.game_identity_department).check(matches(withText("")));
      identityView(R.id.game_identity_department).check(matches(not(isEnabled())));
      assertEquals("catalog-B", fake.uid);
    }
  }
  @Test public void oversizedServerDepartmentRemainsUnchangedUntilExplicitRepair() {
    fake.uid = "oversized-account";
    String oversized = new String(new char[121]).replace('\0', 'x');
    Profile raw = new Profile("Oversized", "00123", oversized);
    try (ActivityScenario<IdentityActivity> s = ActivityScenario.launch(
        new Intent(ApplicationProvider.getApplicationContext(), IdentityActivity.class))) {
      s.onActivity(a -> launched = a);
      main(() -> fake.serverLatest(raw));
      tap(R.id.game_nav_my);
      tap(R.id.game_identity_begin_edit);
      waitEnabled(s, R.id.game_identity_college);
      s.onActivity(a -> {
        assertEquals(SessionState.Stage.FORM, a.stateForTest().getStage());
        assertEquals(oversized, a.stateForTest().getDraft().getDepartment());
      });
      identityView(R.id.game_identity_save).check(matches(not(isEnabled())));
      assertTrue("Loading an invalid profile must not save it", fake.saves.isEmpty());
      pair(s, CampusChoice.SOFTWARE_COLLEGE, CampusChoice.SOFTWARE_DEPARTMENT);
      s.onActivity(a -> assertEquals(CampusChoice.SOFTWARE_DEPARTMENT,
          a.stateForTest().getDraft().getDepartment()));
      assertTrue("Selecting a replacement must not itself save", fake.saves.isEmpty());
      waitEnabled(s, R.id.game_identity_save);
      tap(R.id.game_identity_save);
      assertEquals(1, fake.saves.size());
      main(() -> fake.saves.get(0).onResult(null));
      main(() -> fake.serverLatest(new Profile("Oversized", "00123", CampusChoice.SOFTWARE_DEPARTMENT)));
      s.onActivity(a -> assertEquals(SessionState.Stage.COMPLETE, a.stateForTest().getStage()));
    }
  }

}
