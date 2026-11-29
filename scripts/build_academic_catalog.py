#!/usr/bin/env python3
"""Build/check the offline 2027 catalog; --extract verifies both archived official pages."""
import argparse
import hashlib
import re
import json
import sqlite3
import sys
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'app/src/main/assets/academic_catalog'
SEED = ASSETS / 'seed_2027.json'
DB = ASSETS / 'catalog_2027_v1.sqlite'
COUNTS = [9, 12, 10, 11, 8, 8, 4]
SHA256 = 'c9f50af693ffc174bd5dfa3dfd0e6aba29163633c49a3e69426bd555f9b29c49'
REPOSITORY = ROOT / 'app/src/main/java/com/example/firststep/game/content/academic/AcademicCatalogRepository.java'
META = {
    'schema_version': '1', 'catalog_year': '2027', 'group_count': '7',
    'undergraduate_count': '58', 'graduate_school_count': '4',
    'retrieved_date': '2026-11-28', 'live_crosscheck_date': '2026-11-29',
    'primary_url': 'https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101012000000&sso=ok',
    'crosscheck_url': 'https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101000000000&sso=ok',
}

class FooterParser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.depth = 0
        self.box = None
        self.capture = None
        self.parts = []
        self.groups = []
        self.button = False

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == 'button' and attrs.get('id') == 'sortByDept2027':
            self.button = True
        if tag == 'div' and attrs.get('id') == 'box4' and 'sl_box2027' in attrs.get('class', '').split():
            if self.box is not None:
                raise ValueError('duplicate footer box')
            self.box = self.depth
        if self.box is not None and self.depth > self.box:
            if tag == 'h4':
                self.capture, self.parts = 'group', []
            elif tag == 'a' and 'dept' in attrs:
                self.capture, self.parts = 'department', []
        if tag not in ('area', 'base', 'br', 'col', 'embed', 'hr', 'img', 'input', 'link', 'meta', 'param', 'source', 'track', 'wbr'):
            self.depth += 1

    def handle_endtag(self, tag):
        if tag in ('area', 'base', 'br', 'col', 'embed', 'hr', 'img', 'input', 'link', 'meta', 'param', 'source', 'track', 'wbr'):
            return
        self.depth -= 1
        if self.capture and ((tag == 'h4' and self.capture == 'group') or (tag == 'a' and self.capture == 'department')):
            text = ''.join(self.parts).strip()
            if self.capture == 'group':
                self.groups.append({'label': text, 'departments': []})
            else:
                self.groups[-1]['departments'].append(text)
            self.capture = None
        if self.box is not None and self.depth == self.box and tag == 'div':
            self.box = None

    def handle_data(self, data):
        if self.capture:
            self.parts.append(data)

def validate(groups):
    if [len(g['departments']) for g in groups] != COUNTS:
        raise ValueError('unexpected group counts')
    if len({g['label'] for g in groups}) != 7 or groups[-1]['label'] != '대학원':
        raise ValueError('unexpected groups')
    for g in groups:
        labels = g['departments']
        if not g['label'] or len(set(labels)) != len(labels) or any(not x or len(x) > 120 for x in labels):
            raise ValueError('invalid labels')
    if groups[2]['label'] != 'AIㆍ첨단대학' or 'IT융합통신공학과(AX융합통신공학과)' not in groups[2]['departments'] or '교직과' not in groups[1]['departments']:
        raise ValueError('missing exact official labels')

def extract(path):
    parser = FooterParser()
    parser.feed(path.read_text(encoding='utf-8'))
    if not parser.button:
        raise ValueError('2027 footer button absent')
    validate(parser.groups)
    return parser.groups

def build(groups):
    if DB.exists():
        DB.unlink()
    with sqlite3.connect(DB) as db:
        db.executescript((ASSETS / 'schema.sql').read_text(encoding='utf-8-sig'))
        db.executemany('INSERT INTO metadata VALUES (?, ?)', META.items())
        for i, group in enumerate(groups):
            db.execute('INSERT INTO groups VALUES (?, ?)', (i, group['label']))
            db.executemany('INSERT INTO departments VALUES (?, ?, ?)',
                           [(i, j, label) for j, label in enumerate(group['departments'])])
        db.execute('PRAGMA user_version = 1')

def check(groups):
    source = REPOSITORY.read_text(encoding='utf-8-sig')
    match = re.search(r'private static final String SHA256\s*=\s*"([0-9a-f]{64})"', source)
    if not match or match.group(1) != SHA256:
        raise ValueError('repository catalog digest differs')
    if hashlib.sha256(DB.read_bytes()).hexdigest() != SHA256:
        raise ValueError('asset catalog digest differs')
    uri = DB.resolve().as_uri() + '?mode=ro'
    with sqlite3.connect(uri, uri=True) as db:
        assert db.execute('PRAGMA integrity_check').fetchone()[0] == 'ok'
        assert db.execute('PRAGMA user_version').fetchone()[0] == 1
        assert dict(db.execute('SELECT key, value FROM metadata')) == META
        actual = []
        for i, label in db.execute('SELECT position, label FROM groups ORDER BY position'):
            actual.append({'label': label, 'departments': [r[0] for r in db.execute('SELECT label FROM departments WHERE group_position = ? ORDER BY position', (i,))]})
        assert actual == groups
        assert not db.execute('PRAGMA foreign_key_check').fetchall()

if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    ap = argparse.ArgumentParser()
    ap.add_argument('--extract', nargs=2, type=Path, metavar=('PRIMARY', 'CROSSCHECK'))
    ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    if args.extract:
        groups = extract(args.extract[0])
        if groups != extract(args.extract[1]):
            raise ValueError('archived footers disagree')
        SEED.write_text(json.dumps({'metadata': META, 'groups': groups}, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    seed = json.loads(SEED.read_text(encoding='utf-8'))
    if seed['metadata'] != META:
        raise ValueError('metadata differs')
    validate(seed['groups'])
    if not args.check:
        build(seed['groups'])
    check(seed['groups'])
    print('Validated 7 groups: ' + ', '.join(map(str, COUNTS)) + '; undergraduate=58, graduate schools=4')
