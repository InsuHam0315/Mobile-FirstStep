package com.example.firststep.game.auth;

/** All callbacks and calls must be serialized on the same thread. */
public interface AuthPort {
  interface Subscription {
    void cancel();
  }

  interface AuthObserver {
    void onChanged(String uid);
  }

  interface Completion {
    void onResult(Failure failure);
  }

  boolean isConfigured();

  String currentUid();

  Subscription observe(AuthObserver observer);

  void signIn(boolean reselect, Completion callback);

  default boolean isKakaoConfigured() {
    return false;
  }

  default void signInKakao(Completion callback) {
    callback.onResult(Failure.UNAVAILABLE);
  }

  /** Observes an existing redirect without starting a new browser flow. */
  default boolean resumeKakaoSignIn(Completion callback) {
    return false;
  }

  void signOut(Completion callback);
}
