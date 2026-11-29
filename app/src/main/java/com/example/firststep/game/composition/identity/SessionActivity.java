package com.example.firststep.game.composition.identity;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

/** Hooks first-party activity lifecycle and real user interaction into the identity lease. */
public abstract class SessionActivity extends AppCompatActivity {
  private AndroidSessionInactivity inactivity() {
    return ((IdentityApplication) getApplication()).inactivity();
  }

  @Override protected void onCreate(Bundle state) {
    inactivity().entering();
    super.onCreate(state);
  }

  @Override protected void onResume() {
    super.onResume();
    inactivity().resumed(this);
  }

  @Override protected void onPause() {
    inactivity().paused(this);
    super.onPause();
  }

  @Override public void onUserInteraction() {
    super.onUserInteraction();
    inactivity().contact(this);
  }

  @Override public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) inactivity().check(true);
  }
}
