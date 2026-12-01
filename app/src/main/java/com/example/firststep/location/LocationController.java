package com.example.firststep.location;

import android.Manifest;
import android.content.Context;
import com.example.firststep.R;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import androidx.core.content.ContextCompat;

/** Foreground-only updates. Deliberately never accepts getLastKnownLocation as arrival evidence. */
public final class LocationController implements LocationListener {
    public interface Listener { void onLocation(Location location, String message); }
    private final Context context;
    private final LocationManager manager;
    private final Listener listener;
    public LocationController(Context context, Listener listener) {
        this.context = context.getApplicationContext(); this.listener = listener;
        manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
    }
    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }
    public boolean start() {
        return start(new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER});
    }

    public boolean startGps() {
        return start(new String[]{LocationManager.GPS_PROVIDER});
    }

    @SuppressWarnings("MissingPermission")
    private boolean start(String[] providers) {
        stop();
        if (!hasPermission(context)) { listener.onLocation(null, context.getString(R.string.location_need_permission)); return false; }
        if (manager == null) { listener.onLocation(null, context.getString(R.string.location_no_device)); return false; }
        boolean requested = false;
        try {
            for (String provider : providers) {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(provider, 1000, 0, this, Looper.getMainLooper());
                    requested = true;
                }
            }
            listener.onLocation(null, requested ? context.getString(R.string.location_checking) : context.getString(R.string.location_turn_on));
        } catch (SecurityException | IllegalArgumentException error) {
            stop(); listener.onLocation(null, context.getString(R.string.location_unavailable)); return false;
        }
        return requested;
    }
    public void stop() { if (manager != null) manager.removeUpdates(this); }
    @Override public void onLocationChanged(Location location) { listener.onLocation(location, context.getString(R.string.location_received)); }
    @Override public void onProviderDisabled(String provider) { listener.onLocation(null, context.getString(R.string.location_stopped)); }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
}
