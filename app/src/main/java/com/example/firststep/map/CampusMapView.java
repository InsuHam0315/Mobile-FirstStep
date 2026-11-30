package com.example.firststep.map;

import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.res.Configuration;
import android.location.Location;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.example.firststep.BuildConfig;
import com.example.firststep.R;
import com.example.firststep.data.Mission;
import com.example.firststep.game.device.authored.ArrivalRegion;
import com.naver.maps.geometry.LatLng;
import com.naver.maps.geometry.LatLngBounds;
import com.naver.maps.map.CameraPosition;
import com.naver.maps.map.CameraUpdate;
import com.naver.maps.map.MapView;
import com.naver.maps.map.NaverMap;
import com.naver.maps.map.NaverMapOptions;
import com.naver.maps.map.NaverMapSdk;
import com.naver.maps.map.overlay.LocationOverlay;
import com.naver.maps.map.overlay.Marker;
import com.naver.maps.map.util.MarkerIcons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shared campus map. The Naver SDK owns gestures, rendering, its logo and legal notices. */
public final class CampusMapView extends FrameLayout implements ComponentCallbacks {
    public interface Listener {
        void status(String message);
        void selected(Mission mission);
        default void panned() {}
        default void selectedBuilding(CampusBuildingDirectory.Building building) {}
    }

    private static final CameraPosition CAMPUS = new CameraPosition(new LatLng(35.9456011, 126.6802365), 16);
    private final List<Marker> markers = new ArrayList<>();
    private final TextView providerStatus;
    private final android.widget.LinearLayout errorPanel;
    private final android.widget.Button retryButton;
    private final Runnable checkRender = () -> checkFirstRender();

    private MapView sdkView;
    private NaverMapSdk.OnAuthFailedListener authFailed;
    private List<Mission> missions = Collections.emptyList();
    private Listener listener;
    private NaverMap map;
    private CameraPosition camera = CAMPUS;
    private boolean active, started, fitCampus, showBuildings, selectedPinOnly, closed;
    private CampusBuildingDirectory.Building selected;
    private ArrivalRegion entrance;
    private Location location;

    public CampusMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setContentDescription(context.getString(R.string.map_browse_description));
        providerStatus = new TextView(context);
        providerStatus.setId(R.id.map_provider_status);
        providerStatus.setTextColor(0xFFF5F7FF);
        providerStatus.setBackgroundColor(0xF0213150);
        providerStatus.setGravity(Gravity.CENTER);
        providerStatus.setPadding(dp(12), dp(10), dp(12), dp(10));
        providerStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        providerStatus.setVisibility(GONE);
        errorPanel = new android.widget.LinearLayout(context);
        errorPanel.setOrientation(android.widget.LinearLayout.VERTICAL);
        errorPanel.setGravity(Gravity.CENTER);
        errorPanel.setBackgroundColor(0xF0213150);
        errorPanel.setVisibility(GONE);
        errorPanel.addView(providerStatus);
        retryButton = new android.widget.Button(context);
        retryButton.setText(R.string.game_campus_map_retry);
        retryButton.setOnClickListener(v -> retry());
        errorPanel.addView(retryButton);
        addView(errorPanel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    public void configure(List<Mission> missions, Listener listener) {
        this.missions = missions;
        this.listener = listener;
        if (sdkView == null && !closed) createProvider();
        else updateMarkers();
    }

    private void createProvider() {
        if (!BuildConfig.NAVER_MAP_CONFIGURED) {
            showStatus(R.string.map_provider_missing);
            return;
        }
        getContext().getApplicationContext().registerComponentCallbacks(this);
        MapView view = new MapView(getContext(), new NaverMapOptions().camera(camera)
                .useTextureView(true).logoGravity(Gravity.BOTTOM | Gravity.START)
                .logoMargin(dp(8), 0, 0, dp(8)));
        sdkView = view;
        authFailed = error -> post(() -> {
            if (sdkView == view && !closed) {
                authError = true;
                showStatus(R.string.map_provider_auth_failed);
            }
        });
        NaverMapSdk.getInstance(getContext()).setOnAuthFailedListener(authFailed);
        view.setId(R.id.naver_map_view);
        addView(view, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        view.onCreate(null);
        postDelayed(checkRender, 20000);
        view.getMapAsync(ready -> {
            if (sdkView != view || closed) return;
            map = ready;
            map.addOnLoadListener(() -> {
                if (sdkView == view && !closed && !authError) {
                    removeCallbacks(checkRender);
                    errorPanel.setVisibility(GONE);
                }
            });
            map.getUiSettings().setZoomControlEnabled(false);
            map.getUiSettings().setLocationButtonEnabled(false);
            map.addOnCameraChangeListener((reason, animated) -> {
                if (listener != null && reason == CameraUpdate.REASON_GESTURE) listener.panned();
                updateLocation();
            });
            updateMarkers();
            if (fitCampus) frameBuildings(); else map.setCameraPosition(camera);
            updateLocation();
        });
        active(active);
    }

    public void active(boolean value) {
        active = value;
        if (sdkView == null || started == value) return;
        if (value) {
            NaverMapSdk.getInstance(getContext()).setOnAuthFailedListener(authFailed);
            sdkView.onStart();
            sdkView.onResume();
        } else {
            sdkView.onPause();
            sdkView.onStop();
        }
        started = value;
    }

    public void close() {
        closed = true;
        releaseProvider();
    }

    private boolean authError;
    private void checkFirstRender() {
        if (!closed && !authError && (map == null || !map.isFullyRendered())) showStatus(R.string.map_loading_failed);
    }

    private void releaseProvider() {
        removeCallbacks(checkRender);
        authError = false;
        if (sdkView == null) return;
        if (started) {
            sdkView.onPause();
            sdkView.onStop();
            started = false;
        }
        for (Marker marker : markers) marker.setMap(null);
        markers.clear();
        map = null;
        NaverMapSdk sdk = NaverMapSdk.getInstance(getContext());
        if (sdk.getOnAuthFailedListener() == authFailed) sdk.setOnAuthFailedListener(null);
        authFailed = null;
        getContext().getApplicationContext().unregisterComponentCallbacks(this);
        sdkView.onDestroy();
        removeView(sdkView);
        sdkView = null;
    }

    @Override public void onLowMemory() { if (sdkView != null) sdkView.onLowMemory(); }
    @Override public void onConfigurationChanged(Configuration config) { super.onConfigurationChanged(config); }

    public void retry() {
        if (closed) return;
        if (map != null) camera = map.getCameraPosition();
        releaseProvider();
        errorPanel.setVisibility(GONE);
        createProvider();
    }

    private void showStatus(int text) {
        errorPanel.setVisibility(VISIBLE);
        retryButton.setVisibility(text == R.string.map_provider_missing ? GONE : VISIBLE);
        providerStatus.setText(text);
        providerStatus.setVisibility(VISIBLE);
    }

    public void campus() { moveTo(CAMPUS); }

    public void frameBuildings() {
        fitCampus = true;
        if (map == null) return;
        if (getWidth() == 0 || getHeight() == 0) {
            post(() -> { if (fitCampus && map != null && getWidth() > 0 && getHeight() > 0) frameBuildings(); });
            return;
        }
        List<LatLng> points = new ArrayList<>();
        for (CampusBuildingDirectory.Building entry : CampusBuildingDirectory.buildings())
            points.add(new LatLng(entry.latitude, entry.longitude));
        map.moveCamera(CameraUpdate.fitBounds(LatLngBounds.from(points), dp(28), dp(64), dp(28), dp(42)));
        fitCampus = false;
    }

    public void center(double lat, double lon) {
        CameraPosition previous = map == null ? camera : map.getCameraPosition();
        moveTo(new CameraPosition(new LatLng(lat, lon), previous.zoom, previous.tilt, previous.bearing));
    }

    public void zoom(int delta) {
        CameraPosition previous = map == null ? camera : map.getCameraPosition();
        moveTo(new CameraPosition(previous.target, Math.max(1, Math.min(21, previous.zoom + delta)),
                previous.tilt, previous.bearing));
    }

    private void moveTo(CameraPosition position) {
        fitCampus = false;
        camera = position;
        if (map != null) map.setCameraPosition(position);
    }

    public Bundle saveViewport() {
        Bundle state = new Bundle();
        state.putParcelable("naver_camera", map == null ? camera : map.getCameraPosition());
        state.putBoolean("fit_campus", fitCampus);
        return state;
    }

    public void restoreViewport(Bundle state) {
        CameraPosition restored = state.getParcelable("naver_camera");
        if (restored != null) moveTo(restored);
        else if (state.containsKey("center_x") && state.containsKey("center_y")) {
            int zoom = state.getInt("zoom", 17);
            moveTo(new CameraPosition(new LatLng(Mercator.latitude(state.getDouble("center_y"), zoom),
                    Mercator.longitude(state.getDouble("center_x"), zoom)), zoom));
        }
        if (state.getBoolean("fit_campus")) frameBuildings();
    }

    public void markVisitEntrance(ArrivalRegion value) {
        entrance = value;
        if (value != null) center(value.latitude, value.longitude);
        updateMarkers();
    }

    public void showBuildingPins(CampusBuildingDirectory.Building value, boolean onlySelected) {
        selectedPinOnly = onlySelected;
        showBuildings = true;
        selected = value;
        if (selected != null) center(selected.latitude, selected.longitude);
        updateMarkers();
    }

    public void current(Location value) {
        location = value;
        updateLocation();
    }

    private void updateLocation() {
        if (map == null) return;
        LocationOverlay overlay = map.getLocationOverlay();
        overlay.setVisible(location != null);
        if (location == null) return;
        overlay.setPosition(new LatLng(location.getLatitude(), location.getLongitude()));
        overlay.setCircleRadius(location.hasAccuracy()
                ? (int) Math.min(getWidth(), location.getAccuracy() / map.getProjection().getMetersPerPixel()) : 0);
    }

    private void updateMarkers() {
        if (map == null) return;
        for (Marker marker : markers) marker.setMap(null);
        markers.clear();
        if (showBuildings) {
            List<CampusBuildingDirectory.Building> entries = selectedPinOnly ? Collections.emptyList() : CampusBuildingDirectory.buildings();
            for (CampusBuildingDirectory.Building entry : entries) addBuilding(entry);
            if (selected != null && !entries.contains(selected)) addBuilding(selected);
        }
        for (Mission mission : missions) {
            if (!mission.coordinateVerified) continue;
            Marker marker = addMarker(mission.latitude, mission.longitude, mission.place, false);
            marker.setOnClickListener(overlay -> { if (listener != null) listener.selected(mission); return true; });
        }
        if (entrance != null) {
            addMarker(entrance.latitude, entrance.longitude, getContext().getString(R.string.map_field_entrance), true);
        }
    }

    private void addBuilding(CampusBuildingDirectory.Building building) {
        Marker marker = addMarker(building.latitude, building.longitude, building.name, selected == building);
        marker.setHideCollidedMarkers(selected != building);
        marker.setForceShowIcon(selected == building);
        marker.setTag(building.id);
        marker.setOnClickListener(overlay -> {
            if (listener != null) listener.selectedBuilding(building);
            return true;
        });
    }

    private Marker addMarker(double lat, double lon, String label, boolean highlighted) {
        Marker marker = new Marker(new LatLng(lat, lon), MarkerIcons.BLACK);
        marker.setIconTintColor(highlighted ? 0xFFBF4A12 : 0xFF283E8C);
        marker.setWidth(dp(25));
        marker.setHeight(dp(34));
        marker.setZIndex(highlighted ? 1 : 0);
        marker.setCaptionText(label);
        marker.setHideCollidedCaptions(true);
        marker.setForceShowCaption(highlighted);
        marker.setMap(map);
        markers.add(marker);
        return marker;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
