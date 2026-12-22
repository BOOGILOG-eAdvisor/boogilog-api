package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.Fixtures.completed;
import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static com.boogilog.api.roadmap.Fixtures.inProgress;
import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.graduation.GraduationGapChecker.PlannedCourse;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker.Shortfall;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraduationGapCheckerTest {

    private final TrackCurriculum web = TrackCurriculum.of("W", "웹트랙", List.of(
            curriculum("W", "F", "기초", "전기", 1, 1),
            curriculum("W", "R1", "필수1", "전필", 2, 1),
            curriculum("W", "R2", "필수2", "전필", 3, 1),
            curriculum("W", "E1", "선택1", "전선", 3, 2)));
    private final GraduationRuleSet rules = GraduationRuleSet.of(Map.of(TOTAL_CREDITS, 21.0, GENERAL_CREDITS, 6.0,
            TRACK_CREDITS, 12.0, TRACK_FOUNDATION_CREDITS, 3.0, TRACK_REQUIRED_CREDITS, 6.0,
            TRACK_ELECTIVE_CREDITS, 3.0));

    private List<Shortfall> check(List<PlannedCourse> planned, double extraGeneral, double extraFree) {
        var all = GraduationGapChecker.assumeCompleted(List.of(
                completed("F", "전기", "A0"), completed("G1", "교양", "B+"), inProgress("R1", "전필")),
                planned, Map.of("R1", 3.0));
        return GraduationGapChecker.check(CreditAnalyzer.analyze(all, List.of(web), rules, Map.of()), extraGeneral,
                extraFree, rules);
    }

    @Test
    @DisplayName("계획까지 다 들으면 요건을 채울 때는 모자란 게 없다")
    void nothingMissing() {
        assertThat(check(List.of(new PlannedCourse("R2", "필수2", 3), new PlannedCourse("E1", "선택1", 3)), 3, 3))
                .isEmpty();
    }

    @Test
    @DisplayName("전필을 빼면 '전필 3학점 더'와 그 과목이 없다는 안내, 빈칸이 모자라면 교양·졸업학점 부족")
    void reportsMissing() {
        List<Shortfall> result = check(List.of(new PlannedCourse("E1", "선택1", 3)), 0, 0);
        assertThat(result).extracting(Shortfall::message).containsExactly(
                "졸업학점 9학점이 모자라요",
                "교양 3학점 더 들어야 해요",
                "웹트랙 전필 3학점 더 들어야 해요",
                "웹트랙 전필 과목 '필수2' 이(가) 로드맵에 없어요");
    }

    @Test
    @DisplayName("이미 들은 과목을 또 계획해도 두 번 세지 않는다")
    void plannedTwiceCountsOnce() {
        var all = GraduationGapChecker.assumeCompleted(List.of(completed("F", "전기", "A0")),
                List.of(new PlannedCourse("F", "기초", 3)), Map.of());
        assertThat(CreditAnalyzer.analyze(all, List.of(web), rules, Map.of()).earnedCredits()).isEqualTo(3.0);
    }
}
