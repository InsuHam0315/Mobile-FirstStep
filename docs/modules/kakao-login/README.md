# Kakao account sign-in

The launcher offers Google and Kakao. A signed-in Firebase UID opens Home and owns the profile and first course completions. My Page handles the student's academic profile. A signed-out return intent, a saved dashboard tab or cancellation returns the student to the login screen.

## Android

The Google action uses Credential Manager. The Kakao action uses the Firebase Android OAuth provider `oidc.kakao` in the named `FirstStepIdentity` app. The Firebase SDK opens the provider-controlled browser, manages the redirect and supplies the signed-in Firebase user. The Application registers the named Firebase app early for cold redirects. The controller can recover pending sign-in across activity recreation. The app never collects a Kakao password or a Kakao client secret.

Profile and learning-history ownership is keyed by Firebase UID. An existing-account collision asks the student to use their original sign-in method. An email match does not initiate account linking. Offline and cross-account storage rules from the student-tours module apply.

## Operator setup

1. In Kakao Developers, select the FirstStep application and enable Kakao Login and OpenID Connect. Add `https://firststep-a952f.firebaseapp.com/__/auth/handler` as an allowed login redirect URI on the REST API key.
2. In the Firebase Authentication provider settings of `firststep-a952f`, review the Identity Platform upgrade and pricing with the owner. Create the OpenID Connect provider with authorization code flow, ID `oidc.kakao`, issuer `https://kauth.kakao.com`, the Kakao REST API key as client ID, and the matching client secret. Keep the secret in the provider console. Confirm that the callback URI shown by Firebase matches the registered URI.
3. At the student-history rollout, production Firestore on `firststep-a952f` received ruleset `be9ced47-d13d-4066-99c7-6fbbb72f19dd`. Compared with the previous release, only the student-history provider allowlist changed. All ten local rule tests passed and the deployed rules matched the tested source on readback. Google and Kakao students can access only their own eligible history.
4. The operator reported Kakao provider configuration and a profile save. Two-device sign-in and restoration remain pending in the [checkpoint log](../../harness/tasks.json). Use the configured APK for this check. Test cancellation, successful sign-in, first profile save and a first quiz completion. Sign back in with the same Kakao identity on a second installation and verify that the record returns. Check a separate Google account for isolation.

[Firebase Android OIDC guide](https://firebase.google.com/docs/auth/android/openid-connect) · [Kakao Login setup](https://developers.kakao.com/docs/en/kakaologin/prerequisite)
