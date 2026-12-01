package com.example.firststep.game.composition.identity;

import android.app.Application;

/** Registers the named app before a Firebase browser redirect can start a fresh process. */
public final class IdentityApplication extends Application {
  private AndroidSessionInactivity inactivity;

  AndroidSessionInactivity inactivity() {
    return inactivity;
  }

  @Override
  public void onCreate() {
    super.onCreate();
    com.example.firststep.game.ui.identity.AppLanguage.apply(this);
    inactivity = new AndroidSessionInactivity(this);
    try {
      // Leave FirebaseAuth lazy so it can recover the result after the redirect Activity stores it.
      FirebaseIdentityRuntime.initializeNamedApp(this);
    } catch (RuntimeException invalidSetup) {
      // The identity runtime exposes UNCONFIGURED while guest routes remain usable.
    }
  }
}
