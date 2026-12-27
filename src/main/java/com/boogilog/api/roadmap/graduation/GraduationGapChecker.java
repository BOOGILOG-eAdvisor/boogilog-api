package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "이대로 다 들으면 졸업요건을 채우나?" 검사 (순수 로직).
 * 들은 과목 + 듣는 중 + 로드맵에 계획한 과목을 모두 들은 것으로 치고 CreditAnalyzer 로 계산한 뒤,
 * 모자란 것을 "웹공학트랙 전필 3학점 더 들어야 해요" 같은 문장으로 돌려준다.
 * 로드맵의 "교양 선택" 빈칸은 교양 학점으로, 다른 빈칸은 졸업학점에만 센다.
 */
public final class GraduationGapChecker {

    private GraduationGapChecker() {
    }

    /** area: TOTAL / GENERAL / MAJOR / TRACK / TRACK_BUCKET / CAPSTONE */
    public record Shortfall(String area, String target, double missing, String message) {
    }

    public static List<Shortfall> check(CreditAnalyzer.Result planned, double extraGeneral, double extraFree,
                                        GraduationRuleSet rules) {
        List<Shortfall> result = new ArrayList<>();
        double general = planned.generalCredits() + extraGeneral;
        double total = planned.earnedCredits() + extraGeneral + extraFree;

        Double totalRequired = rules.get(TOTAL_CREDITS);
        if (totalRequired != null && total < totalRequired) {
            double m = CreditAnalyzer.round(totalRequired - total);
            result.add(new Shortfall("TOTAL", null, m, "졸업학점 " + fmt(m) + "학점이 모자라요"));
        }
        Double generalRequired = rules.get(GENERAL_CREDITS);
        if (generalRequired != null && general < generalRequired) {
            double m = CreditAnalyzer.round(generalRequired - general);
            result.add(new Shortfall("GENERAL", "교양", m, "교양 " + fmt(m) + "학점 더 들어야 해요"));
        }
        for (CreditAnalyzer.TrackProgress t : planned.tracks()) {
            boolean bucketShort = false;
            for (CreditAnalyzer.Bucket b : t.details()) {
                if (b.remaining() != null && b.remaining() > 0) {
                    bucketShort = true;
                    result.add(new Shortfall("TRACK_BUCKET", t.name() + " " + b.category(), b.remaining(),
                            t.name() + " " + b.category() + " " + fmt(b.remaining()) + "학점 더 들어야 해요"));
                }
            }
            if (!bucketShort && t.remaining() != null && t.remaining() > 0) {
                result.add(new Shortfall("TRACK", t.name(), t.remaining(),
                        t.name() + " " + fmt(t.remaining()) + "학점 더 들어야 해요"));
            }
        }
        if (!planned.missingCapstones().isEmpty()) {
            List<String> names = planned.missingCapstones();
            result.add(new Shortfall("CAPSTONE", "캡스톤디자인", 0, "캡스톤디자인은 졸업 필수예요. '"
                    + String.join("', '", names) + (names.size() > 1 ? "' 중 하나를" : "' 과목을") + " 넣어 주세요"));
        }
        return result;
    }

    /** 로드맵에 계획한 과목. general = 교양 과목 (교양 학점으로 센다) */
    public record PlannedCourse(String courseCode, String title, double credits, boolean general) {

        public PlannedCourse(String courseCode, String title, double credits) {
            this(courseCode, title, credits, false);
        }
    }

    /**
     * 듣는 중인 과목과 계획한 과목을 "들은 것"으로 바꾼 이수 목록.
     * 이미 (통과해서) 들은 과목을 다시 계획한 건 두 번 세지 않는다.
     */
    public static List<CourseCompletion> assumeCompleted(List<CourseCompletion> completions,
                                                         List<PlannedCourse> planned,
                                                         Map<String, Double> creditLookup) {
        List<CourseCompletion> result = new ArrayList<>();
        Set<String> have = new HashSet<>();
        for (CourseCompletion c : completions) {
            if (c.getCompletionStatus() == CompletionStatus.IN_PROGRESS) {
                result.add(synthetic(c.getUserId(), c.getMatchCode(), c.getCourseNameSnapshot(),
                        c.getCompletionCategory(), CourseCompletionService.creditsOf(c, creditLookup),
                        c.getAcademicYear(), c.getSemester()));
                have.add(c.getMatchCode());
            } else {
                result.add(c);
                if (c.getCompletionStatus() == CompletionStatus.COMPLETED && !"F".equalsIgnoreCase(c.getGradeValue())
                        && !"NP".equalsIgnoreCase(c.getGradeValue())) {
                    have.add(c.getMatchCode());
                }
            }
        }
        for (PlannedCourse p : planned) {
            if (p.courseCode() != null && have.add(p.courseCode())) {
                // 계획 과목은 아직 연도·학기가 없으니 먼 미래(9999)로 둔다. 이수구분은 트랙 교육과정 기준으로 다시 정해짐
                result.add(synthetic(null, p.courseCode(), p.title(), p.general() ? "교양" : "전공", p.credits(), 9999, 1));
            }
        }
        return result;
    }

    private static CourseCompletion synthetic(Long userId, String code, String name, String category, double credits,
                                              int year, int semester) {
        return CourseCompletion.builder().userId(userId).courseCode(code).reportedCourseCode(code)
                .courseNameSnapshot(name).academicYear(year).semester(semester).completionCategory(category)
                .earnedCredits(BigDecimal.valueOf(credits)).completionStatus(CompletionStatus.COMPLETED)
                .attemptNo(99).createdAt(LocalDateTime.MIN).build();
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
