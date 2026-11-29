package com.example.firststep.map;

import com.example.firststep.game.device.authored.ArrivalRegion;
import java.util.concurrent.TimeUnit;

public final class SoftwareFieldEntrance {
    // Digital Information Hall glass-door entrance, measured on the A51 (estimated accuracy 6 m).
    // The 25 m operating radius is provisional until approach and sidewalk checks are repeated.
    public static final ArrivalRegion REGION = new ArrivalRegion(
            35.945430, 126.682754, 25, 15, TimeUnit.SECONDS.toNanos(10));

    private SoftwareFieldEntrance() {}
}
