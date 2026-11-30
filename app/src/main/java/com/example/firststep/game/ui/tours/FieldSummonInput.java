package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Calls Kangrin when the student shakes the phone or covers the light sensor. */
final class FieldSummonInput implements SensorEventListener {
  private final SensorManager manager;
  private final Runnable onSummon;
  private final TourShakeInput shake;
  private LightCover cover;
  private boolean lightActive;

  FieldSummonInput(Context context, Runnable onSummon) {
    manager = context.getSystemService(SensorManager.class);
    this.onSummon = onSummon;
    shake = new TourShakeInput(context, this::summon);
  }

  /** Returns false when the device has neither sensor, so the caller must offer a button. */
  boolean start() {
    boolean shaking = shake.start();
    if (!lightActive && manager != null) {
      try {
        Sensor light = manager.getDefaultSensor(Sensor.TYPE_LIGHT);
        if (light != null) {
          cover = new LightCover();
          lightActive = manager.registerListener(this, light, SensorManager.SENSOR_DELAY_UI);
        }
      } catch (RuntimeException unavailable) {
        lightActive = false;
      }
    }
    return shaking || lightActive;
  }

  void stop() {
    shake.stop();
    if (lightActive) manager.unregisterListener(this);
    lightActive = false;
  }

  private void summon() {
    stop();
    onSummon.run();
  }

  @Override public void onSensorChanged(SensorEvent event) {
    if (lightActive && cover.observe(event.values[0], event.timestamp)) summon();
  }

  @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
