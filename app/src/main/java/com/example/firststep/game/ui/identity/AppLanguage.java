package com.example.firststep.game.ui.identity;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.example.firststep.R;

/** The app starts in Korean whatever the device language is; English is an explicit, remembered choice. */
public final class AppLanguage {
  private static final String PREFS = "app_language";
  private static final String KEY = "tag";

  private AppLanguage() {}

  public static boolean english(Context context) {
    return "en".equals(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "ko"));
  }

  public static void apply(Context context) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(english(context) ? "en" : "ko"));
  }

  public static void toggle(Context context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY, english(context) ? "ko" : "en").apply();
    apply(context);
  }

  /** "KR / EN" with the active language emphasised. */
  public static CharSequence label(Context context) {
    SpannableString text = new SpannableString("KR / EN");
    boolean english = english(context);
    int start = english ? 5 : 0;
    text.setSpan(new ForegroundColorSpan(context.getColor(R.color.plain_soft)), 0, text.length(),
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setSpan(new ForegroundColorSpan(context.getColor(R.color.paper_white)), start, start + 2,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setSpan(new StyleSpan(Typeface.BOLD), start, start + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return text;
  }
}
