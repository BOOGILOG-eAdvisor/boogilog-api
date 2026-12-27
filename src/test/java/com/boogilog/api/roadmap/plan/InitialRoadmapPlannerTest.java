package com.boogilog.api.roadmap.plan;

import static com.boogilog.api.roadmap.Fixtures.completed;
import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static com.boogilog.api.roadmap.Fixtures.inProgress;
import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.Plan;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.PlannedBlock;
import com.boogilog.api.roadmap.senior.SeniorCourses.Taken;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InitialRoadmapPlannerTest {

    private static PlannedBlock find(Plan plan, String code) {
        return plan.blocks().stream().filter(b -> code.equals(b.courseCode())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("들은 과목은 그 학기에, 남은 전필은 권장 학기에, 모자란 교양·졸업학점은 빈칸으로")
    void placesHistoryRequiredAndEmptyBlocks() {
        // A트랙: A1 전기(1-1) A2·A3 전필 / B트랙: B1 전기(1-2), A2 는 B트랙에선 전선, B2 전필
        TrackCurriculum a = TrackCurriculum.of("A", "A트랙", List.of(
                curriculum("A", "A1", "A1", "전기", 1, 1),
                curriculum("A", "A2", "A2", "전필", 2, 1),
                curriculum("A", "A3", "A3", "전필", 2, 2)));
        TrackCurriculum b = TrackCurriculum.of("B", "B트랙", List.of(
                curriculum("B", "B1", "B1", "전기", 1, 2),
                curriculum("B", "A2", "A2", "전선", 2, 1),
                curriculum("B", "B2", "B2", "전필", 3, 1)));
        GraduationRuleSet rules = GraduationRuleSet.of(Map.of(TOTAL_CREDITS, 33.0, GENERAL_CREDITS, 6.0,
                TRACK_CREDITS, 9.0, TRACK_FOUNDATION_CREDITS, 3.0, TRACK_REQUIRED_CREDITS, 3.0,
                TRACK_ELECTIVE_CREDITS, 3.0, MAX_CREDITS_PER_SEMESTER, 9.0));

        Plan plan = InitialRoadmapPlanner.plan(2025, new Term(2025, 2), List.of(a, b), List.of(
                completed("A1", "전기", "A0", 2025, 1, 1),
                completed("G1", "교양", "B+", 2025, 1, 1),
                inProgress("B1", "전기", 2025, 2)), rules, Map.of("B1", 3.0), true);

        assertThat(find(plan, "A1")).extracting(PlannedBlock::year, PlannedBlock::semester, PlannedBlock::status)
                .containsExactly(1, 1, BlockStatus.COMPLETED);
        assertThat(find(plan, "B1")).extracting(PlannedBlock::year, PlannedBlock::semester, PlannedBlock::status)
                .containsExactly(1, 2, BlockStatus.IN_PROGRESS);
        // 이번 학기(1-2)에 수강 중 기록이 있으니 2-1 부터 채움. 전필은 권장 학기 그대로
        assertThat(find(plan, "A2")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(2, 1);
        assertThat(find(plan, "A3")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(2, 2);
        assertThat(find(plan, "B2")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(3, 1);
        assertThat(find(plan, "A2").reason()).isEqualTo("A트랙 전필 · 권장 2학년 1학기");
        // A2 는 A트랙 전필로 한 번만. B트랙 전선은 넣을 과목이 없어 경고
        assertThat(plan.blocks().stream().filter(x -> "A2".equals(x.courseCode()))).hasSize(1);
        assertThat(plan.warnings()).contains("B트랙 교육과정 과목만으로는 3학점이 모자라요");
        // 교양 6 - 3 = 3 → 빈칸 1개, 졸업 33 - (들은 9 + 전공 계획 9 + 교양 3) = 12 → 자유 빈칸 4개
        assertThat(plan.blocks().stream().filter(x -> "교양 선택".equals(x.title()))).hasSize(1);
        assertThat(plan.blocks().stream().filter(x -> "자유 선택".equals(x.title()))).hasSize(4);
        assertThat(plan.blocks().stream().filter(x -> x.blockType() == BlockType.EMPTY))
                .allMatch(x -> x.year() >= 2);
    }

    @Test
    @DisplayName("권장 학기가 지났거나 학점이 꽉 차면 다음 학기로, 끝까지 없으면 4-2에 넣고 경고")
    void movesWhenExpiredOrFull() {
        List<com.boogilog.api.roadmap.school.CurriculumCourse> courses = new ArrayList<>();
        courses.add(curriculum("C", "C1", "C1", "전필", 1, 1)); // 이미 지난 권장 학기
        for (int i = 2; i <= 9; i++) {
            courses.add(curriculum("C", "C" + i, "C" + i, "전필", 3, 1));
        }
        TrackCurriculum c = TrackCurriculum.of("C", "C트랙", courses);
        GraduationRuleSet rules = GraduationRuleSet.of(Map.of(MAX_CREDITS_PER_SEMESTER, 6.0));

        // 2024 입학, 지금 2026-1 = 3학년 1학기, 이번 학기 기록 없음 → 3-1 부터
        Plan plan = InitialRoadmapPlanner.plan(2024, new Term(2026, 1), List.of(c), List.of(), rules, Map.of(), true);

        assertThat(find(plan, "C1")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(3, 1);
        assertThat(find(plan, "C1").note()).isEqualTo("권장 학기가 지나서 가장 가까운 학기로 옮겼어요");
        assertThat(find(plan, "C2")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(3, 1);
        // 3-1 이 6학점으로 꽉 참 → 같은 1학기인 4-1 → 그다음 아무 학기(3-2, 4-2)
        assertThat(find(plan, "C3")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(4, 1);
        assertThat(find(plan, "C3").note()).isEqualTo("권장 학기 학점이 꽉 차서 옮겼어요");
        assertThat(find(plan, "C5")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(3, 2);
        assertThat(find(plan, "C9")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(4, 2);
        assertThat(find(plan, "C9").note()).contains("학기 학점 한도를 넘어요");
        assertThat(plan.warnings()).anyMatch(w -> w.contains("4학년 2학기에 몰아 넣었어요"));
        assertThat(plan.warnings()).contains("C트랙 이수학점 기준이 확인 전이라 전선은 넣지 않았어요");
    }

    @Test
    @DisplayName("직전 학기 평점 4.0 이상, 15학점 이상, F 없음을 모두 채우면 첫 학기는 한도를 늘려 준다")
    void honorStudentGetsMoreCredits() {
        // 2025 입학, 지금 2026-1(기록 없음) → 2-1 부터. 직전 학기는 2025-2
        Plan honor = planAfter(term("A+", "A+", "A0", "A0", "A0"));
        assertThat(find(honor, "H3")).extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(2, 1);
        assertThat(honor.warnings())
                .contains("직전 학기 성적우수(평점 4.0 이상, 15학점 이상 취득, F 없음)라서 2학년 1학기는 9학점까지 넣었어요");
        // P 과목도 취득 학점에 들어간다
        assertThat(find(planAfter(term("A+", "A+", "A0", "A0", "P")), "H3").year()).isEqualTo(2);
    }

    @Test
    @DisplayName("평점이 낮거나, 15학점이 안 되거나, F 가 있으면 한도를 늘리지 않는다")
    void honorNeedsGpaCreditsAndNoF() {
        List<CourseCompletion> failedStatus = new ArrayList<>(term("A+", "A+", "A+", "A+", "A+"));
        failedStatus.add(CourseCompletion.builder().userId(1L).courseCode("Q").reportedCourseCode("Q")
                .courseNameSnapshot("Q").academicYear(2025).semester(2).completionCategory("교양")
                .completionStatus(CompletionStatus.FAILED).build());
        for (List<CourseCompletion> previous : List.of(
                term("B+", "B+", "B+", "A0", "A0"),                      // 평점 3.7
                term("A+", "A+", "A+", "A+"),                            // 12학점
                term("A+", "A+", "A+", "A+", "NP"),                      // NP 는 취득 학점이 아님
                term("A+", "A+", "A+", "A+", "A+", "A+", "A+", "A+", "F"), // 평점 4.0, 24학점이지만 F
                failedStatus)) {
            // 그대로 6학점 → H3 은 다음 1학기(3-1)로
            assertThat(find(planAfter(previous), "H3"))
                    .extracting(PlannedBlock::year, PlannedBlock::semester).containsExactly(3, 1);
        }
    }

    @Test
    @DisplayName("전필 초과분만큼 전선을 덜 넣고, 인정하지 않는 규칙이면 전선을 기준만큼 따로 넣는다")
    void requiredExcessReplacesElectivesUnlessTurnedOff() {
        TrackCurriculum t = TrackCurriculum.of("T", "T트랙", List.of(
                curriculum("T", "R1", "R1", "전필", 1, 1), curriculum("T", "R2", "R2", "전필", 1, 2),
                curriculum("T", "E1", "E1", "전선", 2, 1), curriculum("T", "E2", "E2", "전선", 2, 2)));
        // 합계 9 = 전필 3 + 전선 6 인데 전필만 6학점을 이미 들음
        Map<String, Double> values = new HashMap<>(Map.of(TRACK_CREDITS, 9.0, TRACK_REQUIRED_CREDITS, 3.0,
                TRACK_ELECTIVE_CREDITS, 6.0));
        assertThat(electives(t, values)).containsExactly("E1");

        values.put(CORE_EXCESS_AS_ELECTIVE, 0.0);
        assertThat(electives(t, values)).containsExactlyInAnyOrder("E1", "E2");
    }

    @Test
    @DisplayName("전필은 기준 학점까지만 넣고(캡스톤디자인 먼저), 남은 학점은 전선으로, 전선이 동나면 남은 전필로 채운다")
    void requiredOnlyUpToStandard() {
        List<com.boogilog.api.roadmap.school.CurriculumCourse> courses = new ArrayList<>(List.of(
                curriculum("T", "R1", "필수1", "전필", 2, 1), curriculum("T", "R2", "필수2", "전필", 2, 2),
                curriculum("T", "R3", "필수3", "전필", 3, 1), curriculum("T", "CAP", "캡스톤디자인", "전필", 4, 1),
                curriculum("T", "E1", "선택1", "전선", 3, 1)));
        Map<String, Double> values = Map.of(TRACK_CREDITS, 9.0, TRACK_REQUIRED_CREDITS, 6.0,
                TRACK_ELECTIVE_CREDITS, 3.0, CAPSTONE_REQUIRED, 1.0);
        assertThat(codes(courses, values)).containsExactlyInAnyOrder("CAP", "R1", "E1");
        assertThat(codes(courses.subList(0, 4), values)).containsExactlyInAnyOrder("CAP", "R1", "R2");
        // 전필 6학점을 이미 채웠어도 캡스톤디자인은 꼭 넣는다
        assertThat(InitialRoadmapPlanner.plan(2025, new Term(2026, 1), List.of(TrackCurriculum.of("T", "T트랙", courses)),
                List.of(completed("R1", "전필", "A0", 2025, 1, 1), completed("R2", "전필", "A0", 2025, 2, 1)),
                GraduationRuleSet.of(values), Map.of(), true).blocks()).extracting(PlannedBlock::courseCode)
                .contains("CAP").doesNotContain("R3");
    }

    @Test
    @DisplayName("같은 트랙 선배가 많이 들은 과목을 먼저 고르고, 진로가 비슷한 선배는 두 배로 세고, 이유에 적는다")
    void prefersCoursesSeniorsTook() {
        TrackCurriculum t = TrackCurriculum.of("T", "T트랙", List.of(
                curriculum("T", "OLD", "지난 과목", "전선", 1, 1),
                curriculum("T", "E1", "선택1", "전선", 2, 1), curriculum("T", "E2", "선택2", "전선", 2, 2),
                curriculum("T", "E3", "선택3", "전선", 3, 1), curriculum("T", "E4", "선택4", "전선", 3, 2)));
        GraduationRuleSet rules = GraduationRuleSet.of(Map.of(TRACK_CREDITS, 9.0));
        Map<String, Map<String, Taken>> seniors = Map.of(
                "T", Map.of("OLD", new Taken(9, 9, 9), "E2", new Taken(3, 0, 9), "E3", new Taken(2, 2, 9),
                        "E4", new Taken(3, 1, 9)),
                "X", Map.of("E1", new Taken(9, 9, 9))); // 다른 트랙 선배는 세지 않는다

        // 학점이 9학점만 필요: 권장 학기가 지난 OLD 와 선배가 안 들은 E1 이 빠진다
        Plan plan = InitialRoadmapPlanner.plan(2025, new Term(2026, 1), List.of(t), List.of(), rules, Map.of(), true,
                null, seniors);
        assertThat(plan.blocks()).extracting(PlannedBlock::courseCode).containsExactlyInAnyOrder("E2", "E3", "E4");
        assertThat(find(plan, "E2").reason()).isEqualTo("T트랙 전선 · 권장 2학년 2학기 · 같은 트랙 선배 9명 중 3명이 수강");
        assertThat(find(plan, "E3").reason())
                .isEqualTo("T트랙 전선 · 권장 3학년 1학기 · 같은 트랙 선배 9명 중 2명이 수강");
        assertThat(find(plan, "E4").reason())
                .isEqualTo("T트랙 전선 · 권장 3학년 2학기 · 같은 트랙 선배 9명 중 3명이 수강");
        // 3학점만 필요하면 2명이어도 둘 다 진로가 비슷한 E3(4점)이 3명이 들은 E2(3점)보다 먼저
        Plan one = InitialRoadmapPlanner.plan(2025, new Term(2026, 1), List.of(t), List.of(),
                GraduationRuleSet.of(Map.of(TRACK_CREDITS, 3.0)), Map.of(), true, null,
                Map.of("T", Map.of("E2", new Taken(3, 0, 9), "E3", new Taken(2, 2, 9))));
        assertThat(one.blocks()).extracting(PlannedBlock::courseCode).containsExactly("E3");
    }

    private static List<String> codes(List<com.boogilog.api.roadmap.school.CurriculumCourse> courses,
                                      Map<String, Double> rules) {
        return InitialRoadmapPlanner.plan(2026, new Term(2026, 1), List.of(TrackCurriculum.of("T", "T트랙", courses)),
                        List.of(), GraduationRuleSet.of(rules), Map.of(), true).blocks().stream()
                .map(PlannedBlock::courseCode).filter(c -> c != null).toList();
    }

    private static List<String> electives(TrackCurriculum t, Map<String, Double> rules) {
        return InitialRoadmapPlanner.plan(2025, new Term(2026, 1), List.of(t), List.of(
                        completed("R1", "전필", "A0", 2025, 1, 1), completed("R2", "전필", "A0", 2025, 2, 1)),
                        GraduationRuleSet.of(rules),
                        Map.of(), true).blocks().stream().map(PlannedBlock::courseCode)
                .filter(c -> c != null && c.startsWith("E")).toList();
    }

    /** 2025-2 학기 성적 (과목당 3학점) */
    private static List<CourseCompletion> term(String... grades) {
        return IntStream.range(0, grades.length)
                .mapToObj(i -> completed("P" + i, "교양", grades[i], 2025, 2, 1)).toList();
    }

    private static Plan planAfter(List<CourseCompletion> previous) {
        TrackCurriculum t = TrackCurriculum.of("H", "H트랙", List.of(
                curriculum("H", "H1", "H1", "전필", 2, 1),
                curriculum("H", "H2", "H2", "전필", 2, 1),
                curriculum("H", "H3", "H3", "전필", 2, 1)));
        return InitialRoadmapPlanner.plan(2025, new Term(2026, 1), List.of(t), previous,
                GraduationRuleSet.of(Map.of(MAX_CREDITS_PER_SEMESTER, 6.0, HONOR_GPA_THRESHOLD, 4.0,
                        HONOR_MAX_CREDITS_PER_SEMESTER, 9.0)), Map.of(), true);
    }

    @Test
    @DisplayName("빈 로드맵은 들은 과목만")
    void emptyModeOnlyHistory() {
        TrackCurriculum a = TrackCurriculum.of("A", "A트랙", List.of(curriculum("A", "A2", "A2", "전필", 2, 1)));
        Plan plan = InitialRoadmapPlanner.plan(2025, new Term(2025, 2), List.of(a),
                List.of(completed("A1", "전기", "A0", 2025, 1, 1), completed("X", "전선", "F", 2025, 1, 1)),
                GraduationRuleSet.of(Map.of()), Map.of(), false);
        assertThat(plan.blocks()).extracting(PlannedBlock::courseCode).containsExactly("A1"); // F 는 빠짐
    }
}
