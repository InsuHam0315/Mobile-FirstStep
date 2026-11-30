package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static com.example.firststep.game.tours.TourViewActions.reveal;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.R;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.auth.Profile;
import com.example.firststep.game.auth.ProfilePort;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.IdentityRuntime;
import com.example.firststep.game.ui.identity.IdentityActivity;
import com.example.firststep.game.ui.tours.StudentTourActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Exercises real chooser, tour, quiz and result views, including on large-font devices. */
@RunWith(AndroidJUnit4.class)
public final class StudentToursSmokeTest {
  private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

  @Test public void signedInExploreOpensDepartmentPreviewAndBackReturnsToExplore() {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(
        () -> H07VariantFactory.setTestFactory(SignedInIdentity::new));
    try (ActivityScenario<IdentityActivity> home =
             ActivityScenario.launch(new Intent(context, IdentityActivity.class))) {
      onView(withId(R.id.game_nav_tour)).perform(reveal(), click());
      awaitDepartmentPreview(home);
      onView(withId(R.id.student_explore_destination)).perform(reveal(), click());
      awaitText("아동학과");
      androidx.test.espresso.Espresso.pressBack();
      awaitDepartmentPreview(home);
      onView(withId(R.id.student_explore_destination)).perform(reveal()).check(matches(isDisplayed()));
    } finally {
      InstrumentationRegistry.getInstrumentation().runOnMainSync(
          () -> H07VariantFactory.setTestFactory(null));
    }
  }

  private static void awaitDepartmentPreview(ActivityScenario<IdentityActivity> home) {
    long deadline = android.os.SystemClock.elapsedRealtime() + 10000;
    boolean[] visible = {false};
    do {
      home.onActivity(activity -> visible[0] = activity.findViewById(R.id.student_explore_destination).isShown());
      if (visible[0]) return;
      android.os.SystemClock.sleep(50);
    } while (android.os.SystemClock.elapsedRealtime() < deadline);
    throw new AssertionError("Expected a visible department preview after the profile and catalog load");
  }

  @Test public void chooserOpensEveryRegisteredDepartment() {
    String[] names = {"소프트웨어학과", "국어국문학과", "아동학과", "해양생물자원학과",
        "토목공학과", "간호학과", "교육대학원"};
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.intent(context))) {
      awaitText("소프트웨어학과");
      for (String name : names) {
        tap(name);
        onView(withId(R.id.game_student_tour_title)).check(matches(withText(name)));
        onView(withText("퀴즈 준비 학습")).check(doesNotExist());
        onView(withId(R.id.game_student_tour_character)).check(matches(isDisplayed()));
        onView(withId(R.id.story_extra)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        String primary = name.equals("소프트웨어학과") || name.equals("국어국문학과") ? "탐방 시작" : "학과 퀴즈";
        onView(withText(primary)).perform(reveal()).check(matches(isDisplayed()));
        tap("자료와 더 알아보기");
        onView(withText(R.string.student_tour_learning)).perform(reveal(), click());
        onView(withText(R.string.student_tour_discovery_open)).perform(reveal(), click());
        onView(withText(R.string.student_tour_discovery_tap)).perform(reveal()).check(matches(isDisplayed()));
        pressBack();
        onView(withId(R.id.story_back)).perform(reveal(), click());
        onView(withId(R.id.story_back)).perform(reveal(), click());
      }
    }
  }

  @Test public void softwareAndKoreanVisitButtonsOpenDestinationMapsAndReturnToDepartment() {
    // The software visit requests location as soon as its map opens.
    assertTrue("Grant precise location on the QA device before opening the field route",
        context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
            == android.content.pm.PackageManager.PERMISSION_GRANTED);
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.intent(context))) {
      awaitText("소프트웨어학과");
      for (String[] item : new String[][] {
          {"소프트웨어학과", "디지털정보관 유리문 출입구"}, {"국어국문학과", "1326호"}
      }) {
        tap(item[0]);
        tap("탐방 시작");
        onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
        onView(withId(R.id.map_building_selection))
            .check(matches(withText(containsString(item[1]))));
        onView(withText("퀴즈 준비 학습")).check(doesNotExist());
        pressBack();
        onView(withId(R.id.game_student_tour_title)).check(matches(withText(item[0])));
        onView(withId(R.id.story_back)).perform(reveal(), click());
      }
    }
  }

  @Test public void softwarePreviewHasOnDemandOfficialVideoAndRestoresExpandedReading() throws Exception {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.intent(context, "소프트웨어학과"))) {
      awaitText("소프트웨어학과");
      onView(withId(R.id.game_student_tour_character)).check(matches(isDisplayed()));
      onView(withId(R.id.story_section_body)).check(matches(isDisplayed()));
      onView(withId(R.id.story_extra)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      onView(isAssignableFrom(android.widget.VideoView.class)).check(doesNotExist());
      snapshot("software-preview");
      onView(withText(R.string.student_tour_official_video_software)).perform(reveal(), click());
      // The provider may reject or time out on a network-restricted emulator.
      scenario.onActivity(activity -> {
        android.view.ViewGroup media = activity.findViewById(R.id.story_media);
        assertTrue(media.getChildCount() >= 2);
      });
      if ("true".equals(InstrumentationRegistry.getArguments().getString("checkOfficialMedia"))) {
        boolean[] finished = {false};
        long deadline = android.os.SystemClock.uptimeMillis() + 40_000L;
        while (!finished[0] && android.os.SystemClock.uptimeMillis() < deadline) {
          scenario.onActivity(activity -> {
            android.widget.LinearLayout media = activity.findViewById(R.id.story_media);
            if (media.getChildCount() == 3 && media.getChildAt(2) instanceof android.widget.FrameLayout) {
              android.widget.FrameLayout frame = (android.widget.FrameLayout) media.getChildAt(2);
              android.widget.VideoView video = (android.widget.VideoView) frame.getChildAt(0);
              if (video.isPlaying() && video.getCurrentPosition() > 300) {
                android.util.Log.i("OfficialMediaQA", "Official software video decoded and playing");
                finished[0] = true;
              }
            } else if (media.getChildAt(0) instanceof android.widget.Button
                && activity.getString(R.string.story_video_original).contentEquals(
                    ((android.widget.Button) media.getChildAt(0)).getText())) {
              android.util.Log.i("OfficialMediaQA", "Network playback failed; official board fallback offered");
              finished[0] = true;
            }
          });
          if (!finished[0]) android.os.SystemClock.sleep(250);
        }
        assertTrue("Expected active official media playback or usable original-page fallback", finished[0]);
      }
      // During playback the platform MediaController briefly owns a separate focusable window.
      awaitText("자료와 더 알아보기");
      tap("자료와 더 알아보기");
      scenario.recreate();
      awaitText("소프트웨어학과");
      onView(withId(R.id.story_extra)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
      onView(withText(R.string.story_official)).perform(reveal()).check(matches(isDisplayed()));
    }
  }

  private void snapshot(String name) throws Exception {
    android.graphics.Bitmap capture = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
    if (capture == null) return;
    try (java.io.FileOutputStream out = new java.io.FileOutputStream(
        new java.io.File(context.getExternalFilesDir(null), name + ".png"))) {
      capture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
    } finally {
      capture.recycle();
    }
  }

  @Test public void fieldMissionRestoresRoomInputAndRequiresMatchingOffice() throws Exception {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.fieldIntroductionIntent(context))) {
      awaitText("소프트웨어학과 소개");
      onView(withId(R.id.game_student_tour_character)).check(matches(isDisplayed()));
      onView(withText(R.string.story_field)).check(matches(isDisplayed()));
      snapshot("software-discovered");
      onView(withText("퀴즈 풀기")).check(doesNotExist());
      tap("사무실 찾기");
      onView(withId(R.id.software_office_submit)).perform(reveal(), click());
      onView(withId(R.id.software_office_answer)).perform(reveal(), replaceText("201"), closeSoftKeyboard());
      onView(withId(R.id.software_office_submit)).perform(reveal(), click());
      onView(withText("소프트웨어학과 사무실 방문 확인")).check(doesNotExist());
      scenario.recreate();
      awaitText("201");
      onView(withId(R.id.software_office_answer)).perform(reveal(), replaceText("104호"), closeSoftKeyboard());
      onView(withId(R.id.software_office_submit)).perform(reveal(), click());
      onView(withText("소프트웨어학과 사무실 방문 확인")).perform(reveal()).check(matches(isDisplayed()));
      scenario.recreate();
      awaitText("소프트웨어학과 사무실 방문 확인");
      onView(withText("정답 3 / 3")).check(doesNotExist());
    }
  }

  @Test public void childVisitUsesPublishedOfficeAndResourcesAreSeparateFromLearning() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.intent(context, "아동학과"))) {
      awaitText("아동학과");
      tap("자료와 더 알아보기");
      tap("학과 방문 정보");
      awaitText("방문 안내");
      onView(withText("자연과학대학 3호관 2층")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText("학교 캠퍼스 투어 보기")).check(doesNotExist());
      onView(withText("캠퍼스 지도 보기")).check(doesNotExist());
      onView(withText(R.string.student_tour_office_source)).perform(reveal()).check(matches(isDisplayed()));
      onView(withText("퀴즈 준비 학습")).check(doesNotExist());
      tap("이전");
      tap("학과 자료");
      awaitText("놀이에서 발견하는 성장");
      onView(withText("063-469-4620")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText(R.string.student_tour_official_video)).perform(reveal())
          .check(matches(isDisplayed()));
      onView(withId(R.id.student_tour_more)).check(doesNotExist());
      onView(withText("퀴즈 준비 학습")).check(doesNotExist());
      tap("이전");
      tap("학과 퀴즈");
      awaitText(context.getString(R.string.student_tour_quiz_title));
      onView(withText("탐방 시작")).check(doesNotExist());
    }
  }

  @Test public void childDiscoveryTapRevealsKangrinAndRestoresBeforeDesk() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.learningIntent(context, "아동학과"))) {
      awaitText("놀이에서 발견하는 성장");
      tap("강린 찾기");
      onView(withId(R.id.game_student_tour_character)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      tap("버튼으로 강린 찾기");
      onView(withText("강린을 찾았어요!")).perform(reveal()).check(matches(isDisplayed()));
      scenario.recreate();
      onView(withId(R.id.game_student_tour_character)).perform(reveal()).check(matches(isDisplayed()));
      tap("퀴즈 준비 학습");
      onView(withText("놀이에서 발견하는 성장")).perform(reveal()).check(matches(isDisplayed()));
    }
  }

  @Test public void childKangrinRestoresSourcedCaptionAndReachesDeskByFinishOrSkip() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.learningIntent(context, "아동학과"))) {
      awaitText("놀이에서 발견하는 성장");
      menuItem("강린 소개 보기");
      onView(withId(R.id.game_student_tour_character)).perform(reveal())
          .check(matches(isDisplayed()));
      tap("다음");
      onView(withText("아동학과에서는 영유아가 어떻게 자라고 배우는지 살펴봐요. 아이의 시선에서 놀이를 이해하고, 발달에 맞는 교육 활동을 설계해요."))
          .perform(reveal()).check(matches(isDisplayed()));
      scenario.recreate();
      onView(withId(R.id.game_student_tour_subtitle)).check(matches(withText("아동학과 · 2 / 4")));
      tap("이전");
      onView(withId(R.id.game_student_tour_subtitle)).check(matches(withText("아동학과 · 1 / 4")));
      androidx.test.espresso.Espresso.pressBack();
      menuItem("강린 소개 보기");
      tap("다음");
      tap("다음");
      tap("다음");
      tap("소개 마치고 학습하기");
      onView(withText("학과 학습")).perform(reveal()).check(matches(isDisplayed()));
      tap("발달 모습을 관찰하기");
      onView(withText("강린 · ‘발달 모습을 관찰하기’에 관심이 있군요. ‘놀이에서 발견하는 성장’ 안내에서 이 선택과 연결되는 대목을 찾아보세요."))
          .perform(reveal()).check(matches(isDisplayed()));
      tap("이전");
      menuItem("강린 소개 보기");
      tap("소개 건너뛰기");
      onView(withText("발달 모습을 관찰하기")).perform(reveal()).check(matches(isChecked()));
    }
  }

  @Test public void childTourRestoresAnswersAndShowsActualScore() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.learningIntent(context))) {
      awaitText("아동학과");
      tap("아동학과");
      tap("자료와 더 알아보기");
      tap("퀴즈 준비 학습");
      tap("발달 모습을 관찰하기");
      tap("다음");
      tap("다음");
      tap("퀴즈 풀기");
      tap("아동의 성적만 평가"); // Deliberately incorrect: the live result must not report full marks.
      scenario.recreate();
      onView(withText("아동의 성적만 평가")).perform(reveal()).check(matches(isChecked()));
      tap("다음");
      tap("놀이중심 교육과정");
      tap("다음");
      tap("아동복지");
      tap("결과 보기");
      onView(withText("학과 퀴즈 완료")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText("정답 2 / 3")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText("영유아 발달에 대한 과학적 이해를 강조해요."))
          .perform(reveal()).check(matches(isDisplayed()));
      scenario.recreate();
      onView(withText("학과 퀴즈 완료")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText("정답 2 / 3")).perform(reveal()).check(matches(isDisplayed()));
      androidx.test.espresso.Espresso.pressBack();
      onView(withText("학과 학습")).perform(reveal()).check(matches(isDisplayed()));
      tap("이전");
      menuItem("다른 학과 둘러보기");
      onView(withText("아동학과")).perform(reveal()).check(matches(isDisplayed()));
      tap("닫기");
    }
  }

  private static void awaitText(String text) {
    long deadline = android.os.SystemClock.uptimeMillis() + 10000;
    while (true) {
      try {
        onView(withText(text)).check(matches(isAssignableFrom(View.class)));
        return;
      } catch (androidx.test.espresso.NoMatchingViewException missing) {
        if (android.os.SystemClock.uptimeMillis() >= deadline) throw missing;
        android.os.SystemClock.sleep(100);
      }
    }
  }

  private static void tap(String text) { onView(withText(text)).perform(reveal(), click()); }

  private static void menuItem(String text) {
    onView(withId(R.id.student_tour_more)).perform(reveal(), click());
    onView(withText(text)).perform(click());
  }

  private static final class SignedInIdentity implements IdentityRuntime {
    private final AuthPort auth = new AuthPort() {
      public boolean isConfigured() { return true; }
      public String currentUid() { return "route-test-account"; }
      public Subscription observe(AuthObserver observer) { observer.onChanged("route-test-account"); return () -> {}; }
      public void signIn(boolean reselect, Completion callback) { throw new AssertionError("Unexpected sign-in"); }
      public void signOut(Completion callback) { throw new AssertionError("Unexpected sign-out"); }
    };
    public AuthPort auth() { return auth; }
    public ProfilePort profiles() {
      return new ProfilePort() {
        public void load(String uid, ProfileCallback callback) { callback.onResult(new Profile("Student", "00001", "아동학과"), ProfilePort.Source.SERVER, null); }
        public void save(String uid, Profile profile, AuthPort.Completion callback) {
          throw new AssertionError("Unexpected profile write");
        }
      };
    }
    public Kind kind() { return Kind.FAKE; }
    public void attach(Activity activity) {}
    public void detach(Activity activity) {}
    public void close() {}
  }

}
