package com.example.firststep.map;

import android.content.Context;
import android.graphics.*;
import android.location.Location;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.*;
import com.example.firststep.data.Mission;
import com.example.firststep.game.device.authored.ArrivalRegion;
import java.util.*;

/**
 * Native tile rendering. Campus center is public map metadata, never a verified mission coordinate.
 */
public final class CampusMapView extends View {
  public interface Listener {
    void status(String message);

    void selected(Mission mission);

    default void panned() {}

    default void basemapChanged(boolean offline) {}

    default void selectedBuilding(CampusBuildingDirectory.Building building) {}
  }

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final Paint attributionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Rect attributionBounds = new Rect();
  private final Rect viewport = new Rect(),
      currentMapRect = new Rect(),
      lastRenderedMapRect = new Rect();
  private final Paint.FontMetrics attributionMetrics = new Paint.FontMetrics();
  private static final String CREDIT = "© OpenStreetMap 기여자";
  private final ViewTreeObserver.OnScrollChangedListener attributionScroll = this::invalidate;
  private final TileStore store;
  private Listener listener;
  private List<Mission> missions = Collections.emptyList();
  private static final int CAMPUS_ZOOM = 17;
  private static final double CAMPUS_LATITUDE = 35.9456011;
  private static final double CAMPUS_LONGITUDE = 126.6802365;
  private int zoom = CAMPUS_ZOOM;
  private double cx = Mercator.x(CAMPUS_LONGITUDE, zoom), cy = Mercator.y(CAMPUS_LATITUDE, zoom);
  private Location current;
  private ArrivalRegion visitEntrance;
  private final Path entrancePin = new Path();
  private boolean overlayCredit;
  private CampusBasemap campusBasemap;
  private Boolean renderedOffline;
  private boolean buildingPins;
  private List<CampusBuildingDirectory.Building> visibleBuildings = Collections.emptyList();
  private CampusBuildingDirectory.Building selectedBuilding;
  private final ScaleGestureDetector pinch;
  private float pinchScale;
  private boolean multiTouch;
  private float previousX, previousY, downX, downY;
  private boolean moved, mapGesture, selectableGesture;
  private final float scale;

  public CampusMapView(Context context, AttributeSet attributes) {
    super(context, attributes);
    pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
      @Override public boolean onScaleBegin(ScaleGestureDetector detector) {
        pinchScale = 1;
        return true;
      }
      @Override public boolean onScale(ScaleGestureDetector detector) {
        pinchScale *= detector.getScaleFactor();
        int delta = pinchScale >= 1.5f ? 1 : pinchScale <= 0.67f ? -1 : 0;
        if (delta != 0) {
          zoom(delta);
          pinchScale = 1;
        }
        return true;
      }
    });
    scale = getResources().getDisplayMetrics().density;
    store =
        new TileStore(
            context,
            failed -> {
              invalidate();
              if (listener != null && !Boolean.TRUE.equals(renderedOffline))
                listener.status(
                    failed
                        ? "일부 지도를 불러오지 못했어요. 네트워크를 확인하고 다시 불러오기를 눌러 주세요."
                        : "");
            });
    setContentDescription(context.getString(com.example.firststep.R.string.map_browse_description));
  }

  /** Full-screen maps provide a separately focusable credit in their overlay. */
  public void useOverlayCredit() {
    overlayCredit = true;
    invalidate();
  }

  public void enableCampusBasemap() {
    campusBasemap = new CampusBasemap(getContext());
    invalidate();
  }

  public void configure(List<Mission> missions, Listener listener) {
    this.missions = missions;
    this.listener = listener;
    invalidate();
  }

  public void campus() {
    zoom = CAMPUS_ZOOM;
    center(CAMPUS_LATITUDE, CAMPUS_LONGITUDE);
  }

  /** Fits catalog pins in browsing mode. Directions and GPS use their own exact centers. */
  public void frameBuildings() {
    List<CampusBuildingDirectory.Building> entries = CampusBuildingDirectory.buildings();
    double minLat = entries.get(0).latitude, maxLat = minLat;
    double minLon = entries.get(0).longitude, maxLon = minLon;
    for (CampusBuildingDirectory.Building entry : entries) {
      minLat = Math.min(minLat, entry.latitude);
      maxLat = Math.max(maxLat, entry.latitude);
      minLon = Math.min(minLon, entry.longitude);
      maxLon = Math.max(maxLon, entry.longitude);
    }
    zoom = CAMPUS_ZOOM;
    while (zoom > 14 && ((Mercator.x(maxLon, zoom) - Mercator.x(minLon, zoom)) * scale > getWidth() - 64 * scale
        || (Mercator.y(minLat, zoom) - Mercator.y(maxLat, zoom)) * scale > getHeight() - 160 * scale)) {
      zoom--;
    }
    center((minLat + maxLat) / 2, (minLon + maxLon) / 2);
  }

  public void center(double lat, double lon) {
    cx = Mercator.x(lon, zoom);
    cy = Mercator.y(lat, zoom);
    invalidate();
  }

  public Bundle saveViewport() {
    Bundle viewport = new Bundle();
    viewport.putInt("zoom", zoom);
    viewport.putDouble("center_x", cx);
    viewport.putDouble("center_y", cy);
    return viewport;
  }

  public void restoreViewport(Bundle viewport) {
    zoom = viewport.getInt("zoom");
    cx = viewport.getDouble("center_x");
    cy = viewport.getDouble("center_y");
    invalidate();
  }

  public void markVisitEntrance(ArrivalRegion entrance) {
    visitEntrance = entrance;
    if (entrance != null) center(entrance.latitude, entrance.longitude);
    else invalidate();
  }

  public void showBuildingPins(CampusBuildingDirectory.Building selected) {
    buildingPins = true;
    selectedBuilding = selected;
    visibleBuildings = CampusBuildingDirectory.buildings();
    if (selected != null && !visibleBuildings.contains(selected)) {
      visibleBuildings = new ArrayList<>(visibleBuildings);
      visibleBuildings.add(selected);
    }
    if (selected != null) center(selected.latitude, selected.longitude);
    invalidate();
  }

  public void current(Location location) {
    current = location;
    invalidate();
  }

  public void zoom(int delta) {
    int next = Math.max(3, Math.min(19, zoom + delta));
    double ratio = Math.pow(2, next - zoom);
    cx *= ratio;
    cy *= ratio;
    zoom = next;
    invalidate();
  }

  public void retry() {
    store.retry();
    invalidate();
  }

  public void active(boolean value) {
    store.active(value);
    renderedOffline = null;
    if (value) invalidate();
  }

  public void close() {
    store.close();
  }

  /** Bounds of the label rendered in the last frame, useful for viewport/accessibility checks. */
  public Rect attributionBoundsForTest() {
    return new Rect(attributionBounds);
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    getViewTreeObserver().addOnScrollChangedListener(attributionScroll);
  }

  @Override
  protected void onDetachedFromWindow() {
    if (getViewTreeObserver().isAlive())
      getViewTreeObserver().removeOnScrollChangedListener(attributionScroll);
    super.onDetachedFromWindow();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    canvas.drawColor(0xFF111D43);
    attributionBounds.setEmpty();
    lastRenderedMapRect.setEmpty();
    if (!calculateMapRegion()) return;
    lastRenderedMapRect.set(currentMapRect);
    double left = cx - getWidth() / scale / 2, top = cy - getHeight() / scale / 2;
    boolean offline = campusBasemap != null
        && campusBasemap.drawIfCovered(canvas, left, top, zoom, scale, getWidth(), getHeight());
    if (campusBasemap != null && (renderedOffline == null || renderedOffline != offline)) {
      renderedOffline = offline;
      if (offline) store.visible(Collections.emptySet());
      if (listener != null) listener.basemapChanged(offline);
    }
    if (!offline) drawOnlineTiles(canvas, left, top);
    for (Mission mission : missions)
      if (mission.coordinateVerified) {
        float x = (float) ((Mercator.x(mission.longitude, zoom) - left) * scale),
            y = (float) ((Mercator.y(mission.latitude, zoom) - top) * scale);
        paint.setColor(0xFF27348B);
        canvas.drawCircle(x, y, 16 * scale, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(14 * scale);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("" + mission.order, x, y + 5 * scale, paint);
      }
    if (buildingPins) {
      for (CampusBuildingDirectory.Building building : visibleBuildings) {
        if (building != selectedBuilding) drawPin(canvas, left, top, building.latitude, building.longitude, 0xFF27348B);
      }
      if (selectedBuilding != null) drawPin(canvas, left, top, selectedBuilding.latitude, selectedBuilding.longitude, 0xFFBF4A12);
    }
    if (visitEntrance != null) drawPin(canvas, left, top, visitEntrance.latitude, visitEntrance.longitude, 0xFFBF4A12);
    if (current != null) {
      float x = (float) ((Mercator.x(current.getLongitude(), zoom) - left) * scale),
          y = (float) ((Mercator.y(current.getLatitude(), zoom) - top) * scale);
      double metersPerPixel =
          Math.cos(Math.toRadians(current.getLatitude())) * 40075016.686 / (256 * (1 << zoom));
      paint.setColor(0x333A78B8);
      canvas.drawCircle(
          x,
          y,
          (float) Math.min(getWidth(), current.getAccuracy() / metersPerPixel * scale),
          paint);
      paint.setColor(Color.WHITE);
      canvas.drawCircle(x, y, 8 * scale, paint);
      paint.setColor(0xFF2262A2);
      canvas.drawCircle(x, y, 5 * scale, paint);
    }
    if (overlayCredit) return;
    attributionBounds.set(viewport.left, currentMapRect.bottom, viewport.right, viewport.bottom);
    attributionPaint.setColor(Color.WHITE);
    canvas.drawRect(attributionBounds, attributionPaint);
    attributionPaint.setColor(0xFF1E2B39);
    canvas.drawText(
        CREDIT,
        viewport.left + 8 * scale,
        viewport.bottom - 4 * scale - attributionMetrics.bottom,
        attributionPaint);
  }

  private void drawOnlineTiles(Canvas canvas, double left, double top) {
    int minX = (int) Math.floor(left / 256),
        maxX = (int) Math.floor((left + getWidth() / scale) / 256);
    int minY = (int) Math.floor(top / 256),
        maxY = (int) Math.floor((top + getHeight() / scale) / 256),
        n = 1 << zoom;
    Set<String> visible = new HashSet<>();
    for (int x = minX; x <= maxX; x++)
      for (int y = minY; y <= maxY; y++)
        if (y >= 0 && y < n) visible.add(zoom + "_" + Math.floorMod(x, n) + "_" + y);
    store.visible(visible);
    for (int x = minX; x <= maxX; x++)
      for (int y = minY; y <= maxY; y++) {
        if (y < 0 || y >= n) continue;
        Bitmap tile = store.tile(zoom + "_" + Math.floorMod(x, n) + "_" + y);
        RectF rect =
            new RectF(
                (float) ((x * 256 - left) * scale),
                (float) ((y * 256 - top) * scale),
                (float) (((x + 1) * 256 - left) * scale),
                (float) (((y + 1) * 256 - top) * scale));
        if (tile != null) canvas.drawBitmap(tile, null, rect, paint);
        else {
          paint.setColor(0xFF667497);
          paint.setStyle(Paint.Style.STROKE);
          canvas.drawRect(rect, paint);
          paint.setStyle(Paint.Style.FILL);
        }
      }
  }

  private void drawPin(Canvas canvas, double left, double top, double latitude, double longitude, int color) {
    float x = (float) ((Mercator.x(longitude, zoom) - left) * scale);
    float y = (float) ((Mercator.y(latitude, zoom) - top) * scale);
    canvas.save();
    canvas.translate(x, y);
    canvas.scale(scale, scale);
    entrancePin.rewind();
    entrancePin.moveTo(0, 0);
    entrancePin.cubicTo(-4, -7, -12, -12, -12, -20);
    entrancePin.cubicTo(-12, -36, 12, -36, 12, -20);
    entrancePin.cubicTo(12, -12, 4, -7, 0, 0);
    entrancePin.close();
    paint.setColor(color);
    canvas.drawPath(entrancePin, paint);
    paint.setColor(Color.WHITE);
    canvas.drawCircle(0, -21, 4, paint);
    canvas.restore();
  }

  /** Recomputes the map region without altering the bounds from the last rendered frame. */
  private boolean calculateMapRegion() {
    currentMapRect.setEmpty();
    if (!getLocalVisibleRect(viewport)) return false;
    if (overlayCredit) {
      currentMapRect.set(viewport);
      return true;
    }
    attributionPaint.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
    attributionPaint.setTextAlign(Paint.Align.LEFT);
    attributionPaint.getFontMetrics(attributionMetrics);
    int bandHeight =
        (int) Math.ceil(attributionMetrics.bottom - attributionMetrics.top + 8 * scale);
    if (viewport.height() < bandHeight
        || viewport.width() < attributionPaint.measureText(CREDIT) + 16 * scale) return false;
    currentMapRect.set(viewport.left, viewport.top, viewport.right, viewport.bottom - bandHeight);
    return true;
  }

  private static boolean contains(Rect rect, float x, float y) {
    return x >= rect.left && x < rect.right && y >= rect.top && y < rect.bottom;
  }

  private boolean visibleMapPoint(float x, float y) {
    return contains(lastRenderedMapRect, x, y) && contains(currentMapRect, x, y);
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    float x = event.getX(), y = event.getY();
    if (buildingPins) {
      if (event.getActionMasked() == MotionEvent.ACTION_DOWN) multiTouch = false;
      if (event.getPointerCount() > 1) {
        multiTouch = true;
        selectableGesture = false;
        if (listener != null) listener.panned();
      }
      pinch.onTouchEvent(event);
      if (multiTouch && event.getActionMasked() == MotionEvent.ACTION_MOVE) return true;
    }
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        previousX = downX = x;
        previousY = downY = y;
        moved = false;
        mapGesture = calculateMapRegion() && visibleMapPoint(x, y);
        selectableGesture = mapGesture;
        if (mapGesture) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
      case MotionEvent.ACTION_MOVE:
        if (!mapGesture) return true;
        if (!calculateMapRegion() || !visibleMapPoint(x, y) || !visibleMapPoint(downX, downY))
          selectableGesture = false;
        if (Math.hypot(x - downX, y - downY) > 8 * scale) {
          moved = true;
          if (listener != null) listener.panned();
        }
        cx = Mercator.wrapX(cx - (x - previousX) / scale, zoom);
        cy = Math.max(0, Math.min((1 << zoom) * 256.0, cy - (y - previousY) / scale));
        previousX = x;
        previousY = y;
        invalidate();
        return true;
      case MotionEvent.ACTION_UP:
        if (mapGesture) getParent().requestDisallowInterceptTouchEvent(false);
        boolean eligible =
            mapGesture
                && selectableGesture
                && !moved
                && calculateMapRegion()
                && visibleMapPoint(downX, downY)
                && visibleMapPoint(x, y);
        mapGesture = false;
        selectableGesture = false;
        if (eligible) {
          performClick();
          if (buildingPins && listener != null) {
            CampusBuildingDirectory.Building nearest = null;
            double radius = 24 * scale;
            for (CampusBuildingDirectory.Building building : visibleBuildings) {
              double bx = (Mercator.x(building.longitude, zoom) - cx) * scale + getWidth() / 2.0;
              double by = (Mercator.y(building.latitude, zoom) - cy) * scale + getHeight() / 2.0 - 16 * scale;
              double distance = Math.hypot(x - bx, y - by);
              if (distance < radius) { nearest = building; radius = distance; }
            }
            if (nearest != null) listener.selectedBuilding(nearest);
          }
          for (Mission m : missions)
            if (m.coordinateVerified) {
              float mx = (float) ((Mercator.x(m.longitude, zoom) - cx) * scale + getWidth() / 2f),
                  my = (float) ((Mercator.y(m.latitude, zoom) - cy) * scale + getHeight() / 2f);
              if (visibleMapPoint(mx, my)
                  && Math.hypot(mx - x, my - y) < 24 * scale
                  && listener != null) {
                listener.selected(m);
                break;
              }
            }
        }
        return true;
      case MotionEvent.ACTION_CANCEL:
        if (mapGesture) getParent().requestDisallowInterceptTouchEvent(false);
        mapGesture = false;
        selectableGesture = false;
        return true;
      default:
        return true;
    }
  }

  @Override
  public boolean performClick() {
    super.performClick();
    return true;
  }
}
