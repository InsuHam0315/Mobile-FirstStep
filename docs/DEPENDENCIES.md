# 첫발자국 의존성

앱의 직접 의존성과 고정 버전은 [앱 빌드 설정](../app/build.gradle.kts)과 [Gradle 버전 목록](../gradle/libs.versions.toml)에 있습니다. Java 코드와 XML Android Views를 사용하며 최소 Android API는 24, 컴파일·대상 API는 37입니다. Java 소스·바이트코드 호환 수준은 11이고 Gradle 데몬에 지정된 JVM은 25입니다. [Gradle 데몬 설정](../gradle/gradle-daemon-jvm.properties)

| Android 앱·빌드 의존성 | 저장소 지정 버전 | 용도 및 출처 |
| --- | --- | --- |
| Android Gradle Plugin / Gradle Wrapper | 9.4.1 / 9.6.0 | Android 빌드와 재현 가능한 Gradle 실행. [래퍼 설정](../gradle/wrapper/gradle-wrapper.properties) |
| desugar_jdk_libs_nio | 2.1.5 | 낮은 API 수준에서 사용하는 Java 라이브러리 API 지원. [Android 문서](https://developer.android.com/studio/write/java8-support) |
| AndroidX Activity KTX / AppCompat / ConstraintLayout | 1.13.0 / 1.8.0 / 2.2.2 | 화면 생명주기, 호환 위젯, XML 레이아웃. [AndroidX](https://developer.android.com/jetpack/androidx) |
| Material Components | 1.14.0 | 테마와 위젯. [공식 저장소](https://github.com/material-components/material-components-android) |
| Firebase BoM / Authentication / Cloud Firestore | BoM 35.1.0 | BoM이 두 SDK의 버전을 결정합니다. 로그인과 계정별 데이터에 사용합니다. [Android SDK 목록](https://firebase.google.com/docs/android/learn-more) |
| AndroidX Credentials / Credentials Play Services Auth / Google ID | 1.6.0 / 1.6.0 / 1.2.1 | Credential Manager를 통한 Google 계정 선택. 카카오 로그인은 Firebase Auth의 OIDC 제공자를 사용합니다. [Google 로그인](https://firebase.google.com/docs/auth/android/google-signin) · [카카오 연동](modules/kakao-login/README.md) |
| 네이버 지도 Android SDK | 3.24.1 | 캠퍼스 배경지도, 건물 마커와 현재 위치 표시. [Android SDK 안내](https://navermaps.github.io/android-map-sdk/guide-ko/1.html) |
| jsoup | 1.24.1 | 대학 공지 HTML 파싱. [사용 코드](../app/src/main/java/com/example/firststep/game/data/remote/CampusBulletin.java) · [공식 사이트](https://jsoup.org/) |
| CameraX core / camera2 / lifecycle / view | 1.4.2 | 카메라 미리보기와 촬영. [CameraX](https://developer.android.com/media/camera/camerax) |
| Room runtime / compiler | 2.7.2 | 로컬 게임 진행 저장과 Java DAO 생성. 컴파일러는 빌드 때 사용합니다. [Room](https://developer.android.com/jetpack/androidx/releases/room) |
| ARCore | 1.48.0 | 기존 AR 탐색 화면의 공간 추적. 매니페스트에서 AR 하드웨어는 선택 사항이며 카메라 오버레이의 동작과 구분됩니다. [매니페스트](../app/src/main/AndroidManifest.xml) · [ARCore 약관](https://developers.google.com/ar/develop/terms) |
| JUnit / AndroidX Test Ext JUnit / Espresso Core | 4.13.2 / 1.3.0 / 3.7.0 | JVM 단위 테스트와 Android 기기 테스트. [JUnit 4](https://junit.org/junit4/) · [AndroidX Test](https://developer.android.com/training/testing/instrumented-tests/androidx-test-libraries) |

## 별도 실행 환경

- **Firestore 규칙 테스트**는 Node.js의 Firebase JS SDK 13.2.0, Rules Unit Testing 6.0.0, Firebase CLI 15.35.0을 사용합니다. 설치 버전은 잠금 파일로 재현할 수 있습니다. [테스트 패키지](../firebase/package.json) · [잠금 파일](../firebase/package-lock.json) · [실행 방법](FIREBASE_SETUP_KO.md)
- **이전 Python 서버**의 FastAPI, SQLAlchemy, DB 드라이버 등은 서버 의존성 파일에 고정되어 있습니다. 현재 앱 런처의 Google·카카오 로그인은 Android Firebase SDK를 직접 사용합니다. [서버 의존성](../backend/requirements.txt) · [현재 인증 구성](../app/src/main/java/com/example/firststep/game/composition/identity/FirebaseIdentityRuntime.java)
- **글꼴**은 Pretendard 1.3.9(Regular·SemiBold·Bold, SIL Open Font License 1.1)를 앱에 포함합니다. [글꼴 파일](../app/src/main/res/font) · [원본 저장소](https://github.com/orioncactus/pretendard)

배포 시 실제 산출물에 포함된 라이브러리의 LICENSE·NOTICE와 해당 SDK 약관을 확인합니다.
