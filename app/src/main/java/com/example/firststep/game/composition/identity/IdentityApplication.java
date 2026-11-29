package com.example.firststep.game.composition.identity;

import android.app.Application;

/** Registers the named app before a Firebase browser redirect can start a fresh process. */
public final class IdentityApplication extends Application {
  @Override
  public void onCreate() {
    super.onCreate();
    try {
      // Leave FirebaseAuth lazy so it can recover the result after the redirect Activity stores it.
      FirebaseIdentityRuntime.initializeNamedApp(this);
    } catch (RuntimeException invalidSetup) {
      // The identity runtime exposes UNCONFIGURED while guest routes remain usable.
    }
  }
}
