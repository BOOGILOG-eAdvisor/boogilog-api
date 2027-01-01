package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.completion.GradePoint;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
 *    이렇게 나눈 뒤, 겹치는 과목을 다른 트랙으로 옮겨서 남은 학점이 줄면 옮긴다.
 *    한 과목은 한 트랙에만 들어간다 (두 번 세지 않음).
 * 4. 이수구분은 학생이 들은 당시 값이 아니라 그 트랙 교육과정 기준이다 (웹프로그래밍: 웹공학 전필, 빅데이터 전선).
 * 5. 전기·전필을 기준보다 많이 들으면 넘친 학점은 전선으로 인정한다 (팀 회의 결정. 학교 문서에서는 아직 못 찾음).
 *    인정하지 않는다고 확인되면 CORE_EXCESS_AS_ELECTIVE 규칙을 0 으로 넣으면 된다.
 * 6. 전필은 과목을 전부 듣는 것이 아니라 기준 학점(15)만 채우면 된다. 다 채우면 안 들은 전필은 알리지 않는다.
 * 7. 전공기초 과목이 같은 두 트랙(SharedFoundation)은 한 트랙의 전기 기준을 0 으로 본다.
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

        /** 그 이수구분의 남은 학점. 확인된 기준이 없으면 null */
        public Double remainingOf(String category) {
            return details.stream().filter(b -> b.category().equals(category)).findFirst()
                    .map(Bucket::remaining).orElse(null);
        }
    }

    public record MissingCourse(String courseCode, String name, String track, int recommendedYear,
                                int recommendedSemester) {
    }

    /** countedTrack: 전공 과목코드 → 학점을 센 트랙 id (두 트랙에 다 있는 과목도 한 트랙) */
    public record Result(double earnedCredits, double inProgressCredits, double generalCredits,
                         double majorCredits, double unassignedCredits, List<TrackProgress> tracks,
                         List<MissingCourse> missingRequiredCourses, List<String> missingCapstones, Double gpa, Double majorGpa,
                         Map<String, String> countedTrack) {
    }

    public static Result analyze(List<CourseCompletion> completions, List<TrackCurriculum> tracks,
                                 GraduationRuleSet rules, Map<String, Double> creditLookup) {
        List<CourseCompletion> latest = latestCompleted(completions);
        List<CourseCompletion> passed = passed(latest);

        double earned = sum(passed);
        double general = sum(passed.stream().filter(CourseCompletion::isGeneral).toList());

        Split split = split(passed, tracks, rules);
        // 전필이 남았는지는 듣는 중인 과목까지 들은 것으로 보고 정한다
        List<TrackProgress> afterThisTerm = split(passed(latestCompleted(GraduationGapChecker.assumeCompleted(
                completions, List.of(), creditLookup))), tracks, rules).tracks();

        double inProgress = completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS)
                .mapToDouble(c -> CourseCompletionService.creditsOf(c, creditLookup)).sum();

        return new Result(round(earned), round(inProgress), round(general), round(split.major()),
                round(split.unassigned()), split.tracks(), missingRequired(completions, tracks, afterThisTerm),
                Capstone.missing(tracks, takenCodes(completions), rules),
                gpa(latest), gpa(latest.stream().filter(c -> !c.isGeneral()).toList()), split.countedTrack());
    }

    private record Split(List<TrackProgress> tracks, double major, double unassigned,
                         Map<String, String> countedTrack) {
    }

    /** 통과한 전공 과목을 트랙에 나누기 */
    private static Split split(List<CourseCompletion> passed, List<TrackCurriculum> tracks, GraduationRuleSet rules) {
        List<Map<String, Double>> bucketEarned = new ArrayList<>();
        tracks.forEach(t -> bucketEarned.add(new LinkedHashMap<>()));
        double unassigned = 0;
        List<CourseCompletion> major = passed.stream().filter(c -> !c.isGeneral())
                .sorted(Comparator.comparingInt(c -> candidates(c, tracks).size() > 1 ? 1 : 0))
                .toList();
        List<Shared> shared = new ArrayList<>();
        Map<String, String> countedTrack = new HashMap<>();
        for (CourseCompletion c : major) {
            List<Integer> cand = candidates(c, tracks);
            if (cand.isEmpty()) {
                unassigned += c.credits();
                continue;
            }
            int chosen = cand.size() == 1 ? cand.get(0) : choose(c, cand, tracks, bucketEarned, rules);
            String category = tracks.get(chosen).categoryOf(c.getMatchCode());
            bucketEarned.get(chosen).merge(category, c.credits(), Double::sum);
            countedTrack.put(c.getMatchCode(), tracks.get(chosen).unitId());
            if (cand.size() > 1) {
                shared.add(new Shared(c, cand, chosen));
            }
        }
        List<TrackProgress> progress = improve(shared, tracks, bucketEarned, rules);
        shared.forEach(s -> countedTrack.put(s.course().getMatchCode(), tracks.get(s.track()).unitId()));
        return new Split(progress, progress.stream().mapToDouble(TrackProgress::earned).sum(), unassigned,
                countedTrack);
    }

    /** 두 트랙에 다 있는 과목과, 지금 넣어 둔 트랙 */
    private record Shared(CourseCompletion course, List<Integer> candidates, int track) {
    }

    /** 겹치는 과목을 다른 트랙으로 옮겼을 때 남은 학점 합계가 줄면 옮긴다. 더 줄지 않을 때까지 되풀이 */
    private static List<TrackProgress> improve(List<Shared> shared, List<TrackCurriculum> tracks,
                                               List<Map<String, Double>> bucketEarned, GraduationRuleSet rules) {
        List<TrackProgress> best = progress(tracks, bucketEarned, rules);
        boolean moved = true;
        while (moved && remainingSum(best) > 0) {
            moved = false;
            for (int k = 0; k < shared.size(); k++) {
                Shared s = shared.get(k);
                for (int to : s.candidates()) {
                    int from = shared.get(k).track();
                    if (to == from) {
                        continue;
                    }
                    move(s.course(), from, to, tracks, bucketEarned);
                    List<TrackProgress> next = progress(tracks, bucketEarned, rules);
                    if (remainingSum(next) < remainingSum(best)) {
                        best = next;
                        shared.set(k, new Shared(s.course(), s.candidates(), to));
                        moved = true;
                    } else {
                        move(s.course(), to, from, tracks, bucketEarned);
                    }
                }
            }
        }
        return best;
    }

    private static void move(CourseCompletion c, int from, int to, List<TrackCurriculum> tracks,
                             List<Map<String, Double>> bucketEarned) {
        bucketEarned.get(from).merge(tracks.get(from).categoryOf(c.getMatchCode()), -c.credits(), Double::sum);
        bucketEarned.get(to).merge(tracks.get(to).categoryOf(c.getMatchCode()), c.credits(), Double::sum);
    }

    private static double remainingSum(List<TrackProgress> progress) {
        return progress.stream().mapToDouble(p -> p.remaining() == null ? 0 : p.remaining()).sum();
    }

    private static List<TrackProgress> progress(List<TrackCurriculum> tracks, List<Map<String, Double>> bucketEarned,
                                                GraduationRuleSet rules) {
        List<TrackProgress> progress = new ArrayList<>();
        int exempt = SharedFoundation.exemptTrack(tracks, bucketEarned).orElse(-1);
        for (int i = 0; i < tracks.size(); i++) {
            progress.add(trackProgress(tracks.get(i), bucketEarned.get(i), rules, i == exempt));
        }
        return progress;
    }

    private static List<CourseCompletion> passed(List<CourseCompletion> latest) {
        return latest.stream().filter(c -> !isFail(c)).toList();
    }

    /** 과목별로 마지막 COMPLETED 기록 하나만 남긴다 */
    public static List<CourseCompletion> latestCompleted(List<CourseCompletion> completions) {
        Comparator<CourseCompletion> order = Comparator.comparing(CourseCompletion::getAcademicYear)
                .thenComparing(CourseCompletion::getSemester)
                .thenComparing(CourseCompletion::getAttemptNo);
        List<CourseCompletion> completed = completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.COMPLETED)
                .toList();

        List<CourseCompletion> latest = new ArrayList<>(completed.stream()
                .filter(c -> hasMatchCode(c.getMatchCode()))
                .collect(Collectors.groupingBy(CourseCompletion::getMatchCode, LinkedHashMap::new,
                        Collectors.maxBy(order)))
                .values().stream().flatMap(Optional::stream).toList());

        completed.stream()
                .filter(c -> !hasMatchCode(c.getMatchCode()))
                .forEach(latest::add);

        return latest;
    }

    private static boolean hasMatchCode(String code) {
        return code != null && !code.isBlank();
    }

    private static boolean isFail(CourseCompletion c) {
        return "F".equalsIgnoreCase(c.getGradeValue()) || "NP".equalsIgnoreCase(c.getGradeValue());
    }

    private static List<Integer> candidates(CourseCompletion c, List<TrackCurriculum> tracks) {
        if (!hasMatchCode(c.getMatchCode())) {
            return List.of();
        }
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

    /** 들었거나 듣는 중인 과목 */
    private static Set<String> takenCodes(List<CourseCompletion> completions) {
        Set<String> taken = new HashSet<>();
        completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS
                        || (c.getCompletionStatus() == CompletionStatus.COMPLETED && !isFail(c)))
                .map(CourseCompletion::getMatchCode).filter(CreditAnalyzer::hasMatchCode).forEach(taken::add);
        return taken;
    }

    /**
     * 전필 학점이 모자란 트랙에서 고를 수 있는, 아직 안 들은 전필 (수강 중인 과목은 빼고).
     * 전필은 전부가 아니라 기준 학점(15)만 채우면 되므로, 다 채운 트랙은 안 들은 전필이 있어도 비어 있다.
     */
    private static List<MissingCourse> missingRequired(List<CourseCompletion> completions,
                                                       List<TrackCurriculum> tracks,
                                                       List<TrackProgress> progress) {
        Set<String> taken = takenCodes(completions);
        List<MissingCourse> missing = new ArrayList<>();
        for (int i = 0; i < tracks.size(); i++) {
            TrackCurriculum t = tracks.get(i);
            Double remaining = progress.get(i).remainingOf("전필");
            if (remaining != null && remaining <= 0) {
                continue;
            }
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
