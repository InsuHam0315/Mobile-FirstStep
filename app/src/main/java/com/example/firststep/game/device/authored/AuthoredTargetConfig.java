package com.example.firststep.game.device.authored;

import java.util.Objects;
import java.util.Optional;

/** Surveyed destination configuration. The production provider currently contains no target. */
public final class AuthoredTargetConfig extends ArrivalRegion {
  public interface Provider {
    Optional<AuthoredTargetConfig> get(String targetId);
  }

  public final String targetId;
  public final String surveyReference;
  /** Magnetic azimuth in degrees, using the rotation-vector orientation reference. */
  public final double headingDegrees;

  public AuthoredTargetConfig(String targetId, String surveyReference, double latitude,
      double longitude, double radiusMeters, double headingDegrees, float maxAccuracyMeters,
      long maxFixAgeNanos) {
    super(latitude, longitude, radiusMeters, maxAccuracyMeters, maxFixAgeNanos);
    this.targetId = required(targetId);
    this.surveyReference = required(surveyReference);
    if (!Double.isFinite(headingDegrees) || headingDegrees < 0 || headingDegrees >= 360) {
      throw new IllegalArgumentException("Invalid surveyed target heading");
    }
    this.headingDegrees = headingDegrees;
  }

  private static String required(String value) {
    Objects.requireNonNull(value);
    if (value.trim().isEmpty()) throw new IllegalArgumentException("Missing configuration provenance");
    return value;
  }

  /** Activation requires an independently surveyed, reviewed provider. */
  public static Provider production() {
    return targetId -> Optional.empty();
  }
}
