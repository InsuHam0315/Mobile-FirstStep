package com.example.firststep.game.identity;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.firststep.R;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.tours.CampusJourneyStore;
import com.example.firststep.game.ui.tours.CommonLibraryActivity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LibraryMemoryGameTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final int[] ids = {R.id.memory_card_0, R.id.memory_card_1, R.id.memory_card_2, R.id.memory_card_3};

    @After public void resetFactory() {
        instrumentation.runOnMainSync(() -> H07VariantFactory.setTestFactory(null));
    }

    @Test public void matchesRememberedPairsAfterRecreationWithoutChangingStamp() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        FakeIdentityRuntime fake = new FakeIdentityRuntime();
        fake.uid = "memory-test-" + UUID.randomUUID();
        instrumentation.runOnMainSync(() -> H07VariantFactory.setTestFactory(() -> fake));
        CampusJourneyStore store = new CampusJourneyStore(context, fake.uid);
        try (ActivityScenario<CommonLibraryActivity> initial = ActivityScenario.launch(
                CommonLibraryActivity.intent(context, fake.uid))) {
            initial.onActivity(a -> assertFalse(a.findViewById(R.id.memory_toggle).isShown()));
        }
        for (int i = 0; i < 3; i++) store.advance(CampusJourneyStore.LIBRARY, i);
        long originalStamp = store.completedAt(CampusJourneyStore.LIBRARY);
        assertTrue(originalStamp > 0);
        try (ActivityScenario<CommonLibraryActivity> scene = ActivityScenario.launch(
                CommonLibraryActivity.intent(context, fake.uid))) {
            scene.onActivity(a -> {
                assertFalse(a.findViewById(R.id.memory_board).isShown());
                a.findViewById(R.id.memory_toggle).performClick();
                for (int id : ids) assertTrue(card(a, id).getContentDescription().toString().contains("뒤집기"));
            });
            // Inspect both pairs by playing. The shuffled board may yield zero or two initial matches.
            String[] faces = new String[4];
            scene.onActivity(a -> {
                for (int i = 0; i < 4; i++) {
                    card(a, ids[i]).performClick();
                    faces[i] = card(a, ids[i]).getText().toString().replace("✓ ", "");
                }
            });
            int[] slots = new int[4];
            String[] expected = context.getResources().getStringArray(R.array.memory_faces);
            for (int i = 0; i < expected.length; i++) {
                slots[i] = java.util.Arrays.asList(faces).indexOf(expected[i]);
                assertTrue(slots[i] >= 0);
            }
            scene.recreate();
            scene.onActivity(a -> {
                assertTrue(a.findViewById(R.id.memory_board).isShown());
                if (card(a, ids[slots[0]]).isClickable()) {
                    card(a, ids[slots[0]]).performClick();
                    card(a, ids[slots[1]]).performClick();
                    card(a, ids[slots[2]]).performClick();
                    card(a, ids[slots[3]]).performClick();
                }
                String hints = ((TextView) a.findViewById(R.id.memory_hint)).getText().toString();
                assertTrue(hints.contains(context.getString(R.string.memory_desk_hint)));
                assertTrue(hints.contains(context.getString(R.string.memory_room_hint)));
                for (int id : ids) assertFalse(card(a, id).isClickable());
                View board = a.findViewById(R.id.memory_board);
                board.requestRectangleOnScreen(new Rect(0, 0, board.getWidth(), board.getHeight()), true);
            });
            if ("true".equals(InstrumentationRegistry.getArguments().getString("captureLibraryMemory"))) {
                androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.memory_restart))
                        .perform(androidx.test.espresso.action.ViewActions.scrollTo());
                instrumentation.waitForIdleSync();
                Bitmap image = instrumentation.getUiAutomation().takeScreenshot();
                assertNotNull(image);
                try (FileOutputStream file = new FileOutputStream(new File(context.getExternalFilesDir(null), "library-memory.png"))) {
                    assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, file));
                } finally {
                    image.recycle();
                }
            }
            scene.onActivity(a -> {
                a.findViewById(R.id.memory_restart).performClick();
                assertEquals(context.getString(R.string.memory_progress, 0, 0),
                        ((TextView) a.findViewById(R.id.memory_progress)).getText().toString());
                for (int id : ids) assertTrue(card(a, id).isClickable());
            });
        }
        assertEquals(originalStamp, store.completedAt(CampusJourneyStore.LIBRARY));
    }

    private static Button card(CommonLibraryActivity activity, int id) {
        return activity.findViewById(id);
    }
}
