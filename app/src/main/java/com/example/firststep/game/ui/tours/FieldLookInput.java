package com.example.firststep.game.ui.tours;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;

/** Starts and stops foreground orientation updates for the software field tour. */
public final class FieldLookInput implements SensorEventListener {
  @FunctionalInterface
  public interface Listener {
    void onHeading(float degrees);
  }

  private final SensorManager sensors;
  private final Handler mainHandler = new Handler(Looper.getMainLooper());
  private final Listener listener;
  private final FieldLookYaw yaw = new FieldLookYaw();
  private final float[] rotation = new float[9];
  private Sensor activeSensor;

  public FieldLookInput(Activity activity, Listener listener) {
    sensors = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
    this.listener = listener;
  }

  public boolean start() {
    if (activeSensor != null) return true;
    if (sensors == null) return false;
    yaw.rebase();
    // This is a relative turn. Prefer the rotation vector without a magnetic reference.
    return register(Sensor.TYPE_GAME_ROTATION_VECTOR) || register(Sensor.TYPE_ROTATION_VECTOR);
  }

  private boolean register(int type) {
    try {
      Sensor sensor = sensors.getDefaultSensor(type);
      if (sensor == null
          || !sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI, mainHandler)) {
        return false;
      }
      activeSensor = sensor;
      return true;
    } catch (RuntimeException unavailable) {
      return false;
    }
  }

  public void stop() {
    if (activeSensor == null) return;
    activeSensor = null;
    sensors.unregisterListener(this);
  }

  @Override
  public void onSensorChanged(SensorEvent event) {
    if (activeSensor == null || event.sensor != activeSensor || event.values.length < 3) return;
    SensorManager.getRotationMatrixFromVector(rotation, event.values);
    float heading = yaw.observe(rotation);
    if (Float.isFinite(heading)) listener.onHeading(heading);
  }

  @Override
  public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
