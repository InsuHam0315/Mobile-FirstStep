# 2026학년도 2학기 시간표

홈에서 과목명, 학과, 교수명, 학수번호 또는 강의실로 분반을 검색하고 여러 수업을 담을 수 있다. 수강편람의 학부 개설 과목 1,236개, 1,718개 분반을 앱에 포함한다. 담은 분반은 로그인한 계정에 동기화한다. 강의실을 직접 확인했는지는 기기별로 보관한다.

## 기기 간 시간표 복원

기존 시간표가 있는 기기에 앱을 업데이트하고 인터넷에 연결한 뒤, 같은 계정으로 홈을 연다. 다른 기기에서도 업데이트 후 로그인하면 담은 분반이 주간 시간표, 다음 수업, 탐방 탭에 반영된다. 기존 기기의 앱을 삭제하면 아직 업로드하지 않은 로컬 시간표를 잃을 수 있다.

Cloud Firestore의 `users/{uid}/timetable2026Fall/{sectionId}`에 분반별 선택 상태 `selected`를 저장한다. 첫 동기화는 서버에 기록이 없는 기존 선택을 추가한다. 선택을 해제한 분반은 서버에 `false`로 남겨, 오래된 기기가 처음 접속해도 해당 수업이 되살아나지 않게 한다. 네트워크가 끊겨도 이 기기의 선택과 보낼 변경을 보존한다. 과목명, 강의 시간과 강의실은 앱에 포함된 학기별 수강편람에서 읽는다.

## 자료와 갱신

[학교 수강편람 공지](https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000009&dataSid=1384672&menuCd=DOM_000000105001002000)의 엑셀 네 개에서 분반을 가져왔다. 같은 분반의 중복 게재는 하나로 묶고 원본 행을 보존한다. 시간 미기재 234개와 자료 간 시간이 다른 2개 분반은 검색할 수 있으며 다음 수업 계산에서는 제외한다.

원본 파일 주소와 파일명은 `python scripts/timetable/import_2026_2.py --sources`로 확인한다. 원본 네 개를 같은 폴더에 저장하고 openpyxl을 설치한 뒤 `python scripts/timetable/import_2026_2.py <원본폴더>`를 실행하면 파일 해시를 확인하고 SQLite 자료를 다시 만든다.

## 수업과 방문 기록

다음 수업은 한국 시간과 학기 중 보강 일정을 기준으로 계산한다. 시험별 시간은 별도 자료가 필요하다. 디지털정보관 151-102호의 AI기반모바일프로그래밍은 학생이 확인한 화·목 11시 시작을 적용한다. 강의실 직접 확인과 Firebase에 저장하는 학과 사무실 방문 기록은 각각 관리한다. 지도는 위치가 등록된 건물로 연결한다.

## Weekly timetable

The home dashboard shows each registered section once per published meeting in a weekly grid. A block opens the section details. Weekend and evening meetings expand the axes. Concurrent meetings share a day column. Sections without a confirmed time appear below the grid. The course picker searches the same local catalogue and marks enrolled sections.
Weekly blocks and course details show the building name, verified campus building number and the catalogue room code. Numbers follow the [official campus tour](https://www.kunsan.ac.kr/vrtour/miryong/index.html). For unmapped buildings the source location is retained.
