# 첫발자국 Firebase 설정 안내

첫발자국은 Google 또는 카카오로 로그인한 뒤 홈을 엽니다. 학생은 마이페이지에서 이름·학번·학과를 저장할 수 있습니다. 학습 기록과 소프트웨어학과 사무실 방문 기록을 계정에 저장하려면 서버에서 해당 프로필을 확인해야 합니다. [로그인 화면](../app/src/main/java/com/example/firststep/game/ui/identity/IdentityActivity.java) · [Firestore 규칙](../firebase/firestore.rules)

## 새 작업 폴더에서 로그인 빌드 준비하기

1. 기존 Firebase 프로젝트 `firststep-a952f`의 Android 앱 `com.example.firststep`을 확인합니다. 저장소 루트에서 `.\gradlew.bat :app:signingReport`를 실행해 사용할 빌드의 서명 인증서 지문을 확인합니다. Google 로그인에 사용할 SHA-1이 등록되어 있는지 확인합니다.
2. Firebase Authentication에서 Google 제공자가 활성화되어 있는지 확인합니다. 지문이나 제공자 설정이 바뀌면 Android 앱 설정 파일을 다시 받습니다. [Firebase Google 로그인 안내](https://firebase.google.com/docs/auth/android/google-signin)
3. **실제로 빌드할 작업 폴더**의 `app/google-services.json`에 저장하고 루트에서 `.\gradlew.bat :app:assembleDebug`를 실행합니다. 이 파일은 Git에서 제외됩니다. 저장소에는 계정 비밀번호, 서명 개인 키, 서비스 계정 키, 카카오 클라이언트 시크릿을 저장하지 않습니다.

빌드 스크립트는 패키지명이 일치하는 Android 클라이언트 한 개에서 앱 ID, API 키, 웹 OAuth 클라이언트 ID(`client_type = 3`)를 찾고 프로젝트 ID와 함께 설정합니다. 파일이 없거나 필수값이 비면 설정 없이 빌드할 수 있지만 로그인 버튼을 사용할 수 없습니다. 설정을 고친 뒤에는 앱을 다시 빌드합니다. 런타임은 `FirstStepIdentity`라는 이름으로 Firebase 앱을 초기화합니다. 이전 서버용 `firststep.local.properties`의 `googleWebClientId`는 이 로그인 경로에서 사용하지 않습니다. [앱 빌드 설정](../app/build.gradle.kts) · [Firebase 초기화 코드](../app/src/main/java/com/example/firststep/game/composition/identity/FirebaseIdentityRuntime.java)

## 카카오 로그인 확인하기

카카오 버튼은 Firebase의 OpenID Connect 제공자 `oidc.kakao`를 통해 브라우저 인증 화면을 엽니다. 운영자는 Firebase Authentication의 제공자 ID, 인증 코드 흐름, 발급자 `https://kauth.kakao.com`과 Kakao Developers의 카카오 로그인·OpenID Connect 설정을 대조합니다. Firebase에 표시되는 콜백 URI가 카카오 REST API 키에 등록된 리디렉션 URI와 일치해야 합니다. REST API 키는 클라이언트 ID로 사용하며 클라이언트 시크릿은 제공자 콘솔에서만 관리합니다. 신규 프로젝트의 Identity Platform 활성화 및 요금 검토는 운영자 작업입니다. [카카오 연동 기록](modules/kakao-login/README.md) · [Firebase OIDC 안내](https://firebase.google.com/docs/auth/android/openid-connect) · [카카오 설정 안내](https://developers.kakao.com/docs/en/kakaologin/prerequisite)

## 계정 데이터와 로컬 검증

기존 운영 Firestore는 서울 리전(`asia-northeast3`)의 기본 데이터베이스입니다. 계정 범위는 Firebase UID로 구분합니다. [운영 규칙 적용 기록](modules/firebase/README.md) · [저장소의 접근 규칙](../firebase/firestore.rules)

| 문서 경로 | 저장 내용과 조건 |
| --- | --- |
| `users/{uid}` | 본인 이름·학번·학과. 학번은 앞자리 0을 보존하는 문자열입니다. |
| `users/{uid}/studentLearningHistory/{id}` | 프로필이 확인된 Google·카카오 사용자의 강좌·콘텐츠 버전별 첫 퀴즈 완료 요약 |
| `users/{uid}/fieldVisits/software-office` | 같은 조건의 소프트웨어학과 사무실 방문 시각 |
| `users/{uid}/privateProfile/avatar` | 본인만 읽고 변경할 수 있는 프로필 썸네일. JPEG 최대 65,536바이트 |

시간표 등록과 건물 체크리스트는 해당 설치의 계정별 로컬 데이터입니다. DEMO·연습 기록은 계정 기록으로 승격하지 않습니다. 별도 현장 에피소드의 `progressDatasets` 후보 규칙은 위 기본 규칙과 배포 범위가 다릅니다. [시간표 모듈](modules/student-timetable/README.md) · [현장 진행 동기화](modules/progress-sync/README.md)

계정 접근 규칙은 운영 계정 없이 로컬에서 검증할 수 있습니다. Java와 Node.js/npm을 준비한 뒤 저장소 루트의 PowerShell에서 다음을 실행합니다. 이 명령은 테스트용 프로젝트 이름과 로컬 Auth(19094)·Firestore(18084) 에뮬레이터를 사용합니다.

```powershell
cd firebase
npm ci
npx firebase emulators:exec --only auth,firestore --project demo-firststep-h07 --config student-history.local.json "npm test"
```

APK 빌드 결과는 클라이언트 설정을, 로컬 규칙 테스트는 문서 접근 조건을 점검합니다. 실제 Google 계정 선택, 카카오 리디렉션 복귀, 동일 계정의 서버 데이터 복원은 각각 허용된 테스트 계정과 기기에서 확인할 항목입니다.
