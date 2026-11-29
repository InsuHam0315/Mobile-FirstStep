package com.example.firststep.game.ui.tours;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class FieldLookSearchTest {
  @Test
  public void newVisitAlwaysStartsBeyondBothEdgesOfTheCamera() {
    for (int i = 0; i < 128; i++) {
      FieldLookSearch search = FieldLookSearch.newVisit();
      assertFalse(search.isVisible());
      assertTrue(Math.abs(search.remainingDegrees()) >= 53f);
      assertTrue(Math.abs(search.remainingDegrees()) <= 75f);
    }
  }

  @Test
  public void scanCrossesBearingWrapAndMovesThroughBothEdges() {
    FieldLookSearch search = new FieldLookSearch(60f);
    search.observe(170f);
    assertFalse(search.isVisible());
    assertEquals(1f, search.horizontalFraction(), 0f);

    search.observe(-160f);
    assertTrue(search.isVisible());
    assertEquals(1f, search.horizontalFraction(), 0f);
    search.observe(-130f);
    assertEquals(0.5f, search.horizontalFraction(), 0f);
    search.observe(-100f);
    assertTrue(search.isVisible());
    assertEquals(0f, search.horizontalFraction(), 0f);
    search.observe(-99f);
    assertFalse(search.isVisible());
    assertEquals(-31f, search.remainingDegrees(), 0f);
  }

  @Test
  public void manualScanAndFreshSensorBearingPreserveRestoredOffset() {
    FieldLookSearch search = new FieldLookSearch(60f);
    search.observe(25f);
    search.step(40f);
    assertTrue(search.isVisible());

    FieldLookSearch restored = new FieldLookSearch(search.remainingDegrees());
    restored.observe(-100f);
    assertEquals(20f, restored.remainingDegrees(), 0f);
    restored.step(-12f);
    assertFalse(restored.isVisible());
    restored.observe(-65f);
    assertTrue(restored.isVisible());
    assertEquals(-3f, restored.remainingDegrees(), 0f);
  }

  @Test
  public void returnsShortestOffsetAndIgnoresInvalidInput() {
    FieldLookSearch search = new FieldLookSearch(Float.NaN);
    search.step(-150f);
    assertEquals(-150f, search.remainingDegrees(), 0f);
    search.observe(0f);
    search.observe(Float.NaN);
    search.step(Float.POSITIVE_INFINITY);
    search.observe(20f);
    assertEquals(-170f, search.remainingDegrees(), 0f);
  }
}
