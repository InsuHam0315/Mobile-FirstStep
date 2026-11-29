package com.example.firststep.game.composition.identity;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import com.example.firststep.game.auth.*;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.*;
import java.lang.ref.WeakReference;
import java.util.*;

/** Main-thread serialized auth mutations. Logout waits out an un-cancelable Firebase sign-in. */
public final class FirebaseAuthPort implements AuthPort, AutoCloseable {
  private final java.util.concurrent.Executor completionExecutor;
  private final FirebaseAuth auth;
  private final CredentialSource source;
  private final Set<AuthObserver> observers = new LinkedHashSet<>();
  private final boolean kakaoConfigured;
  private final SharedPreferences kakaoState;
  private static final String DISCARD_KAKAO_REDIRECT = "discardKakaoRedirect";
  private WeakReference<Activity> activity = new WeakReference<>(null);
  private Completion kakaoCallback;
  private boolean checkedKakaoRecovery;
  private boolean closed;
  private final FirebaseAuth.AuthStateListener sdkListener;
  private boolean busy, firebasePending, logoutPending, clearDone;
  private long epoch;
  private Failure clearFailure;
  private Completion logoutCallback;
  private String exposedUid;

  public FirebaseAuthPort(FirebaseAuth auth, CredentialSource source) {
    this(auth, source, false);
  }

  FirebaseAuthPort(FirebaseAuth auth, CredentialSource source, boolean kakaoConfigured) {
    this(auth, source,
        androidx.core.content.ContextCompat.getMainExecutor(auth.getApp().getApplicationContext()),
        kakaoConfigured);
  }

  /**
   * Executor must serialize completion onto the main thread; enables deterministic delivery tests.
   */
  public FirebaseAuthPort(
      FirebaseAuth auth, CredentialSource source, java.util.concurrent.Executor executor) {
    this(auth, source, executor, false);
  }

  private FirebaseAuthPort(
      FirebaseAuth auth, CredentialSource source, java.util.concurrent.Executor executor,
      boolean kakaoConfigured) {
    this.kakaoConfigured = kakaoConfigured;
    this.kakaoState = kakaoConfigured
        ? auth.getApp().getApplicationContext().getSharedPreferences(
            "firststep.identity." + auth.getApp().getPersistenceKey(), Context.MODE_PRIVATE)
        : null;
    this.completionExecutor = executor;
    this.auth = auth;
    this.source = source;
    sdkListener = a -> publish();
    auth.addAuthStateListener(sdkListener);
  }

  public boolean isConfigured() {
    return true;
  }

  public String currentUid() {
    if (closed) return null;
    FirebaseUser u = auth.getCurrentUser();
    return busy || u == null ? null : u.getUid();
  }

  public Subscription observe(AuthObserver observer) {
    String uid = currentUid();
    if (observers.isEmpty()) exposedUid = uid;
    observers.add(observer);
    observer.onChanged(uid);
    return () -> observers.remove(observer);
  }

  private void publish() {
    if (closed) return;
    String uid = currentUid();
    if (Objects.equals(uid, exposedUid)) return;
    exposedUid = uid;
    for (AuthObserver o : new ArrayList<>(observers)) o.onChanged(uid);
  }

  void attach(Activity host) {
    activity = new WeakReference<>(host);
  }

  void detach(Activity host) {
    if (activity.get() == host) activity.clear();
  }

  @Override
  public boolean isKakaoConfigured() {
    return kakaoConfigured;
  }

  @Override
  public boolean resumeKakaoSignIn(Completion callback) {
    if (!kakaoConfigured || closed) return false;
    if (kakaoCallback != null) {
      kakaoCallback = callback;
      return true;
    }
    if (checkedKakaoRecovery || busy) return false;
    checkedKakaoRecovery = true;
    Task<AuthResult> pending = auth.getPendingAuthResult();
    boolean discard = kakaoState.getBoolean(DISCARD_KAKAO_REDIRECT, false);
    if (pending == null) {
      // The SDK may have saved the result immediately before the old process stopped.
      if (discard
          && SupportedIdentityProviders.hasProvider(auth.getCurrentUser(), SupportedIdentityProviders.KAKAO)) {
        auth.signOut();
      }
      return false;
    }
    beginKakao(callback);
    observeKakao(pending, epoch, discard);
    return true;
  }

  @Override
  public void signInKakao(Completion callback) {
    Activity host = activity.get();
    if (!kakaoConfigured || closed || busy || auth.getCurrentUser() != null
        || host == null || host.isFinishing() || host.isDestroyed()) {
      callback.onResult(Failure.UNAVAILABLE);
      return;
    }
    beginKakao(callback);
    long token = epoch;
    try {
      recordKakaoRedirectDecision(false);
      OAuthProvider provider = OAuthProvider.newBuilder(SupportedIdentityProviders.KAKAO, auth)
          // Kakao's browser session may outlive FirstStep logout. Let the user choose a new login.
          .addCustomParameter("prompt", "login")
          .build();
      observeKakao(auth.startActivityForSignInWithProvider(host, provider), token, false);
    } catch (RuntimeException invalidSetup) {
      finishKakao(token, Failure.PROVIDER_UNAVAILABLE);
    }
  }

  @SuppressLint("ApplySharedPref")
  private void recordKakaoRedirectDecision(boolean discard) {
    // A browser redirect can reach a new process immediately after this user action.
    kakaoState.edit().putBoolean(DISCARD_KAKAO_REDIRECT, discard).commit();
  }

  private void beginKakao(Completion callback) {
    busy = true;
    firebasePending = true;
    kakaoCallback = callback;
    ++epoch;
    publish();
  }

  private void observeKakao(Task<AuthResult> task, long token, boolean discard) {
    // This listener must outlive the Activity that opened the browser.
    task.addOnCompleteListener(completionExecutor, result -> {
      if (closed) return;
      if (token != epoch) {
        firebasePending = false;
        auth.signOut();
        kakaoState.edit().remove(DISCARD_KAKAO_REDIRECT).apply();
        finishLogout();
        return;
      }
      if (discard) {
        auth.signOut();
        kakaoState.edit().remove(DISCARD_KAKAO_REDIRECT).apply();
        finishKakao(token, Failure.CANCELED);
        return;
      }
      if (result.isSuccessful()) {
        FirebaseUser user = result.getResult().getUser();
        FirebaseUser current = auth.getCurrentUser();
        if (SupportedIdentityProviders.hasProvider(user, SupportedIdentityProviders.KAKAO)
            && current != null && user.getUid().equals(current.getUid())) {
          finishKakao(token, null);
          return;
        }
        auth.signOut();
      }
      finishKakao(token, kakaoFailure(result));
    });
  }

  private static Failure kakaoFailure(Task<AuthResult> result) {
    if (result.isCanceled()) return Failure.CANCELED;
    Exception error = result.getException();
    if (error instanceof FirebaseAuthUserCollisionException) return Failure.ACCOUNT_COLLISION;
    if (error instanceof FirebaseNetworkException) return Failure.UNAVAILABLE;
    if (error instanceof FirebaseAuthException) {
      switch (((FirebaseAuthException) error).getErrorCode()) {
        case "ERROR_WEB_CONTEXT_CANCELED":
          return Failure.CANCELED;
        case "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL":
        case "ERROR_CREDENTIAL_ALREADY_IN_USE":
        case "ERROR_EMAIL_ALREADY_IN_USE":
          return Failure.ACCOUNT_COLLISION;
        case "ERROR_OPERATION_NOT_ALLOWED":
        case "ERROR_INVALID_PROVIDER_ID":
        case "ERROR_APP_NOT_AUTHORIZED":
        case "ERROR_INVALID_OAUTH_CLIENT_ID":
        case "ERROR_WEB_STORAGE_UNSUPPORTED":
          return Failure.PROVIDER_UNAVAILABLE;
        case "ERROR_WEB_NETWORK_REQUEST_FAILED":
          return Failure.UNAVAILABLE;
        default:
          break;
      }
    }
    return Failure.UNKNOWN;
  }

  private void finishKakao(long token, Failure failure) {
    firebasePending = false;
    Completion callback = kakaoCallback;
    kakaoCallback = null;
    if (callback != null) finishLogin(token, callback, failure);
  }

  public void signIn(boolean reselect, Completion cb) {
    if (closed || busy) {
      cb.onResult(Failure.UNAVAILABLE);
      return;
    }
    busy = true;
    long token = ++epoch;
    publish();
    if (reselect) {
      auth.signOut();
      source.clear(
          f -> {
            if (token != epoch) return;
            if (f != null) {
              finishLogin(token, cb, f);
              return;
            }
            request(token, cb);
          });
    } else request(token, cb);
  }

  private void request(long token, Completion cb) {
    source.request(
        (credential, f) -> {
          if (token != epoch) return;
          if (f != null || credential == null) {
            finishLogin(token, cb, f == null ? Failure.UNKNOWN : f);
            return;
          }
          firebasePending = true;
          try {
            auth.signInWithCredential(credential)
                .addOnCompleteListener(
                    completionExecutor,
                    task -> {
                      if (closed) return;
                      firebasePending = false;
                      if (token != epoch) {
                        auth.signOut();
                        finishLogout();
                        return;
                      }
                      finishLogin(
                          token,
                          cb,
                          task.isSuccessful() && task.getResult().getUser() != null
                              ? null
                              : task.isCanceled()
                                  ? Failure.CANCELED
                                  : task.getException() instanceof FirebaseNetworkException
                                      ? Failure.UNAVAILABLE
                                      : Failure.UNKNOWN);
                    });
          } catch (RuntimeException invalid) {
            firebasePending = false;
            finishLogin(token, cb, Failure.UNKNOWN);
          }
        });
  }

  private void finishLogin(long token, Completion cb, Failure f) {
    if (closed || token != epoch) return;
    busy = false;
    publish();
    cb.onResult(f);
  }

  public void signOut(Completion cb) {
    if (closed) {
      cb.onResult(Failure.CANCELED);
      return;
    }
    long token = ++epoch;
    busy = true;
    logoutPending = true;
    if (kakaoCallback != null) {
      // Persist the logout decision before the SDK can deliver a cold redirect.
      recordKakaoRedirectDecision(true);
      kakaoCallback = null;
    }
    clearDone = false;
    clearFailure = null;
    logoutCallback = cb;
    auth.signOut();
    publish();
    source.cancel();
    source.clear(
        f -> {
          if (token != epoch) return;
          clearDone = true;
          clearFailure = f;
          finishLogout();
        });
  }

  public void close() {
    closed = true;
    activity.clear();
    kakaoCallback = null;
    ++epoch;
    source.cancel();
    auth.removeAuthStateListener(sdkListener);
    observers.clear();
  }

  private void finishLogout() {
    if (!logoutPending || !clearDone || firebasePending) return;
    auth.signOut();
    logoutPending = false;
    busy = false;
    publish();
    Completion cb = logoutCallback;
    logoutCallback = null;
    if (cb != null) cb.onResult(clearFailure);
  }
}
