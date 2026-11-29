package com.example.firststep.game.ui.tours;

/** Relative yaw from a row-major device-to-world rotation matrix. */
final class FieldLookYaw {
  private static final float FALLBACK_ENTER = 0.25f;
  private static final float FALLBACK_EXIT = 0.40f;

  private boolean useTopEdge;
  private boolean hasSample;
  private final float[] previous = new float[9];
  private float heading;

  void rebase() {
    hasSample = false;
  }

  float observe(float[] rotation) {
    for (float value : rotation) {
      if (!Float.isFinite(value)) return Float.NaN;
    }

    // The rear camera looks along device -Z. Near vertical, its horizontal
    // projection is too short, so follow the device's physical top edge (+Y).
    // Both headings are independent of Android's display rotation.
    float cameraProjection = projection(rotation, 2);
    useTopEdge = cameraProjection < (useTopEdge ? FALLBACK_EXIT : FALLBACK_ENTER);
    int axis = useTopEdge ? 1 : 2;
    int direction = useTopEdge ? 1 : -1;
    // Compare the same axis on both samples, even when the active axis changes.
    // This avoids a jump when tilting through the region where yaw is undefined.
    if (hasSample && projection(previous, axis) >= FALLBACK_ENTER) {
      float turn = bearing(rotation, axis, direction) - bearing(previous, axis, direction);
      heading = FieldLookSearch.wrap(heading + FieldLookSearch.wrap(turn));
    }
    System.arraycopy(rotation, 0, previous, 0, previous.length);
    hasSample = true;
    return heading;
  }

  private static float projection(float[] rotation, int axis) {
    return (float) Math.hypot(rotation[axis], rotation[3 + axis]);
  }

  private static float bearing(float[] rotation, int axis, int direction) {
    // World X points east and world Y points north.
    return (float) Math.toDegrees(
        Math.atan2(direction * rotation[axis], direction * rotation[3 + axis]));
  }
}
