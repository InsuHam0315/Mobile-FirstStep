package com.example.firststep.game.tours;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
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
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Exercises real chooser, tour, quiz and result views, including on large-font devices. */
@RunWith(AndroidJUnit4.class)
public final class StudentToursSmokeTest {
  private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

  @Test public void signedInExploreOpensChooserAndCloseReturnsToExplore() {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(
        () -> H07VariantFactory.setTestFactory(SignedInIdentity::new));
    try (ActivityScenario<IdentityActivity> home =
             ActivityScenario.launch(new Intent(context, IdentityActivity.class))) {
      onView(withId(R.id.game_nav_tour)).perform(reveal(), click());
      onView(withId(R.id.student_explore_catalog)).perform(reveal(), click());
      awaitText("닫기");
      tap("닫기");
      onView(withId(R.id.student_explore_catalog)).perform(reveal()).check(matches(isDisplayed()));
    } finally {
      InstrumentationRegistry.getInstrumentation().runOnMainSync(
          () -> H07VariantFactory.setTestFactory(null));
    }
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
        onView(withText("탐방 시작")).perform(reveal()).check(matches(isDisplayed()));
        onView(withText("학과 자료")).perform(reveal()).check(matches(isDisplayed()));
        onView(withText("학과 퀴즈")).perform(reveal()).check(matches(isDisplayed()));
        tap("이전");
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
          {"소프트웨어학과", "151-104호"}, {"국어국문학과", "1326호"}
      }) {
        tap(item[0]);
        tap("탐방 시작");
        onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
        onView(withId(R.id.map_building_selection))
            .check(matches(withText(containsString(item[1]))));
        onView(withText("퀴즈 준비 학습")).check(doesNotExist());
        pressBack();
        onView(withId(R.id.game_student_tour_title)).check(matches(withText(item[0])));
        tap("이전");
      }
    }
  }

  @Test public void fieldDiscoveryIntroducesSoftwareBeforeQuizAndRestoresAnswers() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.fieldIntroductionIntent(context))) {
      awaitText("소프트웨어학과 소개");
      scenario.recreate();
      awaitText("소프트웨어학과 소개");
      onView(withText("함께 만드는 소프트웨어")).perform(reveal()).check(matches(isDisplayed()));
      onView(withId(R.id.student_tour_more)).check(doesNotExist());
      tap("퀴즈 풀기");
      pressBack();
      awaitText("소프트웨어학과 소개");
      tap("퀴즈 풀기");
      tap("프로젝트 중심 교육");
      scenario.recreate();
      awaitText("프로젝트 중심 교육");
      onView(withText("프로젝트 중심 교육")).check(matches(isChecked()));
      tap("다음");
      tap("창의형·융합형·실무형");
      tap("다음");
      tap("소프트웨어 응용과 융합");
      tap("결과 보기");
      onView(withText("정답 3 / 3")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText(R.string.student_tour_field_result)).perform(reveal()).check(matches(isDisplayed()));
      onView(withText(R.string.student_tour_choose_other)).check(doesNotExist());
      tap("탐방 마치기");
      long finishDeadline = android.os.SystemClock.elapsedRealtime() + 5000;
      while (scenario.getState() != androidx.lifecycle.Lifecycle.State.DESTROYED
          && android.os.SystemClock.elapsedRealtime() < finishDeadline) {
        android.os.SystemClock.sleep(50);
      }
      assertTrue("Finish closes the field introduction and quiz",
          scenario.getState() == androidx.lifecycle.Lifecycle.State.DESTROYED);
    }
  }

  @Test public void childVisitUsesPublishedOfficeAndResourcesAreSeparateFromLearning() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.intent(context, "아동학과"))) {
      awaitText("탐방 시작");
      tap("탐방 시작");
      awaitText("방문 안내");
      onView(withText("자연과학대학 3호관 2층")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText(R.string.student_tour_no_destination_map)).perform(reveal())
          .check(matches(isDisplayed()));
      onView(withText("퀴즈 준비 학습")).check(doesNotExist());
      tap("캠퍼스 지도 보기");
      onView(withId(R.id.campus_map)).check(matches(isDisplayed()));
      pressBack();
      tap("이전");
      tap("학과 자료");
      awaitText("아동을 이해하기");
      onView(withText("063-469-4620")).perform(reveal()).check(matches(isDisplayed()));
      onView(withText(R.string.student_tour_official_video)).perform(reveal())
          .check(matches(isDisplayed()));
      onView(withId(R.id.student_tour_more)).check(doesNotExist());
      onView(withText("퀴즈 준비 학습")).check(doesNotExist());
      tap("이전");
      tap("학과 퀴즈");
      awaitText("퀴즈 준비 학습");
      onView(withText("탐방 시작")).check(doesNotExist());
    }
  }

  @Test public void childDiscoveryTapRevealsKangrinAndRestoresBeforeDesk() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.learningIntent(context, "아동학과"))) {
      awaitText("아동을 이해하기");
      menuItem("강린 찾기");
      onView(withId(R.id.game_student_tour_character)).check(matches(withEffectiveVisibility(Visibility.GONE)));
      tap("버튼으로 강린 찾기");
      onView(withText("강린을 찾았어요!")).perform(reveal()).check(matches(isDisplayed()));
      scenario.recreate();
      onView(withId(R.id.game_student_tour_character)).perform(reveal()).check(matches(isDisplayed()));
      tap("퀴즈 준비 학습");
      onView(withText("아동을 이해하기")).perform(reveal()).check(matches(isDisplayed()));
    }
  }

  @Test public void childKangrinRestoresSourcedCaptionAndReachesDeskByFinishOrSkip() {
    try (ActivityScenario<StudentTourActivity> scenario =
             ActivityScenario.launch(StudentTourActivity.learningIntent(context, "아동학과"))) {
      awaitText("아동을 이해하기");
      menuItem("강린 소개 보기");
      onView(withId(R.id.game_student_tour_character)).perform(reveal())
          .check(matches(isDisplayed()));
      tap("다음");
      onView(withText("학과는 아동 중심의 철학과 영유아 발달에 대한 과학적 이해를 강조해요."))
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
      onView(withText("강린 · ‘발달 모습을 관찰하기’에 관심이 있군요. ‘아동을 이해하기’ 안내에서 이 선택과 연결되는 대목을 찾아보세요."))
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

  /** Scroll to each control and require a real, substantially visible Espresso click target. */
  private static ViewAction reveal() {
    return new ViewAction() {
      @Override public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
      @Override public String getDescription() { return "reveal tour control"; }
      @Override public void perform(UiController ui, View view) {
        ViewParent parent = view.getParent();
        while (parent != null && !(parent instanceof ScrollView)) parent = parent.getParent();
        if (parent instanceof ScrollView) {
          ScrollView scroll = (ScrollView) parent;
          Rect bounds = new Rect();
          view.getDrawingRect(bounds);
          scroll.offsetDescendantRectToMyCoords(view, bounds);
          int height = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
          scroll.scrollTo(0, Math.max(0, bounds.centerY() - height / 2 - scroll.getPaddingTop()));
        }
        ui.loopMainThreadForAtLeast(200);
        assertTrue("Tour control must be reachable", isDisplayingAtLeast(90).matches(view));
      }
    };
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
        public void load(String uid, ProfileCallback callback) { callback.onResult(null, ProfilePort.Source.SERVER, null); }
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
