package com.example.firststep.game.identity;

import static org.junit.Assert.*;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.firststep.R;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.tours.CampusJourneyStore;
import com.example.firststep.game.ui.tours.CampusArcadeActivity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class CampusArcadeTest {
    @After public void clear() { H07VariantFactory.setTestFactory(null); }

    @Test public void studentsCanPlayImmediatelyRestoreRoundAndCollectWithoutVisitCredit() {
        Context context = ApplicationProvider.getApplicationContext();
        FakeIdentityRuntime runtime = new FakeIdentityRuntime();
        String uid = "arcade-" + UUID.randomUUID();
        runtime.uid = uid;
        H07VariantFactory.setTestFactory(() -> runtime);
        try (ActivityScenario<CampusArcadeActivity> scene = ActivityScenario.launch(CampusArcadeActivity.intent(context, uid))) {
            String[] titles = context.getResources().getStringArray(R.array.arcade_titles);
            for (String title : titles) {
                scene.onActivity(a -> {
                    ViewGroup body = a.findViewById(R.id.arcade_body);
                    ((View) find(body, title + "   ›").getParent()).performClick();
                    assertNotNull(find(body, title));
                    find(body, "게임 목록").performClick();
                });
            }
            final List<String> stops = new ArrayList<>();
            scene.onActivity(a -> {
                ViewGroup body = a.findViewById(R.id.arcade_body);
                ((View) find(body, "건물번호 스피드런   ›").getParent()).performClick();
                for (int i = 0; i < body.getChildCount(); i++) {
                    View child = body.getChildAt(i);
                    if (child instanceof Button) {
                        String value = ((Button) child).getText().toString();
                        if (value.matches("[0-9]+\\s+.*")) stops.add(value);
                    }
                }
                assertEquals(4, stops.size());
                stops.sort(Comparator.comparingInt(s -> Integer.parseInt(s.split(" ")[0])));
                find(body, stops.get(3)).performClick();
                assertNotNull(find(body, "남은 건물 중 가장 작은 번호를 찾아보세요."));
                find(body, stops.get(0)).performClick();
            });
            scene.recreate();
            scene.onActivity(a -> {
                ViewGroup body = a.findViewById(R.id.arcade_body);
                assertFalse(find(body, stops.get(0)).isEnabled());
                for (int i = 1; i < stops.size(); i++) find(body, stops.get(i)).performClick();
                find(body, "다른 게임 고르기").performClick();
                find(body, "내 캠퍼스 엽서  ·  1장").performClick();
                assertNotNull(find(body, "1장 수집 · 이 기기에 저장"));
                assertEquals(0, new CampusJourneyStore(a, uid).step(CampusJourneyStore.LIBRARY));
            });
        }
    }

    @Test public void matchingPhotoCluesAndLoadsAwardsPostcards() {
        Context context = ApplicationProvider.getApplicationContext();
        FakeIdentityRuntime runtime = new FakeIdentityRuntime();
        runtime.uid = "puzzles-" + UUID.randomUUID();
        H07VariantFactory.setTestFactory(() -> runtime);
        try (ActivityScenario<CampusArcadeActivity> scene = ActivityScenario.launch(CampusArcadeActivity.intent(context, runtime.uid))) {
            scene.onActivity(a -> {
                ViewGroup body = a.findViewById(R.id.arcade_body);
                open(body, "뒤섞인 캠퍼스 엽서");
                String[] pieces = {"위 왼쪽", "위 오른쪽", "아래 왼쪽", "아래 오른쪽"};
                for (int slot = 0; slot < 4; slot++) {
                    List<View> buttons = photoTiles(body);
                    if (buttons.isEmpty()) break;
                    if (buttons.get(slot).getContentDescription().toString().contains(pieces[slot])) continue;
                    int source = 0;
                    while (!buttons.get(source).getContentDescription().toString().contains(pieces[slot])) source++;
                    buttons.get(slot).performClick();
                    photoTiles(body).get(source).performClick();
                }
                find(body, "다른 게임 고르기").performClick();
                open(body, "강린의 분실물 추리");
                find(body, "두 번째 단서 펼치기").performClick();
                String answer = null;
                for (String record : context.getResources().getStringArray(R.array.arcade_cases)) {
                    String[] fields = record.split("\\|", -1);
                    List<TextView> matches = new ArrayList<>();
                    collect(body, fields[2], matches);
                    if (!matches.isEmpty()) answer = com.example.firststep.map.CampusBuildingDirectory.find(fields[0]).name;
                }
                assertNotNull(answer);
                find(body, answer).performClick();
                find(body, "다른 게임 고르기").performClick();
                open(body, "가방 저울");
                TextView load = (TextView) body.getChildAt(3);
                int target = Integer.parseInt(load.getText().toString().split("목표 ")[1].split("칸")[0]);
                for (int weight = 5; weight >= 1; weight--) {
                    if (target >= weight) {
                        ((Button) body.getChildAt(3 + weight)).performClick();
                        target -= weight;
                    }
                }
                find(body, "저울 확인하기").performClick();
                assertNotNull(find(body, "다른 게임 고르기"));
            });
        }
    }

    private static void open(ViewGroup body, String game) {
        ((View) find(body, game + "   ›").getParent()).performClick();
    }

    private static List<View> photoTiles(ViewGroup parent) {
        List<View> result = new ArrayList<>();
        for (int i = 0; i < parent.getChildCount(); i++) {
            View view = parent.getChildAt(i);
            if (view instanceof android.widget.ImageButton) result.add(view);
            else if (view instanceof ViewGroup) result.addAll(photoTiles((ViewGroup) view));
        }
        return result;
    }

    private static TextView find(ViewGroup parent, String title) {
        List<TextView> matches = new ArrayList<>();
        collect(parent, title, matches);
        assertEquals(title, 1, matches.size());
        return matches.get(0);
    }

    private static void collect(ViewGroup parent, String title, List<TextView> matches) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View view = parent.getChildAt(i);
            if (view instanceof TextView && title.contentEquals(((TextView) view).getText())) matches.add((TextView) view);
            else if (view instanceof ViewGroup) collect((ViewGroup) view, title, matches);
        }
    }
}
