# 2027 academic catalog and cascading picker

My Page now uses the installed Material Components 1.14.0 exposed dropdown Views for college/category and department/school. Both inputs are noneditable (`inputType=none`, null key listener, soft input disabled); changing the parent clears the child draft. A missing or unknown parent disables the dependent menu. Clear resets both optional fields; a guest may save both blank. Other saves require an exact relation from the loaded catalog. Unavailable/empty catalogs disable selection and saving, retain existing data, and expose Retry. The general app theme and existing guide content are unchanged.

## Source and data contract

The official **학과/대학원(2027)** menu has these ordered groups:

| Group | Listed entries |
| --- | ---: |
| 인문콘텐츠융합대학 | 9 |
| 사회과학대학 | 12 |
| AIㆍ첨단대학 | 10 |
| 해양과학대학 | 11 |
| 공과대학 | 8 |
| 자연예술대학 | 8 |
| 대학원 | 4 schools |

The first six total **58** listed undergraduate entries. 교직과 and entries without admissions remain included. The last group lists 일반대학원, 산업대학원, 경영행정대학원 and 교육대학원 only; no graduate programs were inferred. Exact labels such as `AIㆍ첨단대학`, `회계학부`, and `IT융합통신공학과(AX융합통신공학과)` are retained.

Sources: [university directory](https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101012000000&sso=ok), [2027 university page](https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101000000000&sso=ok). Extraction selects `button#sortByDept2027` / `div#box4.sl_box2027`, not the old narrative body or an admissions subset. Archived HTML was retrieved on 2026-11-28; both live pages were fetched and compared with the exact ordered seed again on 2026-11-29.

Readable seed/schema: `app/src/main/assets/academic_catalog/seed_2027.json` and `schema.sql`. `scripts/build_academic_catalog.py` builds the versioned SQLite asset; `--check` verifies rows, schema version, integrity, relations, provenance and the fixed digest. `--extract PRIMARY CROSSCHECK` can reproduce the seed from the two official HTML snapshots. An offline rebuild in ignored evidence was byte-identical to `catalog_2027_v1.sqlite` (SHA256 `c9f50af693ffc174bd5dfa3dfd0e6aba29163633c49a3e69426bd555f9b29c49`).

`AcademicCatalogRepository(Context).load()` performs blocking work on the view model worker. Its generated file is only `filesDir/academic_catalog_2027_v1.sqlite`. It uses read-only SQLite, independent of every user/quest/progress database. The catalog is immutable, so a dedicated read-only adapter avoids attaching it to an existing Room schema or migration chain; installed Room and other dependencies remain unchanged. Loading validates the fixed byte digest, metadata/types, order, counts and integrity. A completed temporary file is synced, validated and closed before checked same-directory rename. A corrupt generated cache can be rebuilt from the packaged asset; an invalid asset is not published. Only this adapter's own temporary files are cleaned up.

`AcademicCatalog` is an immutable pure Java model. `groups()` returns immutable `Group` values with public `label` and `departments`; `findGroup(label)`, `departments(label)` and `contains(college, department)` compare exact labels. The constructor accepts small synthetic catalogs for focused tests. The repository enforces the frozen production catalog.

## Existing data and routing

`CampusChoice.SOFTWARE_COLLEGE` is now `AIㆍ첨단대학`; `LEGACY_SOFTWARE_COLLEGE` retains `컴퓨터소프트웨어특성화대학`. `canonical()` changes only that exact old college **together with** 소프트웨어학과. Its constructor and stored values remain unchanged. My Page and Home display the canonical label for that known pair; existing storage is rewritten only by explicit Save. Both exact software pairs retain the original software guide route. The existing Korean pair retains its own guide action. Other catalog entries do not acquire missions or guides.

Unknown/ambiguous legacy fields, including oversized raw server department strings, stay visible and are not mapped to another college. Invalid relations block Save until explicit menu reselection; oversized values are handled without constructing a bounded `CampusChoice` during rendering. No department-only college inference is performed. Guest/account preferences remain isolated. The existing atomic guest save is reused; profile schema, account confirmation/sync rules, login behavior and progress records are unchanged.

## Validation and handoff

The repaired Studio-JBR gate passed **241 JVM tests**, app assembly and lint (zero errors, 192 warnings). The test APK compiled. The seed matched both live source menus and its rebuilt SQLite bytes matched the packaged asset. Independent exact-patch review passed after the oversized-profile and fixed-cache-digest repairs.

Management subsequently ran all **18** selected Android tests on a fresh Android 35 emulator with window, transition and animator scales set to 0. All passed, including actual software and Korean guide entry, returning to My Page, all seven groups, and the map regression. The default-animation run intermittently missed taps during guide return (16/18). Actual Google sign-in, physical device and TalkBack were outside this run. [Detailed verification](../../harness/handoffs/DepartmentCatalog.md)

Management's subsequent run passed all 11 catalog cases but finished 17/18 overall because an existing fake identity navigation regression acted on a finishing Guide window. The test now waits for the actual focused returned Activity and scopes subsequent real clicks/assertions to its DecorView. Its rebuilt test APK compiled and passed independent source review; the focused regression and combined acceptance remain pending management. Product code is unchanged by this follow-up. The handoff records the replacement test APK hash and supplied runtime logs.

In the next 18-case run the fake identity regression passed, while the picker guide-return case intermittently failed before its next pair selection. That picker test now uses the same focused Activity/Decor synchronization and explicitly awaits shown My Page before dropdown interaction. Its real popup clicks and 90% visibility requirement are retained. Compilation and independent source review passed; management's newest targeted/combined runtime run remains pending. The newest APK hash is in the handoff's final follow-up.
