# 2026학년도 2학기 시간표

홈에서 과목명, 학과, 교수명, 학수번호 또는 강의실로 분반을 검색하고 여러 수업을 담을 수 있다. 수강편람의 학부 개설 과목 1,236개, 1,718개 분반을 앱에 포함한다. 시간표와 강의실 확인 여부는 이 기기의 로그인 계정별로 보관한다.

## 자료와 갱신

[학교 수강편람 공지](https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000009&dataSid=1384672&menuCd=DOM_000000105001002000)의 엑셀 네 개에서 분반을 가져왔다. 같은 분반의 중복 게재는 하나로 묶고 원본 행을 보존한다. 시간 미기재 234개와 자료 간 시간이 다른 2개 분반은 검색할 수 있으며 다음 수업 계산에서는 제외한다.

원본 파일 주소와 파일명은 `python scripts/timetable/import_2026_2.py --sources`로 확인한다. 원본 네 개를 같은 폴더에 저장하고 openpyxl을 설치한 뒤 `python scripts/timetable/import_2026_2.py <원본폴더>`를 실행하면 파일 해시를 확인하고 SQLite 자료를 다시 만든다.

## 수업과 방문 기록

다음 수업은 한국 시간과 학기 중 보강 일정을 기준으로 계산한다. 시험별 시간은 별도 자료가 필요하다. 디지털정보관 151-102호의 AI기반모바일프로그래밍은 학생이 확인한 화·목 11시 시작을 적용한다. 강의실 직접 확인과 Firebase에 저장하는 학과 사무실 방문 기록은 각각 관리한다. 지도는 위치가 등록된 건물로 연결한다.

## Weekly timetable

The home dashboard shows each registered section once per published meeting in a weekly grid. A block opens the section details. Weekend and evening meetings expand the axes. Concurrent meetings share a day column. Sections without a confirmed time appear below the grid. The course picker searches the same local catalogue and marks enrolled sections.
Weekly blocks and course details show the building name, verified campus building number and the catalogue room code. Numbers follow the [official campus tour](https://www.kunsan.ac.kr/vrtour/miryong/index.html). For unmapped buildings the source location is retained.
