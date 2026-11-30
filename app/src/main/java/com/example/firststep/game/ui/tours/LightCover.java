package com.example.firststep.game.ui.tours;

/** Detects a hand covering the light sensor: a sudden, held drop well below the recent brightness. */
final class LightCover {
  static final float MIN_BASELINE_LUX = 15f;
  static final float COVERED_RATIO = 0.2f;
  static final long HOLD_NS = 600_000_000L;
  // The baseline follows gradual changes such as walking indoors, so only a sudden drop counts.
  private static final double FOLLOW_NS = 3_000_000_000d;

  private float baseline = Float.NaN;
  private long lastNs;
  private long coveredSinceNs = -1L;

  boolean observe(float lux, long timeNs) {
    if (Float.isNaN(lux) || lux < 0f) return false;
    if (Float.isNaN(baseline) || lux >= baseline) {
      baseline = lux;
    } else {
      double alpha = 1d - Math.exp(-Math.max(0L, timeNs - lastNs) / FOLLOW_NS);
      baseline += (float) ((lux - baseline) * alpha);
    }
    lastNs = timeNs;
    boolean covered = baseline >= MIN_BASELINE_LUX && lux <= baseline * COVERED_RATIO;
    if (!covered) {
      coveredSinceNs = -1L;
      return false;
    }
    if (coveredSinceNs < 0L) coveredSinceNs = timeNs;
    return timeNs - coveredSinceNs >= HOLD_NS;
  }
}
