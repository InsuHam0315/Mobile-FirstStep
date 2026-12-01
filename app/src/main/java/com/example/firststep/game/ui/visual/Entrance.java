package com.example.firststep.game.ui.visual;

import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

/** Brings a screen's blocks in one after another; skipped when the device has animations turned off. */
public final class Entrance {
  private Entrance() {}

  public static void play(ViewGroup container) {
    if (container == null) return;
    float scale = Settings.Global.getFloat(container.getContext().getContentResolver(),
        Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
    if (scale == 0f) return;
    float rise = 14 * container.getResources().getDisplayMetrics().density;
    int order = 0;
    for (int i = 0; i < container.getChildCount(); i++) {
      View child = container.getChildAt(i);
      if (child.getVisibility() != View.VISIBLE) continue;
      child.animate().cancel();
      child.setAlpha(0f);
      child.setTranslationY(rise);
      child.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(order, 8) * 45L).setDuration(220)
          .setInterpolator(new DecelerateInterpolator()).start();
      order++;
    }
  }
}
