package com.example.firststep.game.ui.visual;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import com.example.firststep.R;

/** Draws a single selection pill behind the existing accessible tab buttons. */
public final class SlidingTabRow extends LinearLayout {
  public static final String FROM_TAB = "firststep.navigation.fromTab";
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final float inset;
  private float position = -1;
  private int target = -1;
  private ValueAnimator slide;

  public SlidingTabRow(Context context, AttributeSet attrs) {
    super(context, attrs);
    paint.setColor(context.getColor(R.color.game_ksnu_blue));
    inset = 3 * getResources().getDisplayMetrics().density;
    setWillNotDraw(false);
  }

  /** Seed the first visible frame when the tab strip moves between activities. */
  public void startFrom(int tabId) {
    int index = indexOfChild(findViewById(tabId));
    if (index < 0) return;
    stopSlide();
    position = index;
    target = index;
    invalidate();
  }

  public void selectTab(int tabId) {
    View tab = findViewById(tabId);
    int index = indexOfChild(tab);
    if (index < 0) return;
    for (int i = 0; i < getChildCount(); i++) getChildAt(i).setSelected(i == index);
    if (target == index) return;
    stopSlide();
    target = index;
    if (position < 0) position = index;
    invalidate();
  }

  @Override protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (target < 0) return;
    // Start on the first visible frame so an incoming map can finish laying out first.
    if (position != target && slide == null) {
      slide = ValueAnimator.ofFloat(position, target);
      slide.setDuration(240);
      slide.setInterpolator(new DecelerateInterpolator());
      slide.addUpdateListener(animation -> {
        position = (float) animation.getAnimatedValue();
        invalidate();
      });
      slide.start();
    }
    int leftIndex = (int) position;
    View first = getChildAt(leftIndex);
    View second = getChildAt(Math.min(leftIndex + 1, getChildCount() - 1));
    float fraction = position - leftIndex;
    float left = first.getLeft() + fraction * (second.getLeft() - first.getLeft()) + inset;
    float right = first.getRight() + fraction * (second.getRight() - first.getRight()) - inset;
    // The raised compass stays above the track; the pill follows the common baseline.
    float top = getChildAt(0).getTop() + inset;
    float bottom = getChildAt(0).getBottom() - inset;
    float radius = (bottom - top) / 2;
    canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
  }

  private void stopSlide() {
    if (slide != null) slide.cancel();
    slide = null;
  }

  @Override protected void onDetachedFromWindow() {
    stopSlide();
    position = target;
    super.onDetachedFromWindow();
  }
}
