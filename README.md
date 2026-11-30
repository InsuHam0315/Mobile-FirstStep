# 국립군산대학교 첫발자국

신입생과 복학생이 캠퍼스 생활 정보를 확인하고, 수업 전에 강의실을 찾아보고, 강린과 함께 학과를 탐방하는 Android 앱입니다.

| 탭 | 학생이 할 수 있는 일 |
| --- | --- |
| 홈 | 오늘의 학생식당 메뉴와 다가오는 학사일정을 확인하고, 통학버스 시간표를 앱 안에서 열 수 있습니다. 수업을 등록하면 다음 수업과 강의실이 표시됩니다. |
| 지도 | 건물·호실을 검색하고 현재 위치와 주요 건물·시설 18곳의 핀을 확인합니다. 디지털정보관에는 출입구 사진이 있습니다. |
| 탐방 | 공통 시설과 등록한 강의실을 미리 찾아가거나, 학과별 소개와 체험을 선택합니다. 소프트웨어학과 현장 탐방은 디지털정보관 출입구 도착 → 카메라로 강린 찾기 → 학과 소개 → 사무실 호수 확인 순서입니다. |
| 마이 | 프로필과 사진을 수정하고, 방문·체험 기록을 확인하고, 방문 장소를 지도에서 다시 열 수 있습니다. |

시간표에서는 **2026학년도 2학기 학부 개설강좌**를 과목명 일부로 검색하고 분반을 골라 담습니다. 예를 들어 `빅데이터프로젝트`는 디지털정보관 **101호**의 AI기반빅데이터프로젝트, AI기반모바일프로그래밍은 **151-102호**의 화·목 수업입니다. 같은 건물의 **151-104호**는 소프트웨어학과 사무실 탐방 목적지입니다. 학과별 콘텐츠와 현장 도착 확인 범위는 [학과 탐방](docs/modules/student-tours/README.md)에서 확인할 수 있습니다.

## 개발 환경에서 실행

1. Android Studio에서 저장소 루트를 열고 Gradle 동기화를 실행합니다. 앱은 Java와 XML Views로 작성되어 있으며 Android SDK 37과 Android Studio의 JBR을 사용합니다.
2. 로그인까지 확인하려면 [Firebase 설정 가이드](docs/FIREBASE_SETUP_KO.md)에 따라 로컬 Android 클라이언트 설정을 준비합니다.
3. 네이버 클라우드 Maps에서 Dynamic Map을 선택하고 Android 패키지 이름 `com.example.firststep`을 등록합니다. 발급받은 Key ID를 저장소 루트의 `firststep.local.properties`에 `naverMapKeyId=발급값`으로 저장한 뒤 빌드합니다.
4. 실행 구성에서 **app**을 선택하고 Android 7.0(API 24) 이상의 기기 또는 에뮬레이터에서 실행합니다. 첫 화면에서 Google 또는 카카오로 로그인합니다.

프로필 사진과 동기화를 마친 방문·체험 기록은 Firebase 계정에 연결됩니다. 시간표에 담은 분반은 같은 계정의 다른 기기에서도 복원됩니다. 기존 시간표를 옮길 때는 수업을 담았던 기기에 새 버전을 업데이트하고 같은 계정으로 홈을 한 번 여세요. 자율 방문 체크는 기기별로 보관합니다. [계정 데이터](docs/modules/firebase/README.md) · [시간표와 자율 방문](docs/modules/student-timetable/README.md)

## 검증

Windows PowerShell에서 아래 명령을 실행하면 단위 테스트, 디버그 APK 빌드, Android Lint를 검사합니다.

```powershell
.\scripts\verify.ps1
```

APK는 `app/build/outputs/apk/debug/app-debug.apk`에 생성됩니다. 디지털정보관에서 GPS·카메라를 사용하는 흐름은 실기기에서 확인할 수 있습니다. 버전별 테스트 결과와 실기기 검증 범위는 [검증 이력](docs/harness/tasks.json)에 기록합니다.

[프로젝트 문서](docs/README.md) · [기능별 구현 문서](docs/modules/README.md) · [라이브러리 및 출처](docs/DEPENDENCIES.md)
