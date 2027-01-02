# 부기로그 교양 데이터 패키지
작성일 2027-01-02 · 한성대학교 공식 공개자료 기반 · 시연용 초안 (학교의 최종 학적판정 대체 불가)

## 파일 구성
- 교양과목.csv: 과목코드별 마스터 319개. 공개 교육과정표 240개, 시간표에만 확인된 79개.
- 학번별_교양졸업요건.json: 19~23 / 24학번 이후 기준, 예외 및 테스트 사례.
- 교양과목_대체인정.csv: 구과목 인정 및 재수강·학부 대체 규칙 21행.
- 교양영역_학기별근거.csv: 2023 구과목, 2023-1~2026-1 시간표 및 2024 개편표의 근거 1010행. 개편표는 코드가 없어 공란.
- CSV는 UTF-8 BOM, JSON은 UTF-8. 세미콜론 구분 필드는 배열로 변환 가능. PK는 courseCode, 학기별 근거는 복합키 또는 별도 ID 사용.

## 확인 수준
- VERIFIED_CODE: 시간표의 과목코드·과목명·학점과 영역을 대조하여 확인. 과거/최신 확인 학기가 표시됨. 실제 수강학기와 동일한 근거를 우선한다. 다른 학기의 분류를 적용하면 잠정 판정이다.
- HISTORICAL_NAME_MATCH: 2024 개편표와 이름·학점만 확실히 일치. 코드 확인 전 자동 판정 불가.
- UNVERIFIED_AREA / AREA_CONFLICT / CATEGORY_CONFLICT / MANUAL_REVIEW: 학교 확인 필요. AREA_CONFLICT의 영역은 최신 확인 학기 후보이며 자동 확정하지 않는다. 기타 미확인 영역은 임의로 채우지 않는다.
- CATALOG_CLASSIFICATION: 공식 공개 교육과정표 이수구분. TIMETABLE_CLASSIFICATION: 해당 학기 시간표 분류.
- autoAreaEligible은 코드로 검증된 영역 후보 여부이지 미래 개설 확정 또는 모든 학기 인정 보증이 아니다.
- futureRecommendationCandidate는 현재 공개 목록의 추천 후보일 뿐이다. 최신 실제 개설, 대상 학과 및 교과변경 확인 필수.
- code+name 불일치 자료는 근거 파일에 보존하되 자동 매칭에서 제외함.
- 여러 분반의 동일 과목은 중복 제거. 과목코드가 다른 동명 과목은 합치지 않음. 구과목 대체는 학번과 이수학기 조건을 적용한다.

## 구현 순서 (백엔드/프론트)
1. 기존 course 테이블에 courseCode 기준 upsert. 기존 전공 데이터 삭제 금지. 과목명·학점·category 및 areaCode·verification·areaAsOf를 추가.
2. 실제 이수과목은 수강학기, 취득학점, 확정 이수구분, 합격·재수강 여부로 저장. 이수/수강 중 분리. 학적부 분류를 우선.
3. 학번(입학연도)과 대상 학부로 규칙 선택. 확정된 교필 그룹 각각 충족 여부, 선필교 distinct count 및 해당 학점, 전체 교양학점을 독립 계산한다.
4. 19~23학번 구과목은 pre-2024 인정표를 적용하며 같은 학점 중복 합산 금지. REQ0020/REQ0023 등 확인 필요 과목은 수동 검토.
5. 선필교 영역 근거는 동일 학기를 먼저 매칭. 실제 학기가 확인되지 않으면 결과를 잠정 표시하고, 미확인 항목은 자동 PASS/FAIL을 단정하지 않는다.
6. 첫 로그인은 교필 그룹 체크 + 영역별 선필교 검색 + 일교·일선 검색. 로드맵은 미충족 영역을 우선 안내. 커리큘럼만 있거나 개설학기가 미확인된 과목은 미래 학기 확정 추천 금지.

## 주요 공식 근거
- [교양교육과정 이수학점](https://www.hansung.ac.kr/hansung/6219/subview.do) — 일반학번 및 예외.
- [2026-1 학사 및 수강신청 안내](https://www.hansung.ac.kr/bbs/hansung/2127/60429/download.do) — PDF 15~17쪽 및 재수강 안내; 19~23 / 24 이후, 특수학부, 과목 대체.
- [선택필수교양 공개 교육과정표](https://www.hansung.ac.kr/LibArt/5432/subview.do)
- [교양필수 공개 교육과정표](https://www.hansung.ac.kr/LibArt/5417/subview.do)
- [일반교양 공개 교육과정표](https://www.hansung.ac.kr/LibArt/5437/subview.do)
- [2024 교양 개편 자료](https://www.hansung.ac.kr/bbs/hansung/143/70073/download.do) — 과목명 기준 분류 보조 근거.
- [2026-1 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/80918/download.do)
- [2025-2 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/78214/download.do)
- [2025-1 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/75747/download.do)
- [2024-2 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/73721/download.do)
- [2024-1 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/70728/download.do)
- [2023-2 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/68206/download.do)
- [2023-1 공식 강의시간표](https://www.hansung.ac.kr/bbs/hansung/143/65540/download.do)

## 한계 및 확인 필요
- 학교 PDF 링크의 직접 다운로드는 보안 정책으로 차단되었다. 공개 검색에 색인된 학교 공식 문서의 표/행을 대조했고, PDF 원본 전체를 확보해서 전수 확인한 것은 아니다.
- 확보된 학부 시간표는 2023년부터며 최신 확인 학기는 2026-1. 2026-2 및 2027 개설 내역은 미확인. 공개 교육과정표도 개설 확정 시간표가 아니다.
- 일부 PDF 표의 셀 결합·OCR 오류가 있어 코드·이름·학점 불일치를 제외했다. GEN1002/GEN1010, GEN0775/GEN0716, K-POP댄스 (GEN0933/GEN00933/GEN0857) 등 확인 필요.
- 19~23학번은 2026 안내 기준 교필 8~10학점, 세 영역 각 1과목, 총 28학점. 소계 7~9는 표에 수록되지만 영역별 최저학점 수치가 없으므로 독립적인 고정 하한인지 확인 전에는 7학점 미만을 수동 검토. 24 이후는 교필 13, 선필교 15 및 4영역, 총 31.
- 글로벌인재대학·상상력인재학부 예외, 영어 면제, 편입, 18학번 이전 및 재수강/동일과목은 반드시 학적부와 대학 확인. 24 이후 규칙은 현재 안내에 근거한 범위이며 27학년도 신설·변경 여부는 미확인.
- 2024 개편표에는 코드가 없는 과목도 포함된다. 별도 근거 CSV에서 확인 가능하며 코드 없는 과목은 마스터에 임의 삽입하지 않았다.
- 일반선택과 교양 총학점 배분은 학생별 승인·학적부 기준으로 처리한다.

## 선필교 자동 영역 판정 보류 목록
| 과목코드 | 과목명 | 상태 | 후보영역 |
|---|---|---|---|
| GEN0386 | 미술의 이해와 감상 | AREA_CONFLICT | 예술과 스포츠 상상력 |
| GEN0676 | 영화로 보는 패션 | AREA_CONFLICT | 예술과 스포츠 상상력 |
| GEN0692 | 한중일의 움직이는 문화 | UNVERIFIED_AREA | 미확인 |
| GEN0694 | 스마트미디어와 생활 | UNVERIFIED_AREA | 미확인 |
| GEN0719 | IT시대의 웹과 앱 활용 | UNVERIFIED_AREA | 미확인 |
| GEN0731 | 디자인 논리와 창의 | AREA_CONFLICT | 융합적 상상력 |
| GEN0735 | 윤리와 사고 | HISTORICAL_NAME_MATCH | 인문학적 상상력 |
| GEN0746 | 길 위의 인문학 | UNVERIFIED_AREA | 미확인 |
| GEN0776 | 정보화사회와 정보보안 | HISTORICAL_NAME_MATCH | 과학기술 상상력 |
| GEN0827 | 미디어를 통한 경영경제 이해 | UNVERIFIED_AREA | 미확인 |
| GEN0848 | 인류 문제해결을 위한 융합과학 | AREA_CONFLICT | 융합적 상상력 |
| GEN0857 | K-pop 댄스 | UNVERIFIED_AREA | 미확인 |
| GEN0860 | 연극으로 보는 서구문화 | HISTORICAL_NAME_MATCH | 인문학적 상상력 |
| GEN0861 | 디자인과 사회 | AREA_CONFLICT | 융합적 상상력 |
| GEN0933 | K-POP 댄스 | UNVERIFIED_AREA | 미확인 |
| GEN0959 | 한국문화와 한글콘텐츠 | AREA_CONFLICT | 인문학적 상상력 |
| GEN1010 | AI시대의 휴먼브랜드 | UNVERIFIED_AREA | 미확인 |
| GEN1017 | 그랜드투어: 이탈리아와 프랑스로 떠나는 문화여행 | UNVERIFIED_AREA | 미확인 |
| GEN1020 | AI 시대의 회계: ChatGPT를 활용한 스마트 재무분석 | UNVERIFIED_AREA | 미확인 |
| GEN1029 | AI · 플랫폼 경제의 다이나미즘과 미래 | UNVERIFIED_AREA | 미확인 |
| GEN1046 | AI로 다가가는 미적분학 2 | UNVERIFIED_AREA | 미확인 |
| GEN1054 | Hallyu Rising: Power, Impact and the Future of the Korean Wave | UNVERIFIED_AREA | 미확인 |
| GEN1055 | International Migration and Intercultural Cities | UNVERIFIED_AREA | 미확인 |

통계: 교필 / CATALOG_CLASSIFICATION 15개, 교필 / MANUAL_REVIEW 2개, 교필 / TIMETABLE_CLASSIFICATION 3개, 구교필 / TIMETABLE_CLASSIFICATION 14개, 선필교 / AREA_CONFLICT 6개, 선필교 / HISTORICAL_NAME_MATCH 3개, 선필교 / UNVERIFIED_AREA 14개, 선필교 / VERIFIED_CODE 175개, 일교 / CATALOG_CLASSIFICATION 45개, 일교 / TIMETABLE_CLASSIFICATION 16개, 일선 / TIMETABLE_CLASSIFICATION 26개
