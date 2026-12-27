package com.boogilog.api.roadmap.fork;

import static com.boogilog.api.roadmap.Fixtures.completed;
import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static com.boogilog.api.roadmap.Fixtures.inProgress;
import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.fork.ForkPlanner.Change;
import com.boogilog.api.roadmap.fork.ForkPlanner.ChangeType;
import com.boogilog.api.roadmap.fork.ForkPlanner.Result;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.plan.BlockType;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.PlannedBlock;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse.Block;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse.Semester;
import com.boogilog.api.roadmap.school.CourseRules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 2025학번, 지금은 2026년 2학기(2-2 듣는 중) → 3-1 부터 채운다. 학기당 9학점 */
class ForkPlannerTest {

    private static final TrackCurriculum TRACK = TrackCurriculum.of("A", "A트랙", List.of(
            curriculum("A", "F1", "기초", "전기", 1, 1),
            curriculum("A", "R1", "필수1", "전필", 2, 1),
            curriculum("A", "R2", "필수2", "전필", 3, 1),
            curriculum("A", "R3", "필수3", "전필", 3, 2),
            curriculum("A", "E1", "선택1", "전선", 3, 1),
            curriculum("A", "E2", "선택2", "전선", 3, 2),
            curriculum("A", "E3", "선택3", "전선", 4, 1)));

    private final Map<String, Set<Integer>> offered = new HashMap<>();
    private final Map<String, List<String>> prerequisites = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, Double> rules = new HashMap<>(Map.of(MAX_CREDITS_PER_SEMESTER, 9.0,
            EXTRA_POINTS_PER_SEMESTER, 200.0));
    private double carryOver = 0;

    private static Block course(String code, String title, String category) {
        return new Block(1L, BlockType.COURSE, code, null, title, category, 3.0, null, null, null, null, 1);
    }

    private static Block program(String title, double points) {
        return new Block(1L, BlockType.EXTRACURRICULAR, null, "EX1", title, null, null, points, null, null, null, 1);
    }

    private static Semester sem(int year, int semester, Block... blocks) {
        return new Semester(year, semester, 0, List.of(blocks));
    }

    private Result fork(List<TrackCurriculum> tracks, List<CourseCompletion> completions, Integer fromYear,
                        Semester... source) {
        return ForkPlanner.plan(new ForkPlanner.Input(2025, new Term(2026, 2), tracks, completions,
                GraduationRuleSet.of(rules), Map.of(), List.of(source), "선배", fromYear, null,
                new CourseRules.Rules(2026, offered, prerequisites, names), Map.of("필수3", "R3"), Set.of("G1"),
                carryOver));
    }

    private static final List<CourseCompletion> HISTORY = List.of(completed("F1", "전기", "A0", 2025, 1, 1),
            completed("R1", "전필", "B0", 2026, 1, 1), inProgress("E1", "전선", 2026, 2));

    private static String at(Result r, String title) {
        return r.blocks().stream().filter(b -> title.equals(b.title()) || title.equals(b.courseCode())).findFirst()
                .map(b -> b.year() + "-" + b.semester()).orElse(null);
    }

    private static Change change(Result r, ChangeType type, String title) {
        return r.changes().stream().filter(c -> c.type() == type
                && title.equals((c.before() != null ? c.before() : c.after()).title())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("들은·듣는 중·내 트랙에 없는 전공은 빼고, 원본에 없는 내 전필은 더한다. 교양은 그대로")
    void removesAndAdds() {
        Result r = fork(List.of(TRACK), HISTORY, null,
                sem(3, 1, course("R1", "필수1", "전필"), course("E1", "선택1", "전선"), course("X1", "남의전공", "전필"),
                        course("G1", "교양과목", null)),
                sem(3, 2, course(null, "필수3", null)));

        assertThat(change(r, ChangeType.REMOVE, "필수1").reason()).isEqualTo("이미 이수한 과목");
        assertThat(change(r, ChangeType.REMOVE, "선택1").reason()).isEqualTo("지금 듣고 있는 과목");
        assertThat(change(r, ChangeType.REMOVE, "남의전공").reason()).isEqualTo("내 트랙(A트랙) 교육과정에 없는 과목");
        assertThat(change(r, ChangeType.ADD, "필수2").reason()).isEqualTo("A트랙 전필인데 원본에 없음");
        assertThat(at(r, "필수2")).isEqualTo("3-1");
        assertThat(at(r, "교양과목")).isEqualTo("3-1");
        // 코드 없는 블록도 과목명으로 교육과정에 잇는다
        assertThat(at(r, "R3")).isEqualTo("3-2");
        assertThat(change(r, ChangeType.KEEP, "필수3").reason()).isEqualTo("A트랙 전필이라 그대로 뒀어요");
        assertThat(change(r, ChangeType.KEEP, "교양과목").reason()).isEqualTo("교양이라 그대로 가져왔어요");
        assertThat(r.changes()).hasSize(6);
    }

    @Test
    @DisplayName("개설 기록이 없으면 같은 학점의 빈칸과 사유, 다른 학기에만 열리면 그 학기로")
    void offering() {
        names.putAll(Map.of("E2", "선택2", "E3", "선택3"));
        offered.put("E3", Set.of(1));
        Result r = fork(List.of(TRACK), HISTORY, null,
                sem(3, 2, course("E2", "선택2", "전선"), course("E3", "선택3", "전선")));

        Change empty = change(r, ChangeType.EMPTY, "선택2");
        assertThat(empty.after().title()).isEqualTo("비어 있음");
        assertThat(empty.reason()).isEqualTo("2026년 개설 기록이 없는 과목이라 비워 뒀어요");
        PlannedBlock block = r.blocks().stream().filter(b -> b.blockType() == BlockType.EMPTY).findFirst().orElseThrow();
        assertThat(block.credits()).isEqualTo(3);
        assertThat(block.note()).contains("선택2");
        assertThat(at(r, "E3")).isEqualTo("4-1");
        assertThat(change(r, ChangeType.MOVE, "선택3").reason()).isEqualTo("2026년엔 1학기에만 열려서 옮겼어요");
    }

    @Test
    @DisplayName("캡스톤디자인은 선배 로드맵에 없거나 개설 기록이 없어도 꼭 넣는다")
    void capstoneIsAlwaysIncluded() {
        TrackCurriculum t = TrackCurriculum.of("A", "A트랙", List.of(
                curriculum("A", "R1", "필수1", "전필", 2, 1), curriculum("A", "R2", "필수2", "전필", 3, 1),
                curriculum("A", "CAP", "캡스톤디자인", "전필", 4, 1)));
        rules.put(CAPSTONE_REQUIRED, 1.0);
        rules.put(TRACK_REQUIRED_CREDITS, 3.0); // R1 로 이미 채움
        Result added = fork(List.of(t), HISTORY, null, sem(3, 1, course("G1", "교양과목", null)));
        assertThat(at(added, "CAP")).isEqualTo("4-1");
        assertThat(added.blocks()).noneMatch(b -> "R2".equals(b.courseCode()));

        names.put("CAP", "캡스톤디자인"); // 과목 마스터에는 있는데 개설 기록 없음
        Result kept = fork(List.of(t), HISTORY, null, sem(4, 2, course("CAP", "캡스톤디자인", "전필")));
        assertThat(at(kept, "CAP")).isEqualTo("4-2");
    }

    @Test
    @DisplayName("선수과목은 앞 학기에 먼저 넣고, 원본에 없으면 더한다. 서로 물려 있어도 멈춘다")
    void prerequisites() {
        offered.putAll(Map.of("E3", Set.of(1), "R3", Set.of(2), "R2", Set.of(1)));
        prerequisites.put("R3", List.of("E3"));
        prerequisites.put("R2", List.of("R3"));
        Result r = fork(List.of(TRACK), HISTORY, null, sem(3, 1, course("R2", "필수2", "전필"), course("R3", "필수3", "전필")));
        assertThat(at(r, "E3")).isEqualTo("3-1");
        assertThat(at(r, "R3")).isEqualTo("3-2");
        assertThat(at(r, "R2")).isEqualTo("4-1");
        assertThat(change(r, ChangeType.MOVE, "필수2").reason()).isEqualTo("선수과목 '필수3' 다음 학기로 옮겼어요");

        prerequisites.put("E3", List.of("R2"));
        Result loop = fork(List.of(TRACK), HISTORY, null, sem(3, 1, course("R2", "필수2", "전필")));
        assertThat(loop.warnings()).anyMatch(w -> w.contains("선수과목"));
    }

    @Test
    @DisplayName("학점 한도를 지키고, 자리는 내 전필이 먼저다. 끝까지 자리가 없는 선택 과목은 뺀다")
    void creditCap() {
        rules.put(MAX_CREDITS_PER_SEMESTER, 3.0);
        Result r = fork(List.of(TRACK), HISTORY, null,
                sem(3, 1, course("G1", "교양과목", null), course("R2", "필수2", "전필")),
                sem(3, 2, course("R3", "필수3", "전필")),
                sem(4, 1, course("E2", "선택2", "전선")), sem(4, 2, course("E3", "선택3", "전선")));
        assertThat(at(r, "R2")).isEqualTo("3-1");
        assertThat(change(r, ChangeType.MOVE, "교양과목").reason()).isEqualTo("학기 학점 한도(3학점) 때문에 옮겼어요");
        assertThat(r.changes().stream().filter(c -> c.type() == ChangeType.REMOVE)).hasSize(1)
                .allMatch(c -> c.reason().contains("넣을 수 있는 학기가 없어요"));
        for (int s = 4; s < 8; s++) {
            int slot = s;
            assertThat(r.blocks().stream().filter(b -> (b.year() - 1) * 2 + b.semester() - 1 == slot)
                    .mapToDouble(PlannedBlock::credits).sum()).isLessThanOrEqualTo(3);
        }
    }

    @Test
    @DisplayName("비교과는 학기당 200P(이월분 포함)를 넘으면 다음 학기로")
    void programPoints() {
        carryOver = 100;
        Result r = fork(List.of(), HISTORY, null, sem(3, 1, program("캠프", 80), program("공모전", 50)));
        assertThat(at(r, "캠프")).isEqualTo("3-1");
        assertThat(at(r, "공모전")).isEqualTo("3-2");
        assertThat(change(r, ChangeType.MOVE, "공모전").reason()).isEqualTo("학기당 비교과 200P 한도 때문에 옮겼어요");
    }

    @Test
    @DisplayName("fromYear 이전 학년은 안 가져오고, 지난 학기 과목은 앞으로의 학기로. 트랙이 없으면 전공을 안 거른다")
    void fromYearAndNoTrack() {
        Semester y1 = sem(1, 1, course("X0", "1학년과목", "전선"));
        Semester y2 = sem(2, 1, course("X1", "2학년과목", "전선"));
        Result r = fork(List.of(), HISTORY, 2, y1, y2);
        assertThat(at(r, "1학년과목")).isNull();
        assertThat(at(r, "2학년과목")).isEqualTo("3-1");
        assertThat(change(r, ChangeType.MOVE, "2학년과목").reason()).isEqualTo("이미 지난 학기라 옮겼어요");
        assertThat(r.warnings()).anyMatch(w -> w.contains("트랙을 안 골라서"));
        assertThat(at(fork(List.of(), HISTORY, null, y1, y2), "2학년과목")).isNull();
    }

    @Test
    @DisplayName("트랙 학점이 모자라면 전선을, 교양·졸업학점이 모자라면 빈칸을 더한다")
    void fillsGaps() {
        rules.putAll(Map.of(TRACK_CREDITS, 18.0, GENERAL_CREDITS, 3.0, TOTAL_CREDITS, 24.0));
        Result r = fork(List.of(TRACK), HISTORY, null, sem(3, 1, course("R2", "필수2", "전필")));
        // 들은·듣는 중 9 + 필수2·필수3 6 = 15 → 전선 하나
        assertThat(change(r, ChangeType.ADD, "선택2").reason()).isEqualTo("A트랙 학점이 모자라서 넣은 전선");
        assertThat(at(r, "선택3")).isNull();
        assertThat(r.blocks().stream().filter(b -> b.title().equals("교양 선택"))).hasSize(1);
        assertThat(r.blocks().stream().filter(b -> b.title().equals("자유 선택"))).hasSize(1);
    }
}
