"""
boogilog-data 의 원본 엑셀과 demo_seed SQL에서 로드맵 엔진 테스트용 시드(data.sql)를 뽑는다.

사용법 (api 레포 루트에서):
    python3 tools/seed/extract_school_seed.py ../boogilog-data > src/main/resources/data.sql

- 학과·트랙 65개 전체, 교육과정은 TRACKS 에 적은 트랙만 넣는다.
- 졸업요건(graduation_requirements)은 아래 REQUIREMENTS 에 손으로 옮겨 적은 값이다.
  공식 홈페이지 본문에서 확인된 기본 규칙만 VERIFIED, 나머지는 PENDING.
- 사용자 표시용 시드는 1~16번 전체를 가져오고, 로드맵 관련 시드는 DEMO_USERS 로 제한한다.
"""
import re
import sys
from pathlib import Path

import openpyxl

TRACKS = ["T038", "T036", "T030"]  # 웹공학, 빅데이터, 게임그래픽디자인
DEMO_USERS = {1, 2, 3, 6, 7, 13}  # 1·7 은 후배, 나머지는 위 트랙을 듣는 선배
DISPLAY_USERS = set(range(1, 17))  # 미니홈피 소유자 이름 표시용 가상 계정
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
    (None, 2016, None, None, "EXTRA_POINTS", ">=", 800, "POINT", "학사규칙10", 10, "VERIFIED", "비교과 800P (R009)"),
    (None, 2016, None, None, "EXTRA_POINTS_PER_SEMESTER", "<=", 200, "POINT", None, None, "VERIFIED", "학기당 200P 인정, 초과분 200P 한도 이월 (공식웹_학사규칙)"),
    (None, 2016, None, None, "MAX_CREDITS_PER_SEMESTER", "<=", 18, "CREDIT", "학사규칙10", 11, "VERIFIED", "학기당 최대 18학점 (R010, 학사경고 예외는 미반영)"),
    (None, 2016, None, None, "HONOR_GPA_THRESHOLD", ">=", 4.0, "GPA", "학사규칙10", 11, "VERIFIED", "직전 학기 평점 4.0 이상이면 (R010 성적우수 예외, 예린 확인 12/22)"),
    (None, 2016, None, None, "HONOR_MAX_CREDITS_PER_SEMESTER", "<=", 21, "CREDIT", "학사규칙10", 11, "VERIFIED", "21학점까지 신청 가능 (성적우수, 예린 확인 12/22)"),
    (None, 2024, None, None, "GENERAL_REQUIRED_CREDITS", ">=", 13, "CREDIT", None, None, "PENDING", "24학번 교필 13 — 학번별 차이 확인 전이라 엔진 미사용"),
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
    for r in list(wb["공식웹_교육과정"].iter_rows(values_only=True))[1:]:
        if r[0] == "웹공학트랙" and "T038" in TRACKS:
            curriculum.append(("웹공학트랙", "T038", r[1], r[2], r[3], r[4], r[5], r[6], r[9], r[10]))
    for r in list(wb["공식웹_교육과정_추가"].iter_rows(values_only=True))[1:]:
        if r[0] in TRACKS and r[0] != "T038":
            curriculum.append((r[1], r[0], r[2], r[3], r[4], r[5], r[6], r[7], r[10], "2026 개설 " + str(r[8])))

    catalog = {}
    for c in curriculum:
        catalog.setdefault(c[5], c[6])
    insert("course_catalog", ["course_code", "course_name", "name_status"],
           [(code, name, "verified") for code, name in sorted(catalog.items())])

    # 2026 실제 개설 기록 (2026_학기비교 시트의 O 표시). 미래 개설 보장 아님
    offerings = []
    for r in list(wb["2026_학기비교"].iter_rows(values_only=True))[1:]:
        if r[0] in catalog:
            if r[2] == "O":
                offerings.append((r[0], 2026, 1))
            if r[3] == "O":
                offerings.append((r[0], 2026, 2))
    insert("course_offerings", ["course_code", "academic_year", "semester"], offerings)

    insert("curriculum_courses",
           ["source_row", "source_unit_name", "academic_unit_id", "recommended_year", "recommended_semester",
            "completion_category", "reported_course_code", "catalog_course_code", "reported_course_name",
            "credits", "source_url", "review_status"],
           [(i + 1, c[0], c[1], c[2], c[3], c[4], c[5], c[5], c[6], c[7], c[8], c[9]) for i, c in enumerate(curriculum)])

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
    # 비밀번호 해시는 옮기지 않는다 (이 시드로는 로그인 못 함)
    demo_rows(sql, "users", 0, keys=DISPLAY_USERS, override={2: "'-'"})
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
