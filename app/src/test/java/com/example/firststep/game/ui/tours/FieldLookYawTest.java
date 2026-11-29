package com.example.firststep.game.ui.tours;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class FieldLookYawTest {
  private static final float TOLERANCE = 0.001f;

  @Test
  public void yawFollowsRearCameraAcrossTiltRollAndHeadingWrap() {
    FieldLookYaw input = new FieldLookYaw();
    assertEquals(0f, input.observe(matrix(170, 80, 0)), TOLERANCE);
    assertEquals(0f, input.observe(matrix(170, 60, 90)), TOLERANCE);
    assertEquals(30f, input.observe(matrix(-160, 45, 90)), TOLERANCE);
  }

  @Test
  public void switchesToTopEdgeWithoutSingularHeadingJump() {
    FieldLookYaw input = new FieldLookYaw();
    input.observe(matrix(0, 45, 0));
    assertEquals(0f, input.observe(matrix(0, 12, 0)), TOLERANCE);
    assertEquals(0f, input.observe(matrix(0, -12, 0)), TOLERANCE);
    assertEquals(30f, input.observe(matrix(30, 0, 0)), TOLERANCE);
    assertEquals(30f, input.observe(matrix(30, -40, 0)), TOLERANCE);
    assertEquals(45f, input.observe(matrix(45, -45, 0)), TOLERANCE);
  }

  @Test
  public void restartRebasesAndPreservesAccumulatedHeading() {
    FieldLookYaw input = new FieldLookYaw();
    input.observe(matrix(0, 0, 0));
    assertEquals(-35f, input.observe(matrix(-35, 0, 0)), TOLERANCE);
    input.rebase();
    assertEquals(-35f, input.observe(matrix(125, 55, 0)), TOLERANCE);
    assertEquals(-15f, input.observe(matrix(145, 55, 0)), TOLERANCE);
  }

  private static float[] matrix(double yaw, double pitch, double roll) {
    double heading = Math.toRadians(yaw);
    double tilt = Math.toRadians(pitch);
    double bank = Math.toRadians(roll);
    double east = Math.sin(heading);
    double north = Math.cos(heading);
    double vertical = Math.sin(tilt);
    double horizontal = Math.cos(tilt);
    double sine = Math.sin(bank);
    double cosine = Math.cos(bank);
    // Yaw around world up, pitch around device X, roll around the optical axis.
    return new float[] {
      (float) (north * cosine + east * horizontal * sine),
      (float) (-north * sine + east * horizontal * cosine),
      (float) (-east * vertical),
      (float) (-east * cosine + north * horizontal * sine),
      (float) (east * sine + north * horizontal * cosine),
      (float) (-north * vertical),
      (float) (vertical * sine),
      (float) (vertical * cosine),
      (float) horizontal
    };
  }
}
