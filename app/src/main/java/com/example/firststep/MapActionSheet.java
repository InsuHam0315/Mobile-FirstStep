package com.example.firststep;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

final class MapActionSheet {
    private final Context context;
    private final BottomSheetDialog dialog;
    private final LinearLayout body;

    MapActionSheet(Context context, String title) {
        this.context = context;
        dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(20), dp(20), dp(16));
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(context.getColor(R.color.game_campus_map_background));
        float r = dp(24);
        surface.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        scroll.setBackground(surface);
        scroll.addView(body);
        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(21);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setTextColor(context.getColor(R.color.game_glass_text));
        heading.setPadding(dp(8), 0, dp(8), dp(12));
        body.addView(heading);
        dialog.setContentView(scroll);
    }

    void message(String message) {
        TextView text = new TextView(context);
        text.setTextSize(16);
        text.setTextColor(context.getColor(R.color.game_glass_muted));
        text.setText(message);
        text.setPadding(dp(8), 0, dp(8), dp(12));
        body.addView(text);
    }

    void closeAction() {
        action(android.R.string.ok, null);
    }

    void action(int title, Runnable action) {
        Button row = new androidx.appcompat.widget.AppCompatButton(context);
        row.setAllCaps(false);
        row.setText(title);
        row.setTextSize(16);
        row.setTextColor(context.getColor(R.color.game_glass_text));
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), 0, dp(8), 0);
        row.setMinHeight(dp(48));
        TypedArray attrs = context.obtainStyledAttributes(new int[]{android.R.attr.selectableItemBackground});
        row.setBackground(attrs.getDrawable(0));
        attrs.recycle();
        row.setOnClickListener(v -> {
            dialog.dismiss();
            if (action != null) action.run();
        });
        body.addView(row);
    }

    void show() {
        dialog.show();
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) sheet.setBackgroundColor(Color.TRANSPARENT);
        dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
