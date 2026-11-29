package com.example.firststep.game.device.authored;

/** The horizontal position and fix quality required to enter one foreground visit. */
public class ArrivalRegion {
  private static final double EARTH_RADIUS_METERS = 6371008.8;
  public final double latitude;
  public final double longitude;
  public final double radiusMeters;
  public final float maxAccuracyMeters;
  public final long maxFixAgeNanos;

  public ArrivalRegion(double latitude, double longitude, double radiusMeters,
      float maxAccuracyMeters, long maxFixAgeNanos) {
    if (!validCoordinate(latitude, longitude) || !Double.isFinite(radiusMeters)
        || radiusMeters <= 0 || !Float.isFinite(maxAccuracyMeters) || maxAccuracyMeters <= 0
        || maxFixAgeNanos <= 0) {
      throw new IllegalArgumentException("Invalid arrival region");
    }
    this.latitude = latitude;
    this.longitude = longitude;
    this.radiusMeters = radiusMeters;
    this.maxAccuracyMeters = maxAccuracyMeters;
    this.maxFixAgeNanos = maxFixAgeNanos;
  }

  static boolean validCoordinate(double latitude, double longitude) {
    return Double.isFinite(latitude) && latitude >= -90 && latitude <= 90
        && Double.isFinite(longitude) && longitude >= -180 && longitude <= 180;
  }

  public double distanceMetersTo(double latitude2, double longitude2) {
    double lat1 = Math.toRadians(latitude);
    double lat2 = Math.toRadians(latitude2);
    double deltaLat = lat2 - lat1;
    double deltaLon = Math.toRadians(longitude2 - longitude);
    double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
        + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
    return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.min(1.0, Math.max(0.0, a))));
  }
}
