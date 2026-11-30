package com.example.firststep.game.ui.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.Button;
import android.widget.LinearLayout;
import com.example.firststep.R;
import com.example.firststep.game.data.remote.CampusBulletin;
import com.example.firststep.game.data.remote.CampusBulletin.Kind;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Date-specific public data on Home. Tapping either card opens its official in-app detail. */
public final class CampusBulletinView extends LinearLayout {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final long FRESH_MS = 30 * 60_000L;
    private static final long RETRY_MS = 2 * 60_000L;
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refreshVisible;
    private final SharedPreferences cache;
    private boolean active;
    private final EnumMap<Kind, LocalDate> requests = new EnumMap<>(Kind.class);

    public CampusBulletinView(Context context, AttributeSet attrs) {
        super(context, attrs);
        cache = context.getSharedPreferences("campus_public_bulletins_v1", Context.MODE_PRIVATE);
        LayoutInflater.from(context).inflate(R.layout.campus_life_bulletins, this, true);
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (active == visible) return;
        active = visible;
        main.removeCallbacks(refresh);
        if (visible) refreshVisible();
    }

    @Override protected void onDetachedFromWindow() {
        active = false;
        main.removeCallbacks(refresh);
        super.onDetachedFromWindow();
    }

    private void refreshVisible() {
        if (!active) return;
        LocalDate today = LocalDate.now(SEOUL);
        for (Kind kind : Kind.values()) refresh(kind, today);
        long midnight = today.plusDays(1).atStartOfDay(SEOUL).toInstant().toEpochMilli();
        main.postDelayed(refresh, Math.max(1000, Math.min(RETRY_MS, midnight - System.currentTimeMillis())));
    }

    private void refresh(Kind kind, LocalDate today) {
        String key = kind.name();
        boolean sameDay = today.toString().equals(cache.getString(key + ".day", ""));
        String saved = sameDay ? cache.getString(key + ".summary", "") : null;
        long age = System.currentTimeMillis() - cache.getLong(key + ".time", 0);
        if (saved != null) {
            boolean fresh = age >= 0 && age < FRESH_MS;
            render(kind, label(kind, saved), !fresh);
            if (fresh) return;
        } else {
            render(kind, getResources().getString(R.string.campus_bulletin_loading), false);
        }
        if (today.equals(requests.put(kind, today))) return;
        NETWORK.execute(() -> {
            String result;
            try {
                result = CampusBulletin.fetch(kind, today);
            } catch (IOException | RuntimeException unavailable) {
                result = null;
            }
            String summary = result;
            main.post(() -> {
                if (!today.equals(requests.get(kind))) return;
                requests.remove(kind);
                if (!today.equals(LocalDate.now(SEOUL))) return;
                if (summary != null) {
                    cache.edit().putString(key + ".day", today.toString())
                            .putString(key + ".summary", summary)
                            .putLong(key + ".time", System.currentTimeMillis()).apply();
                    if (active) render(kind, label(kind, summary), false);
                } else if (active && saved == null) {
                    render(kind, getResources().getString(R.string.campus_bulletin_unavailable), false);
                }
            });
        });
    }

    private String label(Kind kind, String summary) {
        if (!summary.isEmpty()) return summary;
        return getResources().getString(kind == Kind.LUNCH
                ? R.string.campus_bulletin_no_lunch : R.string.campus_bulletin_no_event);
    }

    private void render(Kind kind, String body, boolean cached) {
        boolean lunch = kind == Kind.LUNCH;
        String title = getResources().getString(lunch ? R.string.campus_bulletin_lunch : R.string.campus_bulletin_calendar);
        if (cached) body = getResources().getString(R.string.campus_bulletin_cached, body);
        SpannableString text = new SpannableString(title + "\n" + body);
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new RelativeSizeSpan(.9f), title.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Button card = findViewById(lunch ? R.id.student_home_canteen : R.id.student_home_calendar);
        card.setText(text);
    }
}
