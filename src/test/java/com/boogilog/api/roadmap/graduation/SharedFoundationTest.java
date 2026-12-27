package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.Fixtures.completed;
import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer.Bucket;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer.TrackProgress;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker.Shortfall;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 전공기초 과목이 같은 트랙 조합 (컴퓨터공학부 공지) */
class SharedFoundationTest {

    private final GraduationRuleSet rules = GraduationRuleSet.of(Map.of(TRACK_CREDITS, 39.0,
            TRACK_FOUNDATION_CREDITS, 3.0, TRACK_REQUIRED_CREDITS, 15.0, TRACK_ELECTIVE_CREDITS, 21.0));

    /** 공통 전기 BASE + 그 트랙에만 있는 전필 5과목(15학점)·전선 8과목(24학점) */
    private static TrackCurriculum track(String unitId) {
        List<CurriculumCourse> courses = new ArrayList<>();
        courses.add(curriculum(unitId, "BASE", "공통기초", "전기", 1, 2));
        for (int i = 1; i <= 5; i++) {
            courses.add(curriculum(unitId, unitId + "R" + i, "필수" + i, "전필", 2, 1));
        }
        for (int i = 1; i <= 8; i++) {
            courses.add(curriculum(unitId, unitId + "E" + i, "선택" + i, "전선", 3, 1));
        }
        return TrackCurriculum.of(unitId, unitId, courses);
    }

    private static List<CourseCompletion> take(String unitId, int required, int elective) {
        List<CourseCompletion> result = new ArrayList<>();
        for (int i = 1; i <= required; i++) {
            result.add(completed(unitId + "R" + i, "전필", "A0"));
        }
        for (int i = 1; i <= elective; i++) {
            result.add(completed(unitId + "E" + i, "전선", "A0"));
        }
        return result;
    }

    private static List<CourseCompletion> all(List<CourseCompletion> a, List<CourseCompletion> b) {
        List<CourseCompletion> result = new ArrayList<>(List.of(completed("BASE", "전기", "A0")));
        result.addAll(a);
        result.addAll(b);
        return result;
    }

    private CreditAnalyzer.Result analyze(List<CourseCompletion> taken, String first, String second) {
        return CreditAnalyzer.analyze(taken, List.of(track(first), track(second)), rules, Map.of());
    }

    private List<String> trackMessages(CreditAnalyzer.Result r) {
        return GraduationGapChecker.check(r, 0, 0, rules).stream().map(Shortfall::message).toList();
    }

    @Test
    @DisplayName("한 트랙의 전기가 0학점이어도 두 트랙 모두 39학점이면 모자란 게 없다 (순서 상관없음)")
    void zeroFoundationIsFineForOneTrack() {
        for (var pair : List.of(List.of("T035", "T036"), List.of("T036", "T035"))) {
            var r = analyze(all(take("T035", 5, 7), take("T036", 5, 8)), pair.get(0), pair.get(1));
            assertThat(trackMessages(r)).isEmpty();
            assertThat(r.majorCredits()).isEqualTo(78.0);
            TrackProgress exempt = r.tracks().get(pair.indexOf("T036"));
            assertThat(exempt.remaining()).isEqualTo(0.0);
            assertThat(exempt.details()).containsExactly(new Bucket("전기", 0.0, 0.0, 0.0),
                    new Bucket("전필", 15.0, 15.0, 0.0), new Bucket("전선", 24.0, 24.0, 0.0));
        }
    }

    @Test
    @DisplayName("전기만 면제라서 소계 39학점은 그대로 채워야 한다")
    void trackTotalIsStillRequired() {
        var r = analyze(all(take("T035", 5, 7), take("T036", 5, 7)), "T035", "T036");
        assertThat(trackMessages(r)).hasSize(1).first().asString().endsWith("전선 3학점 더 들어야 해요");
    }

    @Test
    @DisplayName("전기를 아예 안 들었으면 한 트랙만 모자라다고 알린다")
    void foundationIsStillNeededOnce() {
        var taken = new ArrayList<>(take("T035", 5, 7));
        taken.addAll(take("T036", 5, 8));
        assertThat(trackMessages(analyze(taken, "T035", "T036"))).containsExactly("T035 전기 3학점 더 들어야 해요");
    }

    @Test
    @DisplayName("전필 15학점을 채우면 안 들은 전필이 있어도 알리지 않고, 모자라면 고를 수 있는 전필을 준다")
    void unfinishedRequiredCoursesDoNotMatterAfter15() {
        List<CurriculumCourse> courses = new ArrayList<>(track("T038").byCode().values());
        courses.add(curriculum("T038", "R6", "필수6", "전필", 4, 1));
        TrackCurriculum web = TrackCurriculum.of("T038", "T038", courses);
        var done = CreditAnalyzer.analyze(take("T038", 5, 0), List.of(web), rules, Map.of());
        assertThat(done.missingRequiredCourses()).isEmpty();
        // 12학점 + 듣는 중 3학점도 채운 것으로 본다
        var taking = new ArrayList<>(take("T038", 4, 0));
        taking.add(com.boogilog.api.roadmap.Fixtures.inProgress("T038R5", "전필"));
        assertThat(CreditAnalyzer.analyze(taking, List.of(web), rules, Map.of("T038R5", 3.0))
                .missingRequiredCourses()).isEmpty();
        assertThat(CreditAnalyzer.analyze(take("T038", 4, 0), List.of(web), rules, Map.of())
                .missingRequiredCourses()).extracting(CreditAnalyzer.MissingCourse::courseCode)
                .containsExactly("T038R5", "R6");
    }

    @Test
    @DisplayName("공지에 없는 조합은 두 트랙 모두 전기가 필요하다")
    void otherPairsKeepTheRule() {
        var r = analyze(all(take("T035", 5, 7), take("T038", 5, 8)), "T035", "T038");
        assertThat(trackMessages(r)).containsExactly("T038 전기 3학점 더 들어야 해요");
    }

    @Test
    @DisplayName("디지털콘텐츠·가상현실은 교육과정 자료가 아직 없어서, 1트랙이어도 웹공학 쪽에 전기를 남긴다")
    void keepsFoundationWhereItCanBeTaken() {
        TrackCurriculum contents = TrackCurriculum.of("T037", "T037", List.of());
        var r = CreditAnalyzer.analyze(List.of(), List.of(contents, track("T038")), rules, Map.of());
        assertThat(r.tracks().get(0).details().get(0).required()).isEqualTo(0.0);
        assertThat(r.tracks().get(1).details().get(0).remaining()).isEqualTo(3.0);
    }
}
