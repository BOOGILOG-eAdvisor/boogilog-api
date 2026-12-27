package com.boogilog.api.roadmap.suggest;

import com.boogilog.api.roadmap.career.RelatedWords;
import com.boogilog.api.roadmap.graduation.Capstone;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.Josa;
import com.boogilog.api.roadmap.school.CourseRules;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.suggest.dto.CourseSuggestionResponse.Course;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 남은 졸업학점에 들을 과목 추천 (순수 로직, DB 없이 테스트 가능).
 *
 * 후보: 내 트랙 과목 전부 + 다른 트랙 과목은 듣고 싶은 것(keyword)과 맞을 때만.
 *       이미 들은·듣는 중·로드맵에 있는 과목과 최근 해에 안 열린 과목은 뺀다.
 * 점수(학교 기준이 아니라 직접 정한 값, 큰 이유 하나가 작은 이유들을 이기게 벌려 둠):
 *   듣고 싶은 것이 과목 이름에 있음 200 (비슷한 말이면 100)
 *   빠진 캡스톤디자인(졸업 필수) 150 · 모자란 전필·전기 60 · 희망 진로와 맞음 30 · 관심사와 맞음 20 · 내 트랙 전필 10
 * 듣고 싶은 것을 적었는데 맞는 과목이 하나라도 있으면 맞는 과목만 준다.
 */
final class CourseSuggester {

    private CourseSuggester() {
    }

    /** shortCore: 전기·전필이 아직 모자란 (트랙 id + 이수구분) */
    record Input(List<TrackCurriculum> myTracks, List<TrackCurriculum> otherTracks, Set<String> have,
                 Set<String> shortCore, boolean needCapstone, CourseRules.Rules courses, String keyword, String career, String interests) {
    }

    record Result(List<Course> courses, boolean keywordMatched) {
    }

    private record Scored(int score, CurriculumCourse course, Course view, boolean wanted) {
    }

    static Result suggest(Input in, int limit) {
        List<String> wanted = words(in.keyword());
        List<String> career = words(in.career());
        List<String> interests = words(in.interests());
        Map<String, Scored> best = new HashMap<>();
        for (TrackCurriculum t : in.myTracks()) {
            t.byCode().values().forEach(cc -> add(best, score(in, t, cc, true, wanted, career, interests)));
        }
        if (!wanted.isEmpty()) {
            for (TrackCurriculum t : in.otherTracks()) {
                t.byCode().values().stream()
                        .filter(cc -> in.myTracks().stream().noneMatch(m -> m.contains(cc.getCourseCode())))
                        .map(cc -> score(in, t, cc, false, wanted, career, interests))
                        .filter(s -> s != null && s.wanted()).forEach(s -> add(best, s));
            }
        }
        boolean matched = best.values().stream().anyMatch(Scored::wanted);
        List<Course> courses = best.values().stream()
                .filter(s -> !matched || s.wanted())
                .sorted(Comparator.comparingInt(Scored::score).reversed()
                        .thenComparing(s -> s.view().category() == null)
                        .thenComparing(s -> s.course().getRecommendedYear())
                        .thenComparing(s -> s.course().getRecommendedSemester())
                        .thenComparing(s -> s.view().courseCode()))
                .limit(limit).map(Scored::view).toList();
        return new Result(courses, matched);
    }

    private static void add(Map<String, Scored> best, Scored s) {
        if (s != null) {
            best.merge(s.view().courseCode(), s, (a, b) -> b.score() > a.score() ? b : a);
        }
    }

    private static Scored score(Input in, TrackCurriculum t, CurriculumCourse cc, boolean mine, List<String> wanted,
                                List<String> career, List<String> interests) {
        String code = cc.getCourseCode();
        if (code == null || in.have().contains(code) || in.courses().offeredSemesters(code).isEmpty()) {
            return null;
        }
        String name = cc.getReportedCourseName();
        String category = mine ? cc.getCompletionCategory() : null;
        int score = 0;
        List<String> reasons = new ArrayList<>();
        String exact = wanted.stream().filter(w -> contains(name, w)).findFirst().orElse(null);
        String similar = exact != null ? null : wanted.stream().filter(w -> related(name, w)).findFirst().orElse(null);
        if (exact != null || similar != null) {
            score += exact != null ? 200 : 100;
            reasons.add("듣고 싶다고 한 '" + (exact != null ? exact : similar) + "' 관련 과목");
        }
        if (mine && in.needCapstone() && Capstone.isCapstone(cc)) {
            score += 150;
            reasons.add("졸업 필수인 캡스톤디자인이 아직 없음");
        }
        if (mine && in.shortCore().contains(t.unitId() + category)) {
            score += 60;
            reasons.add(t.name() + " " + category + " 학점이 아직 모자람");
        }
        String job = career.stream().filter(w -> contains(name, w) || related(name, w)).findFirst().orElse(null);
        if (job != null) {
            score += 30;
            reasons.add("희망 진로 " + Josa.attach(in.career().trim(), "과", "와") + " 관련 있음");
        }
        String interest = interests.stream().filter(w -> contains(name, w) || related(name, w)).findFirst()
                .orElse(null);
        if (interest != null) {
            score += 20;
            reasons.add("관심사 '" + interest + "' 관련 과목");
        }
        if ("전필".equals(category)) {
            score += 10;
            if (!in.shortCore().contains(t.unitId() + category)) {
                reasons.add(t.name() + " 전필이라 전공에 도움이 됨");
            }
        }
        if (reasons.isEmpty()) {
            reasons.add(t.name() + " " + category);
        }
        Course view = new Course(code, name, cc.getCredits().doubleValue(), t.unitId(), t.name(), category,
                in.courses().offeredSemesters(code), String.join(", ", reasons.subList(0, Math.min(2, reasons.size()))));
        return new Scored(score, cc, view, exact != null || similar != null);
    }

    private static boolean related(String name, String word) {
        return RelatedWords.of(word).stream().anyMatch(r -> contains(name, r));
    }

    /** 한 글자 낱말("웹", "법")은 과목 이름의 낱말이 그 글자로 시작할 때만 ("방법론"은 "법"이 아님) */
    private static boolean contains(String courseName, String word) {
        String w = norm(word);
        if (w.length() == 1) {
            return Stream.of(courseName.split("[^\\p{L}\\p{N}]+")).anyMatch(p -> norm(p).startsWith(w));
        }
        return norm(courseName).contains(w);
    }

    private static List<String> words(String text) {
        return text == null ? List.of()
                : Stream.of(text.split("[·・,/\\s]+")).map(CourseSuggester::norm)
                        .filter(w -> !w.isEmpty() && !COMMON.contains(w)).distinct().toList();
    }

    /** 어느 진로에나 붙어서 과목을 가르지 못하는 말 */
    private static final Set<String> COMMON = Set.of("개발자", "전문가", "디자이너", "관련", "과목", "수업", "분야");

    private static String norm(String s) {
        return s.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
