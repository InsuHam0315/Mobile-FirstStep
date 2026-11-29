package com.example.firststep.game.device.authored;

/** Pure conservative arrival decision from a fresh, non-mock foreground location. */
public final class ArrivalPolicy {

  public enum Verdict { ADMITTED, NOT_ARRIVED, STALE, LOW_ACCURACY, MOCK, INVALID }

  public static final class Fix {
    public final double latitude;
    public final double longitude;
    public final float accuracyMeters;
    public final long elapsedRealtimeNanos;
    public final boolean mock;

    public Fix(double latitude, double longitude, float accuracyMeters,
        long elapsedRealtimeNanos, boolean mock) {
      this.latitude = latitude;
      this.longitude = longitude;
      this.accuracyMeters = accuracyMeters;
      this.elapsedRealtimeNanos = elapsedRealtimeNanos;
      this.mock = mock;
    }
  }

  private ArrivalPolicy() {}

  public static Verdict evaluate(ArrivalRegion config, Fix fix, long nowElapsedNanos) {
    if (config == null || fix == null || !ArrivalRegion.validCoordinate(fix.latitude, fix.longitude)
        || !Float.isFinite(fix.accuracyMeters) || fix.accuracyMeters < 0
        || fix.elapsedRealtimeNanos <= 0 || nowElapsedNanos <= 0) return Verdict.INVALID;
    if (fix.mock) return Verdict.MOCK;
    if (fix.elapsedRealtimeNanos > nowElapsedNanos
        || nowElapsedNanos - fix.elapsedRealtimeNanos > config.maxFixAgeNanos) return Verdict.STALE;
    if (fix.accuracyMeters > config.maxAccuracyMeters) return Verdict.LOW_ACCURACY;
    double distance = config.distanceMetersTo(fix.latitude, fix.longitude);
    return distance + fix.accuracyMeters <= config.radiusMeters ? Verdict.ADMITTED : Verdict.NOT_ARRIVED;
  }
}
