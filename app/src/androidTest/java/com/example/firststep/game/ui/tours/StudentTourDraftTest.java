package com.example.firststep.game.ui.tours;

import static org.junit.Assert.*;
import android.content.Context;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class StudentTourDraftTest {
  @Test public void draftsAreScopedAndRejectCompletedOrIncompatibleData() {
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    String prefs = "student_tour_drafts_v1";
    String owner = "draft-test-owner-a";
    String other = "draft-test-owner-b";
    String valid = "{\"version\":\"student_tours_v1\",\"page\":\"QUIZ\","
        + "\"section\":1,\"question\":2,\"caption\":0,\"observations\":[1,-1,0],"
        + "\"answers\":[0,1,-1],\"discovered\":true}";
    try {
      context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit().putString(owner, valid).commit();
      Bundle restored = StudentTourDraft.read(context, owner);
      assertNotNull(restored);
      assertEquals("QUIZ", restored.getString("page"));
      assertEquals(2, restored.getInt("question"));
      assertArrayEquals(new int[] {0, 1, -1}, restored.getIntArray("answers"));
      assertTrue(restored.getBoolean("discovered"));
      assertNull(StudentTourDraft.read(context, other));
      context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit()
          .putString(owner, valid.replace("QUIZ", "RESULT")).commit();
      assertNull(StudentTourDraft.read(context, owner));
      context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit()
          .putString(owner, valid.replace("student_tours_v1", "other")).commit();
      assertNull(StudentTourDraft.read(context, owner));
    } finally {
      context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit().remove(owner).remove(other).commit();
    }
  }
}
