package com.example.firststep.game.composition.identity;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import com.example.firststep.game.auth.*;
import com.example.firststep.game.auth.SessionInactivity.Lease;
import com.example.firststep.game.auth.SessionInactivity.Stage;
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
  private final AndroidSessionInactivity inactivity;
  private static final String DISCARD_KAKAO_REDIRECT = "discardKakaoRedirect";
  private WeakReference<Activity> activity = new WeakReference<>(null);
  private Completion kakaoCallback;
  private boolean checkedKakaoRecovery;
  private boolean closed;
  private final FirebaseAuth.AuthStateListener sdkListener;
  private boolean busy, logoutPending, clearDone;
  private long pendingFirebaseEpoch = -1;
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
        kakaoConfigured, null);
  }

  FirebaseAuthPort(FirebaseAuth auth, CredentialSource source, AndroidSessionInactivity inactivity) {
    this(auth, source,
        androidx.core.content.ContextCompat.getMainExecutor(auth.getApp().getApplicationContext()),
        true, inactivity);
  }

  /**
   * Executor must serialize completion onto the main thread; enables deterministic delivery tests.
   */
  public FirebaseAuthPort(
      FirebaseAuth auth, CredentialSource source, java.util.concurrent.Executor executor) {
    this(auth, source, executor, false, null);
  }

  private FirebaseAuthPort(
      FirebaseAuth auth, CredentialSource source, java.util.concurrent.Executor executor,
      boolean kakaoConfigured, AndroidSessionInactivity inactivity) {
    this.kakaoConfigured = kakaoConfigured;
    this.kakaoState = kakaoConfigured
        ? auth.getApp().getApplicationContext().getSharedPreferences(
            "firststep.identity." + auth.getApp().getPersistenceKey(), Context.MODE_PRIVATE)
        : null;
    this.completionExecutor = executor;
    this.auth = auth;
    this.source = source;
    this.inactivity = inactivity;
    if (inactivity != null) {
      // Google Credential Manager does not supply a recoverable attempt in a new process.
      if (hasLease(Stage.GOOGLE)) inactivity.lease().clear();
      reconcileRestoredUser(true);
      inactivity.observeExpiration(() -> signOut(ignored -> {}, true));
    }
    sdkListener = a -> {
      if (!busy) reconcileRestoredUser(false);
      publish();
    };
    auth.addAuthStateListener(sdkListener);
  }

  public boolean isConfigured() {
    return true;
  }

  public String currentUid() {
    if (closed) return null;
    FirebaseUser u = auth.getCurrentUser();
    return busy || u == null || !authorizes(u.getUid()) ? null : u.getUid();
  }

  boolean authorizes(String uid) {
    return authorization(uid) != null;
  }

  Object authorization(String uid) {
    return inactivity == null ? this : inactivity.lease().authorization(uid);
  }

  private boolean hasLease(Stage stage) {
    if (inactivity == null) return true;
    Lease lease = inactivity.lease().current();
    return lease != null && lease.stage == stage;
  }

  private void reconcileRestoredUser(boolean starting) {
    if (inactivity == null) return;
    FirebaseUser user = auth.getCurrentUser();
    if (user == null) return;
    if (SupportedIdentityProviders.isSupported(user) && authorizes(user.getUid())) return;
    if (hasLease(Stage.KAKAO) && !kakaoState.getBoolean(DISCARD_KAKAO_REDIRECT, false)
        && SupportedIdentityProviders.hasProvider(user, SupportedIdentityProviders.KAKAO)) {
      if (starting && inactivity.lease().accept(Stage.KAKAO, user.getUid())) inactivity.changed();
      return;
    }
    auth.signOut();
  }

  private boolean beginLease(Stage stage) {
    if (inactivity == null) return true;
    Activity host = activity.get();
    if (host == null || host.isFinishing() || host.isDestroyed()
        || !inactivity.lease().begin(stage, host.getTaskId())) return false;
    inactivity.changed();
    return true;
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
    boolean discard = kakaoState.getBoolean(DISCARD_KAKAO_REDIRECT, false)
        || !hasLease(Stage.KAKAO);
    if (pending == null) {
      // The SDK may have saved the result immediately before the old process stopped.
      FirebaseUser current = auth.getCurrentUser();
      if (discard && SupportedIdentityProviders.hasProvider(current, SupportedIdentityProviders.KAKAO)
          && (inactivity == null || !authorizes(current.getUid()))) {
        auth.signOut();
      }
      return false;
    }
    if (discard && inactivity != null) {
      // A rejected cold redirect has no authority over a later explicit sign-in.
      pending.addOnCompleteListener(completionExecutor, this::discardStaleResult);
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
        || host == null || host.isFinishing() || host.isDestroyed() || !beginLease(Stage.KAKAO)) {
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
    kakaoCallback = callback;
    pendingFirebaseEpoch = ++epoch;
    publish();
  }

  private void observeKakao(Task<AuthResult> task, long token, boolean discard) {
    // This listener must outlive the Activity that opened the browser.
    task.addOnCompleteListener(completionExecutor, result -> {
      if (closed) return;
      if (token != epoch) {
        staleCompletion(token, result);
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
    if (pendingFirebaseEpoch == token) pendingFirebaseEpoch = -1;
    Completion callback = kakaoCallback;
    kakaoCallback = null;
    if (callback != null) finishLogin(token, callback, failure, Stage.KAKAO);
  }

  public void signIn(boolean reselect, Completion cb) {
    if (closed || busy || !beginLease(Stage.GOOGLE)) {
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
              finishLogin(token, cb, f, Stage.GOOGLE);
              return;
            }
            request(token, cb);
          });
    } else request(token, cb);
  }

  private void request(long token, Completion cb) {
    if (!hasLease(Stage.GOOGLE)) {
      finishLogin(token, cb, Failure.CANCELED, Stage.GOOGLE);
      return;
    }
    source.request(
        (credential, f) -> {
          if (token != epoch) return;
          if (!hasLease(Stage.GOOGLE)) {
            finishLogin(token, cb, Failure.CANCELED, Stage.GOOGLE);
            return;
          }
          if (f != null || credential == null) {
            finishLogin(token, cb, f == null ? Failure.UNKNOWN : f, Stage.GOOGLE);
            return;
          }
          pendingFirebaseEpoch = token;
          try {
            auth.signInWithCredential(credential)
                .addOnCompleteListener(
                    completionExecutor,
                    task -> {
                      if (closed) return;
                      if (token != epoch) {
                        staleCompletion(token, task);
                        return;
                      }
                      pendingFirebaseEpoch = -1;
                      finishLogin(
                          token,
                          cb,
                          task.isSuccessful() && isCurrentResult(task.getResult())
                              ? null
                              : task.isCanceled()
                                  ? Failure.CANCELED
                                  : task.getException() instanceof FirebaseNetworkException
                                      ? Failure.UNAVAILABLE
                                      : Failure.UNKNOWN,
                          Stage.GOOGLE);
                    });
          } catch (RuntimeException invalid) {
            pendingFirebaseEpoch = -1;
            finishLogin(token, cb, Failure.UNKNOWN, Stage.GOOGLE);
          }
        });
  }

  private void finishLogin(long token, Completion cb, Failure f, Stage provider) {
    if (closed || token != epoch) return;
    if (inactivity != null) {
      inactivity.check(true);
      if (token != epoch) return;
      if (f == null) {
        FirebaseUser user = auth.getCurrentUser();
        String providerId = provider == Stage.KAKAO ? SupportedIdentityProviders.KAKAO
            : GoogleAuthProvider.PROVIDER_ID;
        if (!SupportedIdentityProviders.hasProvider(user, providerId)
            || (!authorizes(user.getUid()) && !inactivity.lease().accept(provider, user.getUid()))) {
          auth.signOut();
          f = Failure.CANCELED;
        }
      }
      if (f != null && hasLease(provider)) {
        inactivity.lease().clear();
        auth.signOut();
      }
      inactivity.changed();
    }
    busy = false;
    publish();
    cb.onResult(f);
  }

  public void signOut(Completion cb) {
    signOut(cb, false);
  }

  private void signOut(Completion cb, boolean expired) {
    if (closed) {
      cb.onResult(Failure.CANCELED);
      return;
    }
    long token = ++epoch;
    busy = true;
    logoutPending = true;
    // Timeout revokes immediately even if the external provider never returns.
    if (expired) pendingFirebaseEpoch = -1;
    if (inactivity != null && !expired) {
      inactivity.lease().clear();
      inactivity.changed();
    }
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

  private void staleCompletion(long token, Task<AuthResult> result) {
    discardStaleResult(result);
    if (pendingFirebaseEpoch != token) return;
    pendingFirebaseEpoch = -1;
    finishLogout();
  }

  private void discardStaleResult(Task<AuthResult> result) {
    if (closed || !result.isSuccessful()) return;
    FirebaseUser stale = result.getResult().getUser();
    if (isCurrentResult(result.getResult())
        && (inactivity == null || !authorizes(stale.getUid()))) auth.signOut();
  }

  private boolean isCurrentResult(AuthResult result) {
    FirebaseUser user = result.getUser();
    FirebaseUser current = auth.getCurrentUser();
    return user != null && current != null && user.getUid().equals(current.getUid());
  }

  private void finishLogout() {
    if (!logoutPending || !clearDone || pendingFirebaseEpoch >= 0) return;
    auth.signOut();
    logoutPending = false;
    busy = false;
    publish();
    Completion cb = logoutCallback;
    logoutCallback = null;
    if (cb != null) cb.onResult(clearFailure);
  }
}
