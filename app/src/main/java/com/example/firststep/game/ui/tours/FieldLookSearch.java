package com.example.firststep.game.ui.tours;

/** A local target bearing relative to the current view direction. */
public final class FieldLookSearch {
  private static final float STARTING_OFFSET = 60f;
  private static final float VIEW_HALF_ANGLE = 30f;

  private float remaining;
  private float lastHeading = Float.NaN;

  public static FieldLookSearch newVisit() {
    java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
    float offset = 53f + random.nextFloat() * 22f;
    return new FieldLookSearch(random.nextBoolean() ? offset : -offset);
  }

  /** Restores the offset without reusing a sensor bearing from an earlier session. */
  public FieldLookSearch(float remainingDegrees) {
    remaining = Float.isFinite(remainingDegrees) ? wrap(remainingDegrees) : STARTING_OFFSET;
  }

  public void observe(float heading) {
    if (!Float.isFinite(heading)) return;
    float normalized = wrap(heading);
    if (Float.isFinite(lastHeading)) step(normalized - lastHeading);
    lastHeading = normalized;
  }

  /** Turns the view to the right for positive angles and to the left for negative angles. */
  public void step(float degrees) {
    if (Float.isFinite(degrees)) remaining = wrap(remaining - wrap(degrees));
  }

  public boolean isVisible() {
    return Math.abs(remaining) <= VIEW_HALF_ANGLE;
  }

  public float horizontalFraction() {
    return Math.max(0f, Math.min(1f, (remaining + VIEW_HALF_ANGLE) / (2f * VIEW_HALF_ANGLE)));
  }

  public float remainingDegrees() {
    return remaining;
  }

  static float wrap(float degrees) {
    float wrapped = degrees % 360f;
    if (wrapped >= 180f) return wrapped - 360f;
    if (wrapped < -180f) return wrapped + 360f;
    return wrapped;
  }
}
