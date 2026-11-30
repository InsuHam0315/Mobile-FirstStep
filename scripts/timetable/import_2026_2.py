"""Rebuild the pinned KSNU Fall 2026 catalog (Python 3.9+, openpyxl).

Download each official attachment URL printed by --sources to one directory as
ksnu-<fileSid>.xlsx. Then run python scripts/timetable/import_2026_2.py DIR.
All parsing and database generation run offline. Source hashes pin the snapshot.
"""

import argparse
import hashlib
import itertools
import re
import sqlite3
import tempfile
import unicodedata
from pathlib import Path

from openpyxl import load_workbook


SITE = "https://www.kunsan.ac.kr/board/"
QUERY = "boardId=BBS_0000009&menuCd=DOM_000000105001002000&dataSid=1384672"
NOTICE = SITE + "view.kunsan?" + QUERY
HASHES = {
    190218: "aa81041cb9a059b76b9a4ef2f640c8af5d702ad0846e6bf022dc55a202b504b4",
    190219: "a181d7b98be6dcb417a4fc624198c3d06f74b4a794e0d1b9c8df107d03bbf4a1",
    190220: "5cadf7e238063b40a2fe5566916e609c33e9beb2fe54de19890908f30f03071b",
    190221: "122dc6ede4f2a3c97edf10111170dc11621eac7ff366a4c594e003a3cab6faa7",
}
OUTPUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/timetable/2026-2.sqlite"
DAYS = "월화수목금토일"
ROOM = re.compile(r"([^\[\]]*)\[([^\[\]]+)\]")
SCHEMA = """
CREATE TABLE metadata(key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE TABLE sources(file_sid INTEGER PRIMARY KEY, url TEXT NOT NULL,
    sha256 TEXT NOT NULL, workbook_modified TEXT NOT NULL);
CREATE TABLE sections(id INTEGER PRIMARY KEY, course_code TEXT NOT NULL,
    section TEXT NOT NULL, title TEXT NOT NULL, department TEXT, instructor TEXT,
    schedule_raw TEXT, room_raw TEXT, mode TEXT, schedule_status TEXT NOT NULL,
    UNIQUE(course_code,section));
CREATE TABLE meetings(id INTEGER PRIMARY KEY, section_id INTEGER NOT NULL REFERENCES sections,
    weekday INTEGER NOT NULL CHECK(weekday BETWEEN 1 AND 7), period_start INTEGER NOT NULL,
    period_end INTEGER NOT NULL CHECK(period_end >= period_start), room_raw TEXT NOT NULL);
CREATE INDEX meetings_section ON meetings(section_id);
CREATE TABLE listings(section_id INTEGER NOT NULL REFERENCES sections,
    file_sid INTEGER NOT NULL REFERENCES sources, sheet TEXT NOT NULL, row_number INTEGER NOT NULL,
    department TEXT, program TEXT, instructor TEXT, schedule_raw TEXT, target_students TEXT,
    PRIMARY KEY(file_sid,sheet,row_number));
CREATE INDEX listings_section ON listings(section_id);
"""


def url(sid):
    return SITE + "download.kunsan?" + QUERY + f"&command=update&fileSid={sid}"


def meetings(schedule):
    """A bracketed room applies to every day back to the preceding room."""
    if not schedule:
        return []
    result = []
    offset = 0
    for match in ROOM.finditer(schedule):
        if match.start() != offset:
            raise ValueError(f"Unrecognized timetable: {schedule}")
        offset = match.end()
        room = match[2].strip()
        for day in re.split(r",\s*|\s+(?=[월화수목금토일])", match[1].strip(" ,")):
            day = unicodedata.normalize("NFKC", day.strip())
            if not re.fullmatch(r"[월화수목금토일]\s*\d+(?:\s+\d+)*", day):
                raise ValueError(f"Unrecognized periods: {day!r} in {schedule}")
            weekday = DAYS.index(day[0]) + 1
            periods = sorted(set(map(int, day[1:].split())))
            for _, group in itertools.groupby(enumerate(periods), lambda pair: pair[1] - pair[0]):
                run = [period for _, period in group]
                result.append((weekday, run[0], run[-1], room))
    if offset != len(schedule):
        raise ValueError(f"Unparsed timetable: {schedule}")
    return result


def import_sheet(db, sid, sheet):
    rows = sheet.iter_rows(min_row=3, values_only=True)
    header = next(rows)
    for row_number, values in enumerate(rows, 4):
        row = dict(zip(header, values))
        if not row["교과목명"]:  # Department subtotals and spacers
            continue
        code, section = str(row["학수번호"]), str(row["분반"])
        if not re.fullmatch(r"\d{6}", code) or not re.fullmatch(r"\d{2}", section):
            raise ValueError(f"Invalid course/section in {sheet.title}, row {row_number}")
        section_id = int(code) * 100 + int(section)
        instructor = row.get("담당교원")
        program = row.get("전공") or row.get("MD과정") or row.get("MCD과정")
        department = row.get("학과(부)") or row.get("학부") or program or row.get("구분")
        schedule = row.get("시간표")
        mode = row.get("대면/\n비대면") or row.get("강의")
        existing = db.execute("SELECT title FROM sections WHERE id=?", (section_id,)).fetchone()
        title = row["교과목명"].strip()
        if existing and existing[0] != title:
            raise ValueError(f"Inconsistent titles for {code}-{section}: {existing[0]} / {title}")
        # Prefer the general/major schedule when a joint program republishes the class.
        # Preserve every listing's source row and original schedule, including differences.
        if not existing:
            times = meetings(schedule)
            room = ", ".join(dict.fromkeys(time[3] for time in times)) or None
            db.execute("INSERT INTO sections VALUES (?,?,?,?,?,?,?,?,?,?)", (
                section_id, code, section, title, department, instructor, schedule, room, mode,
                "published" if times else "unpublished"))
            db.executemany("""INSERT INTO meetings(section_id,weekday,period_start,period_end,room_raw)
                              VALUES (?,?,?,?,?)""", [(section_id, *time) for time in times])
        db.execute("INSERT INTO listings VALUES (?,?,?,?,?,?,?,?,?)", (
            section_id, sid, sheet.title, row_number, department, program, instructor,
            schedule, row.get("대상 학년, 학과(부)")))


def build(source_dir, output):
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as staging:
        path = Path(staging) / "catalog.sqlite"
        db = sqlite3.connect(path)
        try:
            db.execute("PRAGMA foreign_keys=ON")
            db.executescript(SCHEMA)
            for sid, digest in HASHES.items():
                source = source_dir / f"ksnu-{sid}.xlsx"
                if hashlib.sha256(source.read_bytes()).hexdigest() != digest:
                    raise ValueError(f"Source changed: {source}")
                workbook = load_workbook(source, read_only=True, data_only=True)
                try:
                    db.execute("INSERT INTO sources VALUES (?,?,?,?)", (
                        sid, url(sid), digest, workbook.properties.modified.isoformat()))
                    # The major workbook repeats the entire '전체' sheet in college-specific tabs.
                    for sheet in ([workbook["전체"]] if sid == 190219 else workbook.worksheets):
                        import_sheet(db, sid, sheet)
                finally:
                    workbook.close()
            # Two cross-listed capstone sections have conflicting official times.
            # Keep both originals in listings but exclude them from automated reminders.
            db.execute("""UPDATE sections SET schedule_status='conflict' WHERE id IN
                          (SELECT section_id FROM listings GROUP BY section_id
                           HAVING count(DISTINCT schedule_raw) > 1)""")
            db.execute("""DELETE FROM meetings WHERE section_id IN
                          (SELECT id FROM sections WHERE schedule_status='conflict')""")
            metadata = {
                "term": "2026-2", "source_url": NOTICE, "notice_date": "2026-07-23",
                "latest_workbook_date": "2026-09-01", "source_checked_date": "2026-11-30",
                "publisher": "국립군산대학교", "section_id_format": "course_code * 100 + section",
            }
            for table in ("sections", "meetings", "listings"):
                metadata[table + "_count"] = str(db.execute(f"SELECT count(*) FROM {table}").fetchone()[0])
            db.executemany("INSERT INTO metadata VALUES (?,?)", metadata.items())
            db.commit()
            if db.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
                raise RuntimeError("Catalog integrity check failed")
        finally:
            db.close()
        path.replace(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source_dir", nargs="?", type=Path)
    parser.add_argument("--output", type=Path, default=OUTPUT)
    parser.add_argument("--sources", action="store_true")
    args = parser.parse_args()
    if args.sources:
        for file_sid in HASHES:
            print(f"ksnu-{file_sid}.xlsx {url(file_sid)}")
    elif args.source_dir:
        build(args.source_dir, args.output)
    else:
        parser.error("supply a local source directory or --sources")
