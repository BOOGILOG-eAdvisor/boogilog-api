package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.completion.GradePoint;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 이수 내역으로 학점을 계산하는 순수 로직 (DB 없이 테스트 가능).
 *
 * 규칙
 * 1. 같은 과목을 여러 번 들었으면 가장 마지막 이수만 센다 (재수강).
 * 2. F 는 학점에 안 들어가고 평점에는 0점으로 들어간다.
 * 3. 교양 과목은 교양 학점으로, 전공 과목은 그 과목이 들어 있는 트랙으로 나눈다.
 *    한 트랙에만 있는 과목을 먼저 나누고, 두 트랙에 다 있는 과목은 아래 순서로 고른 트랙에 넣는다.
 *      ① 그 트랙에서 전기·전필이고 그 구분이 아직 모자란 트랙 (필수 구분이 채우기 더 어려우니까)
 *      ② 그 트랙에서 전선이고 전선이 아직 모자란 트랙
 *      ③ 트랙 합계(39)가 더 많이 모자란 트랙 → 그래도 같으면 1트랙
 *    한 과목은 한 트랙에만 들어간다 (두 번 세지 않음).
 * 4. 이수구분은 학생이 들은 당시 값이 아니라 그 트랙 교육과정 기준이다 (웹프로그래밍: 웹공학 전필, 빅데이터 전선).
 * 5. 전기·전필을 기준보다 많이 들으면 넘친 학점은 전선으로 인정한다 (팀 회의 결정. 학교 문서에서는 아직 못 찾음).
 *    인정하지 않는다고 확인되면 CORE_EXCESS_AS_ELECTIVE 규칙을 0 으로 넣으면 된다.
 * 6. 전공기초 과목이 같은 두 트랙(SharedFoundation)은 한 트랙의 전기 기준을 0 으로 본다.
 *    트랙 소계 39 는 그대로라서 빠진 전기 학점만큼 전선 기준이 늘어난다 (3+15+21 → 0+15+24).
 */
public final class CreditAnalyzer {

    public static final List<String> TRACK_CATEGORIES = List.of("전기", "전필", "전선");

    private CreditAnalyzer() {
    }

    public record Bucket(String category, double earned, Double required, Double remaining) {
    }

    public record TrackProgress(String unitId, String name, double earned, Double required, Double remaining,
                                List<Bucket> details) {
    }

    public record MissingCourse(String courseCode, String name, String track, int recommendedYear,
                                int recommendedSemester) {
    }

    public record Result(double earnedCredits, double inProgressCredits, double generalCredits,
                         double majorCredits, double unassignedCredits, List<TrackProgress> tracks,
                         List<MissingCourse> missingRequiredCourses, Double gpa, Double majorGpa) {
    }

    public static Result analyze(List<CourseCompletion> completions, List<TrackCurriculum> tracks,
                                 GraduationRuleSet rules, Map<String, Double> creditLookup) {
        List<CourseCompletion> latest = latestCompleted(completions);
        List<CourseCompletion> passed = latest.stream().filter(c -> !isFail(c)).toList();

        double earned = sum(passed);
        double general = sum(passed.stream().filter(CourseCompletion::isGeneral).toList());

        // 전공 과목을 트랙에 나누기
        List<Map<String, Double>> bucketEarned = new ArrayList<>();
        tracks.forEach(t -> bucketEarned.add(new LinkedHashMap<>()));
        double unassigned = 0;
        List<CourseCompletion> major = passed.stream().filter(c -> !c.isGeneral())
                .sorted(Comparator.comparingInt(c -> candidates(c, tracks).size() > 1 ? 1 : 0))
                .toList();
        for (CourseCompletion c : major) {
            List<Integer> cand = candidates(c, tracks);
            if (cand.isEmpty()) {
                unassigned += c.credits();
                continue;
            }
            int chosen = cand.size() == 1 ? cand.get(0) : choose(c, cand, tracks, bucketEarned, rules);
            String category = tracks.get(chosen).categoryOf(c.getMatchCode());
            bucketEarned.get(chosen).merge(category, c.credits(), Double::sum);
        }

        List<TrackProgress> progress = new ArrayList<>();
        double majorEarned = 0;
        int exempt = SharedFoundation.exemptTrack(tracks, bucketEarned).orElse(-1);
        for (int i = 0; i < tracks.size(); i++) {
            TrackProgress p = trackProgress(tracks.get(i), bucketEarned.get(i), rules, i == exempt);
            majorEarned += p.earned();
            progress.add(p);
        }

        double inProgress = completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS)
                .mapToDouble(c -> CourseCompletionService.creditsOf(c, creditLookup)).sum();

        return new Result(round(earned), round(inProgress), round(general), round(majorEarned),
                round(unassigned), progress, missingRequired(completions, tracks),
                gpa(latest), gpa(latest.stream().filter(c -> !c.isGeneral()).toList()));
    }

    /** 과목별로 마지막 COMPLETED 기록 하나만 남긴다 */
    public static List<CourseCompletion> latestCompleted(List<CourseCompletion> completions) {
        Comparator<CourseCompletion> order = Comparator.comparing(CourseCompletion::getAcademicYear)
                .thenComparing(CourseCompletion::getSemester)
                .thenComparing(CourseCompletion::getAttemptNo);
        return completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.COMPLETED)
                .collect(Collectors.groupingBy(CourseCompletion::getMatchCode, LinkedHashMap::new,
                        Collectors.maxBy(order)))
                .values().stream().flatMap(Optional::stream).toList();
    }

    private static boolean isFail(CourseCompletion c) {
        return "F".equalsIgnoreCase(c.getGradeValue()) || "NP".equalsIgnoreCase(c.getGradeValue());
    }

    private static List<Integer> candidates(CourseCompletion c, List<TrackCurriculum> tracks) {
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < tracks.size(); i++) {
            if (tracks.get(i).contains(c.getMatchCode())) {
                result.add(i);
            }
        }
        return result;
    }

    /** 두 트랙에 다 있는 과목: 모자란 전기·전필 → 모자란 전선 → 트랙 합계가 더 모자란 트랙 → 1트랙 순 */
    private static int choose(CourseCompletion c, List<Integer> cand, List<TrackCurriculum> tracks,
                              List<Map<String, Double>> bucketEarned, GraduationRuleSet rules) {
        int best = cand.get(0);
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i : cand) {
            String category = tracks.get(i).categoryOf(c.getMatchCode());
            Map<String, Double> buckets = bucketEarned.get(i);
            double bucketGap = gap(rules.get(bucketKey(category)), buckets.getOrDefault(category, 0.0));
            double trackGap = gap(rules.get(TRACK_CREDITS),
                    buckets.values().stream().mapToDouble(Double::doubleValue).sum());
            boolean core = !"전선".equals(category);
            double score = (bucketGap > 0 ? (core ? 2000 : 1000) : 0) + trackGap;
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private static TrackProgress trackProgress(TrackCurriculum track, Map<String, Double> buckets,
                                               GraduationRuleSet rules, boolean foundationExempt) {
        double total = buckets.values().stream().mapToDouble(Double::doubleValue).sum();
        // 전기·전필 초과분은 전선으로 넘긴다 (인정하지 않는 규칙이면 안 넘김)
        boolean excessCounts = rules.coreExcessCountsAsElective();
        double overflow = 0;
        double bucketGaps = 0;
        List<Bucket> details = new ArrayList<>();
        for (String category : TRACK_CATEGORIES) {
            double got = buckets.getOrDefault(category, 0.0);
            Double required = requiredOf(category, rules, foundationExempt);
            double counted = "전선".equals(category) ? got + overflow : got;
            if (excessCounts && required != null && !"전선".equals(category) && got > required) {
                overflow += got - required;
            }
            double bucketGap = Math.max(0, gap(required, counted));
            bucketGaps += bucketGap;
            details.add(new Bucket(category, round(got), required, required == null ? null : round(bucketGap)));
        }
        Double required = rules.get(TRACK_CREDITS);
        // 합계 39를 채웠어도 전선 같은 구분이 모자라면 그만큼은 아직 남은 학점이다
        return new TrackProgress(track.unitId(), track.name(), round(total), required,
                required == null ? null : round(Math.max(required - total, bucketGaps)), details);
    }

    /** 이수구분별 기준 학점. 전기를 면제받는 트랙은 전기 0, 대신 그만큼 전선이 는다 */
    private static Double requiredOf(String category, GraduationRuleSet rules, boolean foundationExempt) {
        Double required = rules.get(bucketKey(category));
        Double foundation = rules.get(TRACK_FOUNDATION_CREDITS);
        if (!foundationExempt || required == null || foundation == null) {
            return required;
        }
        return switch (category) {
            case "전기" -> 0.0;
            case "전선" -> required + foundation;
            default -> required;
        };
    }

    /** 각 트랙 전필 중 아직 안 들은 과목 (수강 중인 과목은 빼고) */
    private static List<MissingCourse> missingRequired(List<CourseCompletion> completions,
                                                       List<TrackCurriculum> tracks) {
        Set<String> taken = new HashSet<>();
        completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS
                        || (c.getCompletionStatus() == CompletionStatus.COMPLETED && !isFail(c)))
                .forEach(c -> taken.add(c.getMatchCode()));
        List<MissingCourse> missing = new ArrayList<>();
        for (TrackCurriculum t : tracks) {
            for (CurriculumCourse cc : t.byCode().values()) {
                if ("전필".equals(cc.getCompletionCategory()) && !taken.contains(cc.getCourseCode())) {
                    missing.add(new MissingCourse(cc.getCourseCode(), cc.getReportedCourseName(), t.name(),
                            cc.getRecommendedYear(), cc.getRecommendedSemester()));
                }
            }
        }
        return missing;
    }

    private static Double gpa(List<CourseCompletion> courses) {
        double points = 0;
        double credits = 0;
        for (CourseCompletion c : courses) {
            Optional<Double> gp = GradePoint.of(c.getGradeValue());
            if (gp.isPresent() && c.getEarnedCredits() != null) {
                points += gp.get() * c.credits();
                credits += c.credits();
            }
        }
        return credits == 0 ? null : Math.round(points / credits * 100) / 100.0;
    }

    static String bucketKey(String category) {
        return switch (category) {
            case "전기" -> TRACK_FOUNDATION_CREDITS;
            case "전필" -> TRACK_REQUIRED_CREDITS;
            default -> TRACK_ELECTIVE_CREDITS;
        };
    }

    private static double gap(Double required, double earned) {
        return required == null ? 0 : required - earned;
    }

    private static double sum(List<CourseCompletion> list) {
        return list.stream().mapToDouble(CourseCompletion::credits).sum();
    }

    static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
