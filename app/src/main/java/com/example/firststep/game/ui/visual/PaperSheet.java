package com.example.firststep.game.ui.visual;

import android.app.Dialog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import com.example.firststep.R;

/** Presents an already shown dialog as a sheet that rises from the bottom edge. */
public final class PaperSheet {
  private PaperSheet() {}

  public static void present(Dialog dialog) {
    Window window = dialog.getWindow();
    if (window == null) return;
    int height = Math.round(dialog.getContext().getResources().getDisplayMetrics().heightPixels * 0.88f);
    window.setBackgroundDrawableResource(R.drawable.paper_sheet);
    window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, height);
    window.setGravity(Gravity.BOTTOM);
    window.setWindowAnimations(R.style.PaperSheetMotion);
  }
}
