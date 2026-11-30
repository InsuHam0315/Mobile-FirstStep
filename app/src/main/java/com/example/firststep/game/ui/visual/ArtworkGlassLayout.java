package com.example.firststep.game.ui.visual;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import com.example.firststep.R;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** Draws a frosted sample of the visible static campus artwork behind otherwise sharp child views. */
public final class ArtworkGlassLayout extends LinearLayout {
  private static final Object CACHE_LOCK = new Object();
  private static final List<WeakReference<ArtworkGlassLayout>> WAITING = new ArrayList<>();
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  private static Bitmap artwork;
  private static int sourceWidth;
  private static int sourceHeight;
  private static boolean requested;
  private static boolean finished;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final Path clip = new Path();
  private final RectF bounds = new RectF();
  private final RectF artworkBounds = new RectF();
  private final int[] hostPosition = new int[2];
  private final int[] viewPosition = new int[2];
  private final ViewTreeObserver.OnScrollChangedListener scrollListener = this::invalidate;
  private ViewTreeObserver scrollObserver;
  private final float radius;
  private final int surfaceColor;
  private final int borderColor;
  private boolean surfaceVisible = true;

  public ArtworkGlassLayout(Context context) {
    this(context, null);
  }

  public ArtworkGlassLayout(Context context, AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public ArtworkGlassLayout(Context context, AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    Resources resources = context.getResources();
    radius = resources.getDimension(R.dimen.game_glass_radius);
    surfaceColor = resources.getColor(R.color.game_glass_surface, context.getTheme());
    borderColor = resources.getColor(R.color.game_glass_border, context.getTheme());
    setWillNotDraw(false);
    setOutlineProvider(new ViewOutlineProvider() {
      @Override public void getOutline(View view, Outline outline) {
        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
      }
    });
  }

  /** Controls only the decorative surface; children, layout and input remain unchanged. */
  public void setSurfaceVisible(boolean visible) {
    if (surfaceVisible == visible) return;
    surfaceVisible = visible;
    invalidate();
  }

  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    scrollObserver = getViewTreeObserver();
    scrollObserver.addOnScrollChangedListener(scrollListener);
    requestArtwork();
  }

  @Override protected void onDetachedFromWindow() {
    if (scrollObserver != null && scrollObserver.isAlive()) {
      scrollObserver.removeOnScrollChangedListener(scrollListener);
    }
    scrollObserver = null;
    super.onDetachedFromWindow();
  }

  private void requestArtwork() {
    synchronized (CACHE_LOCK) {
      if (finished) return;
      WAITING.add(new WeakReference<>(this));
      if (requested) return;
      requested = true;
      Resources resources = getContext().getApplicationContext().getResources();
      Thread worker = new Thread(() -> {
        Bitmap result = makeArtwork(resources);
        MAIN.post(() -> {
          synchronized (CACHE_LOCK) {
            artwork = result;
            finished = true;
            for (WeakReference<ArtworkGlassLayout> reference : WAITING) {
              ArtworkGlassLayout view = reference.get();
              if (view != null && view.isAttachedToWindow()) view.invalidate();
            }
            WAITING.clear();
          }
        });
      }, "artwork-glass");
      worker.start();
    }
  }

  private static Bitmap makeArtwork(Resources resources) {
    try {
      BitmapFactory.Options dimensions = new BitmapFactory.Options();
      dimensions.inJustDecodeBounds = true;
      BitmapFactory.decodeResource(resources, R.drawable.game_reskin_artwork, dimensions);
      BitmapFactory.Options options = new BitmapFactory.Options();
      options.inSampleSize = 8;
      options.inScaled = false;
      Bitmap decoded = BitmapFactory.decodeResource(resources, R.drawable.game_reskin_artwork, options);
      if (decoded == null) return null;
      int width = decoded.getWidth();
      int height = decoded.getHeight();
      sourceWidth = dimensions.outWidth > 0 ? dimensions.outWidth : width;
      sourceHeight = dimensions.outHeight > 0 ? dimensions.outHeight : height;
      int[] pixels = new int[width * height];
      int[] horizontal = new int[pixels.length];
      int[] blurred = new int[pixels.length];
      decoded.getPixels(pixels, 0, width, 0, 0, width, height);
      for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
          int a = 0, r = 0, g = 0, b = 0;
          for (int offset = -3; offset <= 3; offset++) {
            int value = pixels[y * width + Math.max(0, Math.min(width - 1, x + offset))];
            a += Color.alpha(value);
            r += Color.red(value);
            g += Color.green(value);
            b += Color.blue(value);
          }
          horizontal[y * width + x] = Color.argb(a / 7, r / 7, g / 7, b / 7);
        }
      }
      for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
          int a = 0, r = 0, g = 0, b = 0;
          for (int offset = -3; offset <= 3; offset++) {
            int value = horizontal[Math.max(0, Math.min(height - 1, y + offset)) * width + x];
            a += Color.alpha(value);
            r += Color.red(value);
            g += Color.green(value);
            b += Color.blue(value);
          }
          blurred[y * width + x] = Color.argb(a / 7, r / 7, g / 7, b / 7);
        }
      }
      Bitmap result = Bitmap.createBitmap(blurred, width, height, Bitmap.Config.ARGB_8888);
      decoded.recycle();
      return result;
    } catch (RuntimeException | OutOfMemoryError failure) {
      return null;
    }
  }

  @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
    super.onSizeChanged(width, height, oldWidth, oldHeight);
    invalidateOutline();
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (!surfaceVisible) return;
    if (getId() == R.id.game_home_blurred_artwork) {
      drawArtwork(canvas);
      return;
    }
    bounds.set(0, 0, getWidth(), getHeight());
    clip.reset();
    clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
    int save = canvas.save();
    canvas.clipPath(clip);
    drawArtwork(canvas);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(surfaceColor);
    canvas.drawRoundRect(bounds, radius, radius, paint);
    canvas.restoreToCount(save);
    float stroke = getResources().getDisplayMetrics().density;
    bounds.inset(stroke / 2f, stroke / 2f);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(stroke);
    paint.setColor(borderColor);
    canvas.drawRoundRect(bounds, Math.max(0, radius - stroke / 2f),
        Math.max(0, radius - stroke / 2f), paint);
    paint.setStyle(Paint.Style.FILL);
  }

  private void drawArtwork(Canvas canvas) {
    Bitmap image;
    synchronized (CACHE_LOCK) { image = artwork; }
    View host = getRootView().findViewById(R.id.game_identity_host);
    if (host == null) host = getRootView().findViewWithTag("campus_artwork_backdrop");
    // Hidden practice/result artwork must not appear in a control surface.
    if (host != null && !host.isShown()) host = null;
    if (image != null && host != null && host.getWidth() > 0 && host.getHeight() > 0) {
      host.getLocationInWindow(hostPosition);
      getLocationInWindow(viewPosition);
      float scale = Math.max((float) host.getWidth() / sourceWidth,
          (float) host.getHeight() / sourceHeight);
      float width = sourceWidth * scale;
      float height = sourceHeight * scale;
      float left = hostPosition[0] - viewPosition[0] + (host.getWidth() - width) / 2f;
      float top = hostPosition[1] - viewPosition[1] + (host.getHeight() - height) / 2f;
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(Color.WHITE);
      artworkBounds.set(left, top, left + width, top + height);
      canvas.drawBitmap(image, null, artworkBounds, paint);
    }
  }
}
