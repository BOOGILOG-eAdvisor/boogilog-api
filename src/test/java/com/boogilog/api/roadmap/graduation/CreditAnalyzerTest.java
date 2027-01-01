package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.Fixtures.completed;
import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static com.boogilog.api.roadmap.Fixtures.inProgress;
import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.graduation.CreditAnalyzer.Bucket;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer.Result;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreditAnalyzerTest {

    // 웹: A 전기, R1·R3·S 전필, E1 전선 / 데이터: B 전기, R2 전필, S·E1 전선
    private final TrackCurriculum web = TrackCurriculum.of("WEB", "웹트랙", List.of(
            curriculum("WEB", "A", "A과목", "전기", 1, 1),
            curriculum("WEB", "R1", "R1과목", "전필", 2, 1),
            curriculum("WEB", "R3", "R3과목", "전필", 3, 1),
            curriculum("WEB", "S", "S과목", "전필", 2, 2),
            curriculum("WEB", "E1", "E1과목", "전선", 2, 2)));
    private final TrackCurriculum data = TrackCurriculum.of("DATA", "데이터트랙", List.of(
            curriculum("DATA", "B", "B과목", "전기", 1, 1),
            curriculum("DATA", "R2", "R2과목", "전필", 2, 2),
            curriculum("DATA", "S", "S과목", "전선", 2, 2),
            curriculum("DATA", "E1", "E1과목", "전선", 2, 2)));

    private final GraduationRuleSet rules = GraduationRuleSet.of(Map.of(
            TOTAL_CREDITS, 130.0, GENERAL_CREDITS, 31.0, TRACK_CREDITS, 39.0,
            TRACK_FOUNDATION_CREDITS, 3.0, TRACK_REQUIRED_CREDITS, 15.0, TRACK_ELECTIVE_CREDITS, 21.0));

    @Test
    @DisplayName("학점을 교양 트랙별로 나누고 재수강은 한번만 센다")
    void splitsCreditsByTrackAndCountsRetakeOnce() {
        Result r = CreditAnalyzer.analyze(List.of(
                completed("G1", "교양", "A+"),
                completed("A", "전기", "A0"),
                completed("B", "전기", "B+"),
                completed("S", "전선", "A+"),
                completed("E1", "전선", "A+"),
                completed("R1", "전필", "F", 2025, 1, 1),
                completed("R1", "전필", "B0", 2025, 2, 2),
                completed("X", "전선", "A0"),
                inProgress("R2", "전필")), List.of(web, data), rules, Map.of("R2", 3.0));

        assertThat(r.earnedCredits()).isEqualTo(21.0);   // 7과목 × 3, R1 은 한 번만
        assertThat(r.generalCredits()).isEqualTo(3.0);
        assertThat(r.inProgressCredits()).isEqualTo(3.0);
        assertThat(r.unassignedCredits()).isEqualTo(3.0); // X 는 두 트랙 교육과정 어디에도 없음
        assertThat(r.majorCredits()).isEqualTo(15.0);

        // S 는 웹에선 전필(모자람), 데이터에선 전선 → 필수 구분을 먼저 채우게 웹으로. E1 은 두 트랙 다 전선 → 덜 채운 데이터로
        var webP = r.tracks().get(0);
        var dataP = r.tracks().get(1);
        assertThat(webP.earned()).isEqualTo(9.0);
        assertThat(webP.remaining()).isEqualTo(30.0);
        assertThat(webP.details()).containsExactly(
                new Bucket("전기", 3.0, 3.0, 0.0),
                new Bucket("전필", 6.0, 15.0, 9.0),
                new Bucket("전선", 0.0, 21.0, 21.0));
        assertThat(dataP.earned()).isEqualTo(6.0);
        assertThat(dataP.details().get(2)).isEqualTo(new Bucket("전선", 3.0, 21.0, 18.0));

        // 전필 미이수: 웹 R3 만 (R2 는 수강 중이라 빠짐)
        assertThat(r.missingRequiredCourses()).extracting(CreditAnalyzer.MissingCourse::courseCode)
                .containsExactly("R3");

        // 평점: 재수강은 마지막 성적(B0)만. (4.5+4+3.5+4.5+4.5+3+4)/7 = 4.0
        assertThat(r.gpa()).isEqualTo(4.0);
        assertThat(r.majorGpa()).isEqualTo(3.92);
    }

    @Test
    @DisplayName("전기를 넘치게 들으면 넘친 학점은 전선으로 인정하고, 인정하지 않는 규칙이면 세지 않는다")
    void foundationExcessCountsAsElectiveUnlessTurnedOff() {
        TrackCurriculum t = TrackCurriculum.of("T", "T트랙", List.of(
                curriculum("T", "F1", "기초1", "전기", 1, 1),
                curriculum("T", "F2", "기초2", "전기", 1, 2)));
        var completions = List.of(completed("F1", "전기", "A0"), completed("F2", "전기", "A0"));

        var now = CreditAnalyzer.analyze(completions, List.of(t), rules, Map.of()).tracks().get(0);
        assertThat(now.details()).containsExactly(
                new Bucket("전기", 6.0, 3.0, 0.0),
                new Bucket("전필", 0.0, 15.0, 15.0),
                new Bucket("전선", 0.0, 21.0, 18.0));
        assertThat(now.earned()).isEqualTo(6.0);
        assertThat(now.remaining()).isEqualTo(33.0);

        GraduationRuleSet turnedOff = GraduationRuleSet.of(Map.of(TRACK_CREDITS, 39.0, TRACK_FOUNDATION_CREDITS, 3.0,
                TRACK_REQUIRED_CREDITS, 15.0, TRACK_ELECTIVE_CREDITS, 21.0, CORE_EXCESS_AS_ELECTIVE, 0.0));
        var off = CreditAnalyzer.analyze(completions, List.of(t), turnedOff, Map.of()).tracks().get(0);
        assertThat(off.details().get(2)).isEqualTo(new Bucket("전선", 0.0, 21.0, 21.0));
        assertThat(off.remaining()).isEqualTo(36.0);  // 39 - 6 이 아니라 전필 15 + 전선 21
    }

    @Test
    @DisplayName("확인된 졸업요건이 없으면 필요학점은 비워둔다")
    void leavesRequiredEmptyWithoutVerifiedRules() {
        Result r = CreditAnalyzer.analyze(List.of(completed("A", "전기", "A0")), List.of(web),
                GraduationRuleSet.of(Map.of()), Map.of());
        assertThat(r.tracks().get(0).required()).isNull();
        assertThat(r.tracks().get(0).remaining()).isNull();
        assertThat(r.tracks().get(0).earned()).isEqualTo(3.0);
    }

    @Test
    void handlesCompletionsWithoutCourseCodes() {
        var records = List.of(
                completed(null, "교양", "A+"),
                completed(null, "전선", "A0"),
                completed("A", "전기", "F", 2025, 1, 1),
                completed("A", "전기", "B0", 2025, 2, 2),
                inProgress(null, "전선"));

        var result = CreditAnalyzer.analyze(
                records, List.of(web), rules, Map.of());

        assertThat(result.earnedCredits()).isEqualTo(9.0);
        assertThat(result.generalCredits()).isEqualTo(3.0);
        assertThat(result.majorCredits()).isEqualTo(3.0);
        assertThat(result.unassignedCredits()).isEqualTo(3.0);
        assertThat(result.inProgressCredits()).isEqualTo(3.0);
        assertThat(result.gpa()).isEqualTo(3.83);
    }
}
