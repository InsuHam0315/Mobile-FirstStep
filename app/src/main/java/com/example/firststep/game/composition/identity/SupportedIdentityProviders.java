package com.example.firststep.game.composition.identity;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

final class SupportedIdentityProviders {
  static final String KAKAO = "oidc.kakao";

  private SupportedIdentityProviders() {}

  static boolean isSupported(FirebaseUser user) {
    return hasProvider(user, GoogleAuthProvider.PROVIDER_ID) || hasProvider(user, KAKAO);
  }

  static boolean hasProvider(FirebaseUser user, String providerId) {
    return user != null && !user.isAnonymous()
        && user.getProviderData().stream().anyMatch(info -> providerId.equals(info.getProviderId()));
  }
}
