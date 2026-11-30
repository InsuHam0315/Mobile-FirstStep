package com.example.firststep.game.ui.tours;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class LightCoverTest {
  private static final long MS = 1_000_000L;

  @Test public void heldCoverAfterNormalLightTriggers() {
    LightCover cover = new LightCover();
    assertFalse(cover.observe(300f, 0L));
    assertFalse(cover.observe(5f, 100 * MS));
    assertFalse(cover.observe(4f, 400 * MS));
    assertTrue(cover.observe(4f, 750 * MS));
  }

  @Test public void briefShadowDoesNotTrigger() {
    LightCover cover = new LightCover();
    cover.observe(300f, 0L);
    assertFalse(cover.observe(5f, 100 * MS));
    assertFalse(cover.observe(290f, 300 * MS));
    assertFalse(cover.observe(5f, 500 * MS));
    assertFalse(cover.observe(5f, 900 * MS));
  }

  @Test public void alreadyDarkPlaceCannotTellACover() {
    LightCover cover = new LightCover();
    cover.observe(10f, 0L);
    assertFalse(cover.observe(0f, 100 * MS));
    assertFalse(cover.observe(0f, 2000 * MS));
  }

  @Test public void gradualDimmingIsNotACover() {
    LightCover cover = new LightCover();
    boolean triggered = false;
    for (int step = 0; step <= 60; step++) {
      float lux = 1000f - step * 16f;
      triggered |= cover.observe(lux, step * 500 * MS);
    }
    assertFalse(triggered);
  }

  @Test public void invalidReadingsAreIgnored() {
    LightCover cover = new LightCover();
    cover.observe(300f, 0L);
    assertFalse(cover.observe(Float.NaN, 100 * MS));
    assertFalse(cover.observe(-1f, 800 * MS));
  }
}
