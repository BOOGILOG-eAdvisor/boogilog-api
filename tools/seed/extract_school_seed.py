"""
boogilog-data 의 원본 엑셀과 demo_seed SQL에서 로드맵 엔진 테스트용 시드(data.sql)를 뽑는다.

사용법 (api 레포 루트에서):
    python3 tools/seed/extract_school_seed.py ../boogilog-data > src/main/resources/data.sql

- 학과·트랙 65개 전체, 교육과정은 엑셀에 과목이 옮겨진 20개 트랙·학과를 넣는다.
- 과목코드가 없는 행(회색, 2026 개설 기록에서 못 찾은 과목)은 뺀다.
- 개설 기록은 2026_학기비교의 O 표시에 과목 검수본을 반영한다. 분반이 확인된 학기는 넣고, "대응표에만 나옴"은 뺀다.
  "못 찾음"은 자동 추출이 분반을 못 읽은 것이라(자료구조, 알고리즘 등도 해당) 미개설로 보지 않고 O 표시를 따른다.
- 과목 마스터는 교육과정 과목 + 과목 검수본에 있는 나머지 과목(교양, 다른 학과 등). 과목 검색에서 쓴다.
  교육과정 밖 과목은 2026년 개설 기록이 있고 1·2학기 이름이 같은 것만 넣고, 분반이 안 읽힌 과목은 needs_review 로 둔다.
- 비교과 355개는 가이드북 안내 정보다 (지금 모집 중이라는 뜻이 아님).
- 졸업요건(graduation_requirements)은 아래 REQUIREMENTS 에 손으로 옮겨 적은 값이다.
  공식 홈페이지 본문에서 확인된 기본 규칙만 VERIFIED, 나머지는 PENDING.
- 사용자 표시용 시드는 1~16번 전체를 가져오고, 로드맵 관련 시드는 DEMO_USERS 로 제한한다.
"""
import re
import sys
from pathlib import Path

import openpyxl

# '공식웹_교육과정' 시트에는 ID 가 없어서 이름으로 잇는다.
# "디자인대학 UXUI 관련 트랙"은 출처 주소가 전트랙_공식링크의 UX/UI 디자인트랙과 같다 (Design/5175)
WEB_SHEET_UNITS = {
    "웹공학트랙": "T038",
    "AI응용학과": "T047",
    "융합보안학과": "T048",
    "디자인대학 UXUI 관련 트랙": "T031",
}
DEMO_USERS = {1, 2, 3, 6, 7, 13}  # 1·7 은 후배, 나머지는 선배
DISPLAY_USERS = set(range(1, 17))  # 미니홈피 소유자 이름 표시용 가상 계정
# 시연 계정 공용 비밀번호의 BCrypt 해시 (PR 21 로그인에서 넣은 값)
DEMO_PASSWORD_HASH = "$2b$10$8IndLJ1UX2bz/guTzkgSLegl.2O8V2N5Yjh7GuBmIcINFcS4ojq1u"
DEMO_ROADMAPS = {2, 3, 6, 12}  # 선배들의 대표 로드맵 (Fork 원본). 1·7 은 시연 때 직접 만든다

# (unit, from, to, completion_type, key, op, value, unit, sheet, row, status, note)
REQUIREMENTS = [
    (None, 2016, None, None, "TOTAL_CREDITS", ">=", 130, "CREDIT", "학사규칙10", 9, "VERIFIED", "교과 130학점 이상 (R008)"),
    (None, 2016, None, None, "GENERAL_CREDITS", ">=", 31, "CREDIT", "학사규칙10", 9, "VERIFIED", "교양 31학점 이상 (R008)"),
    (None, 2016, None, None, "MAJOR_CREDITS", ">=", 78, "CREDIT", "학사규칙10", 9, "VERIFIED", "전공 78학점 이상 (R008)"),
    (None, 2017, None, "융합전공Ⅰ", "TRACK_CREDITS", ">=", 39, "CREDIT", "학사규칙10", 2, "VERIFIED", "트랙별 총 39 (R001/R002)"),
    (None, 2017, None, "융합전공Ⅰ", "TRACK_FOUNDATION_CREDITS", ">=", 3, "CREDIT", "학사규칙10", 2, "VERIFIED", "전공기초 3"),
    (None, 2017, None, "융합전공Ⅰ", "TRACK_REQUIRED_CREDITS", ">=", 15, "CREDIT", "학사규칙10", 2, "VERIFIED", "전공필수 15"),
    (None, 2017, None, "융합전공Ⅰ", "TRACK_ELECTIVE_CREDITS", ">=", 21, "CREDIT", "학사규칙10", 2, "VERIFIED", "전공선택 21"),
    (None, 2017, None, "심화전공", "TRACK_CREDITS", ">=", 78, "CREDIT", "학사규칙10", 6, "VERIFIED", "학과·전공 하나만 이수: 총 78 (R005)"),
    (None, 2017, None, "심화전공", "TRACK_FOUNDATION_CREDITS", ">=", 3, "CREDIT", "학사규칙10", 6, "VERIFIED", "전공기초 3"),
    (None, 2017, None, "심화전공", "TRACK_REQUIRED_CREDITS", ">=", 15, "CREDIT", "학사규칙10", 6, "VERIFIED", "전공필수 15"),
    (None, 2017, None, "심화전공", "TRACK_ELECTIVE_CREDITS", ">=", 60, "CREDIT", "학사규칙10", 6, "VERIFIED", "전공선택 60"),
    *[(unit, 2017, None, "심화전공", key, ">=", value, "CREDIT", "학사규칙10", 6, "VERIFIED", note)
      for unit in ("T046", "T047", "T048")  # 창의융합대학 학과 (홈페이지 6218 전공 이수학점)
      for key, value, note in (("TRACK_REQUIRED_CREDITS", 21, "창의융합대학 학과 전공필수 21"),
                               ("TRACK_ELECTIVE_CREDITS", 54, "창의융합대학 학과 전공선택 54"))],
    (None, 2016, None, None, "EXTRA_POINTS", ">=", 800, "POINT", "학사규칙10", 10, "VERIFIED", "비교과 800P (R009)"),
    (None, 2016, None, None, "EXTRA_POINTS_PER_SEMESTER", "<=", 200, "POINT", None, None, "VERIFIED", "학기당 200P 인정, 초과분 200P 한도 이월 (공식웹_학사규칙)"),
    (None, 2016, None, None, "MAX_CREDITS_PER_SEMESTER", "<=", 18, "CREDIT", "학사규칙10", 11, "VERIFIED", "학기당 최대 18학점 (R010, 학사경고 예외는 미반영)"),
    (None, 2016, None, None, "HONOR_GPA_THRESHOLD", ">=", 4.0, "GPA", "학사규칙10", 11, "VERIFIED", "직전 학기 평점 4.0 이상이면 (R010 성적우수 예외, 예린 확인 12/22)"),
    (None, 2016, None, None, "HONOR_MIN_CREDITS", ">=", 15, "CREDIT", None, None, "VERIFIED", "성적우수는 직전 학기 15학점 이상 취득, F 없음도 필요 (2026-1 학업이수가이드 6쪽)"),
    (None, 2016, None, None, "HONOR_MAX_CREDITS_PER_SEMESTER", "<=", 21, "CREDIT", "학사규칙10", 11, "VERIFIED", "21학점까지 신청 가능 (성적우수, 예린 확인 12/22)"),
    (None, 2024, None, None, "GENERAL_REQUIRED_CREDITS", ">=", 13, "CREDIT", None, None, "PENDING", "24학번 교필 13 — 학번별 차이 확인 전이라 엔진 미사용"),
    # 전기·전필 초과분의 전선 인정은 학교 확인 중이라 넣지 않음 (규칙이 없으면 인정). 인정하지 않는다고 확인되면
    # CORE_EXCESS_AS_ELECTIVE 를 값 0, VERIFIED 로 추가
]


def q(v):
    if v is None:
        return "NULL"
    if isinstance(v, bool):
        return "TRUE" if v else "FALSE"
    if isinstance(v, (int, float)):
        return str(v)
    return "'" + str(v).replace("'", "''") + "'"


def insert(table, cols, rows):
    if not rows:
        return
    print(f"INSERT INTO {table} ({', '.join(cols)}) VALUES")
    print(",\n".join("  (" + ", ".join(q(v) for v in r) + ")" for r in rows) + ";\n")


def demo_rows(sql, table, key_col, keys=DEMO_USERS, override=None):
    """key_col 번째 칸이 keys 에 있는 행만. override = {칸 번호: 바꿔 넣을 값}"""
    m = re.search(rf"INSERT INTO {table} \(([^)]*)\) VALUES\n(.*?);\n", sql, re.S)
    cols = [c.strip() for c in m.group(1).split(",")]
    rows = []
    for line in m.group(2).splitlines():
        line = line.strip().rstrip(",")
        if not line.startswith("("):
            continue
        vals = re.findall(r"'(?:[^']|'')*'|NULL|TRUE|FALSE|[-0-9.]+", line[1:-1])
        if int(vals[key_col]) in keys:
            for i, v in (override or {}).items():
                vals[i] = v
            rows.append(vals)
    print(f"INSERT INTO {table} ({', '.join(cols)}) VALUES")
    print(",\n".join("  (" + ", ".join(r) + ")" for r in rows) + ";\n")


def main(data_repo):
    root = Path(data_repo)
    wb = openpyxl.load_workbook(root / "raw/BOOGILOG_2026_school_data.xlsx", read_only=True)
    print("-- 로드맵 엔진 테스트용 시드 (tools/seed/extract_school_seed.py 로 생성, 직접 고치지 말 것)")
    print("-- 출처: boogilog-data raw/BOOGILOG_2026_school_data.xlsx, demo_seed/boogilog_demo_seed.sql\n")

    units = [r[:8] for r in list(wb["전공학과65"].iter_rows(values_only=True))[1:] if r[0]]
    insert("academic_units",
           ["unit_id", "college_name", "department_name", "unit_name", "unit_type", "reference_year", "pdf_page", "review_status"],
           units)

    curriculum = []
    skipped = []

    def add(source_name, unit, year, semester, category, code, name, credits, url, status):
        if not code:
            skipped.append(f"{source_name} {name}")
            return
        if category == "전선(상호)":  # 다른 학과와 서로 인정하는 전선. 계산은 전선과 같다
            category, status = "전선", f"{status}, 상호인정"
        curriculum.append((source_name, unit, year, semester, category, code, name, credits, url, status))

    for r in list(wb["공식웹_교육과정"].iter_rows(values_only=True))[1:]:
        if r[0]:
            add(r[0], WEB_SHEET_UNITS[r[0]], r[1], r[2], r[3], r[4], r[5], r[6], r[9], r[10])
    for r in list(wb["공식웹_교육과정_추가"].iter_rows(values_only=True))[1:]:
        if r[0]:
            add(r[1], r[0], r[2], r[3], r[4], r[5], r[6], r[7], r[10], "2026 개설 " + str(r[8]))
    print(f"교육과정 {len(curriculum)}행, 코드가 없어 뺀 과목 {len(skipped)}개: {', '.join(skipped)}", file=sys.stderr)

    # 2026 실제 개설 기록 (2026_학기비교 시트의 O 표시). 미래 개설 보장 아님
    observed = {r[0]: r for r in wb["2026_학기비교"].iter_rows(values_only=True)}
    audits = [{r[0]: r for r in list(wb[f"2026-{semester}_과목_검수본"].iter_rows(values_only=True))[1:] if r[0]}
              for semester in (1, 2)]

    def offered_semesters(code):
        found = []
        for semester, audit in enumerate(audits, start=1):
            _, _, _, verdict, section, *_ = audit.get(code, (None,) * 7)
            marked = code in observed and observed[code][1 + semester] == "O"
            if section == "있음" or (marked and verdict != "대응표에만 나옴"):
                found.append(semester)
        return found

    catalog = {}
    for c in curriculum:
        catalog.setdefault(c[5], (c[6], "verified"))
    unclear = []
    for code in sorted(set(audits[0]) | set(audits[1])):
        if code in catalog or not offered_semesters(code):
            continue
        rows = [audit[code] for audit in audits if code in audit]
        names = {re.sub(r"\s+", "", r[1] or ""): r[1] for r in rows}  # 띄어쓰기만 다르면 같은 이름
        if len(names) != 1 or "" in names:
            unclear.append(code)
            continue
        sectioned = any(r[4] == "있음" for r in rows)
        catalog[code] = (next(iter(names.values())).strip(), "verified" if sectioned else "needs_review")
    print(f"과목 마스터 {len(catalog)}개, 이름이 갈려서 뺀 과목 {len(unclear)}개: {', '.join(unclear)}", file=sys.stderr)
    insert("course_catalog", ["course_code", "course_name", "name_status"],
           [(code, *catalog[code]) for code in sorted(catalog)])

    offerings = [(code, 2026, semester) for code in sorted(catalog) for semester in offered_semesters(code)]
    insert("course_offerings", ["course_code", "academic_year", "semester"], offerings)

    insert("curriculum_courses",
           ["source_row", "source_unit_name", "academic_unit_id", "recommended_year", "recommended_semester",
            "completion_category", "reported_course_code", "catalog_course_code", "reported_course_name",
            "credits", "source_url", "review_status"],
           [(i + 1, c[0], c[1], c[2], c[3], c[4], c[5], c[5], c[6], c[7], c[8], c[9]) for i, c in enumerate(curriculum)])

    insert("extracurricular_programs",
           ["program_id", "program_name", "support_area", "activity_type", "operating_period", "points_guide",
            "notes", "pdf_page", "recruitment_status"],
           [(*r[:7], str(r[7]), r[8]) for r in list(wb["비교과355"].iter_rows(values_only=True))[1:] if r[0]])

    print("""-- 비교과 방식: boogilog-data demo_seed/v2/08_v2_seed.sql 과 같은 값. 이름에 '온라인'이 있으면 ONLINE, 시안에 나오는 8개는 시연용 값, 나머지는 NULL(미확인)
UPDATE extracurricular_programs SET delivery_mode = 'ONLINE' WHERE program_name LIKE '%온라인%' OR program_id IN ('EX0050', 'EX0052', 'EX0148');
UPDATE extracurricular_programs SET delivery_mode = 'OFFLINE' WHERE program_id IN ('EX0152', 'EX0175', 'EX0187', 'EX0188');
UPDATE extracurricular_programs SET delivery_mode = 'MIXED' WHERE program_id = 'EX0140';
""")

    insert("graduation_requirements",
           ["academic_unit_id", "admission_year_from", "admission_year_to", "completion_type", "requirement_key",
            "comparison_operator", "requirement_value", "value_unit", "source_sheet", "source_row",
            "verification_status", "rule_note"],
           REQUIREMENTS)

    sql = (root / "demo_seed/boogilog_demo_seed.sql").read_text(encoding="utf-8")
    print("-- 시연용 가상 학생 (synthetic) id " + ", ".join(map(str, sorted(DEMO_USERS))))
    demo_rows(sql, "student_profiles", 0)
    demo_rows(sql, "student_tracks", 0)
    demo_rows(sql, "course_completions", 1)
    demo_rows(sql, "program_completions", 1)
    demo_rows(sql, "users", 0, keys=DISPLAY_USERS, override={2: q(DEMO_PASSWORD_HASH)})
    demo_rows(sql, "user_privacy_settings", 0)
    demo_rows(sql, "homepage_likes", 1)
    demo_rows(sql, "homepage_visits", 1)
    demo_rows(sql, "roadmaps", 0, DEMO_ROADMAPS)
    demo_rows(sql, "roadmap_blocks", 1, DEMO_ROADMAPS)
    print("-- 위에서 id 를 직접 넣었으니, 새로 추가되는 행은 1000번부터 쓰게 한다 (H2)")
    for table in ["course_completions", "program_completions", "users", "homepage_visits", "roadmaps"]:
        print(f"ALTER TABLE {table} ALTER COLUMN id RESTART WITH 1000;")
    print("ALTER TABLE roadmap_blocks ALTER COLUMN id RESTART WITH 2000;")


if __name__ == "__main__":
    main(sys.argv[1])
