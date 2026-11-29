package com.example.firststep.game.tours;

import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import org.hamcrest.Matcher;

public final class TourViewActions {
  private TourViewActions() {}

  /** Scroll to each control and require a real, substantially visible Espresso click target. */
  public static ViewAction reveal() {
    return new ViewAction() {
      @Override public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
      @Override public String getDescription() { return "reveal tour control"; }
      @Override public void perform(UiController ui, View view) {
        ViewParent parent = view.getParent();
        while (parent != null && !(parent instanceof ScrollView)) parent = parent.getParent();
        if (parent instanceof ScrollView) {
          ScrollView scroll = (ScrollView) parent;
          Rect bounds = new Rect();
          view.getDrawingRect(bounds);
          scroll.offsetDescendantRectToMyCoords(view, bounds);
          int height = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
          scroll.scrollTo(0, Math.max(0, bounds.centerY() - height / 2 - scroll.getPaddingTop()));
        }
        ui.loopMainThreadForAtLeast(200);
        assertTrue("Tour control must be reachable", isDisplayingAtLeast(90).matches(view));
      }
    };
  }
}
