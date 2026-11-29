package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Accelerometer input for the desk tour. This adapter has no arrival or progress integration. */
final class TourShakeInput implements SensorEventListener {
  private static final float TRIGGER_SQUARED = 16f * 16f;
  private static final float REARM_SQUARED = 12f * 12f;
  private static final long MIN_GAP_NS = 150_000_000L;
  private static final long MAX_GAP_NS = 1_500_000_000L;

  private final SensorManager manager;
  private final Runnable onShake;
  private boolean active;
  private boolean rearmed;
  private long pulse;

  TourShakeInput(Context context, Runnable onShake) {
    manager = context.getSystemService(SensorManager.class);
    this.onShake = onShake;
  }

  boolean start() {
    if (active) return true;
    if (manager == null) return false;
    try {
      Sensor sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
      if (sensor == null) return false;
      active = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    } catch (RuntimeException unavailable) {
      stop();
    }
    return active;
  }

  void stop() {
    if (active) manager.unregisterListener(this);
    active = false;
    rearmed = false;
    pulse = 0L;
  }

  @Override
  public void onSensorChanged(SensorEvent event) {
    if (!active) return;
    float[] values = event.values;
    float strength = values[0] * values[0] + values[1] * values[1] + values[2] * values[2];
    if (strength <= REARM_SQUARED) rearmed = true;
    if (strength < TRIGGER_SQUARED || !rearmed) return;
    rearmed = false;
    long gap = event.timestamp - pulse;
    if (pulse > 0L && gap >= MIN_GAP_NS && gap <= MAX_GAP_NS) {
      stop();
      onShake.run();
    } else if (pulse == 0L || gap > MAX_GAP_NS) {
      pulse = event.timestamp;
    }
  }

  @Override
  public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
