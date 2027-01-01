package com.boogilog.api.roadmap.recommend;

import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Combo;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackScore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 1·2트랙 조합 추천 점수 (이슈 #35, 규칙 기반, DB 없이 테스트 가능). 점수는 0~100.
 *
 * [트랙 하나]
 *   - 관심 분야 30점: 고른 관심 분야 중 트랙과 맞는 비율 (트랙 키워드·진로·교육과정 과목명)
 *   - 흥미유형 20점: 고용24 흥미유형(최대 2개) 중 트랙 유형과 같은 비율
 *   - 같은 진로 선배 30점: 희망 진로가 같은 선배 중 그 트랙을 고른 비율
 *   - 들은 과목 20점: 그 트랙 과목을 하나라도 통과했으면 만점
 *   입력하지 않은 항목은 모든 트랙이 똑같이 0점이라 순위는 바뀌지 않는다.
 *
 * [조합] 점수 = 두 트랙 점수의 평균. 동점이면 들은 과목이 많은 순 → 두 트랙이 같은 학부인 순.
 *   그래도 같으면 희망 진로 낱말이 트랙 진로와 맞는 쪽을 앞에 둔다.
 *   맞는 것이 하나도 없는(0점) 트랙은 2트랙으로 추천하지 않는다. 2트랙으로 추천할 트랙이 없으면 1트랙만 준다.
 *
 * [1트랙] 입학 학과(학부) 트랙이 후보에 있으면 1트랙은 반드시 그중에서 고른다. 다른 학부 트랙은 2트랙으로만 나온다.
 */
public final class ComboScorer {

    static final double INTEREST_WEIGHT = 30;
    static final double HOLLAND_WEIGHT = 20;
    static final double SENIOR_WEIGHT = 30;
    static final double COURSE_WEIGHT = 20;
    static final int MAX_COMBOS = 3;

    private ComboScorer() {
    }

    /** seniorShares = 트랙 id → 같은 진로 선배 중 그 트랙을 고른 비율(0~1), passedCourses = 통과한 과목코드 */
    public record Input(String career, List<String> interests, String hollandCode, Map<String, Double> seniorShares,
                        Set<String> passedCourses) {
    }

    /** 결과 순서는 희망 진로와 맞는 트랙 먼저. 점수가 모두 같을 때 이 순서를 쓴다 */
    public static List<TrackScore> score(Input in, List<TrackCurriculum> tracks, Map<String, TrackProfile> profiles,
                                         Map<String, String> departments) {
        List<String> interests = TrackScorer.clean(in.interests()).stream().distinct().toList();
        List<String> types = HollandTypes.parse(in.hollandCode());
        List<TrackScore> result = new ArrayList<>();
        List<TrackCurriculum> ordered = tracks.stream().sorted(Comparator.comparingLong((TrackCurriculum t) ->
                -TrackScorer.careerHits(in.career(), profiles.get(t.unitId())))).toList();
        for (TrackCurriculum t : ordered) {
            List<String> interestHits = interests.stream()
                    .filter(i -> TrackScorer.interestMatches(i, t, profiles.get(t.unitId()))).toList();
            List<String> trackTypes = HollandTypes.ofTrack(t.unitId());
            List<String> typeHits = types.stream().filter(trackTypes::contains).toList();
            double share = in.seniorShares().getOrDefault(t.unitId(), 0.0);
            List<String> courses = t.byCode().entrySet().stream().filter(e -> in.passedCourses().contains(e.getKey()))
                    .map(e -> e.getValue().getReportedCourseName()).distinct().toList();
            double total = TrackScorer.ratio(interestHits.size(), interests.size()) * INTEREST_WEIGHT
                    + TrackScorer.ratio(typeHits.size(), types.size()) * HOLLAND_WEIGHT
                    + share * SENIOR_WEIGHT
                    + (courses.isEmpty() ? 0 : COURSE_WEIGHT);
            result.add(new TrackScore(t.unitId(), t.name(), departments.get(t.unitId()), (int) Math.round(total),
                    interestHits, typeHits, (int) Math.round(share * 100), courses));
        }
        return result;
    }

    /** homeIds = 입학 학과(학부) 트랙. 비어 있으면(상상력인재학부 등) 1트랙도 자유롭게 고른다 */
    public static List<Combo> combos(List<TrackScore> scores, Set<String> homeIds, String admissionUnitId) {
        Comparator<TrackScore> better = better(admissionUnitId);
        boolean hasHome = scores.stream().anyMatch(s -> homeIds.contains(s.unitId()));
        List<Combo> result = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) {
            for (int j = i + 1; j < scores.size(); j++) {
                TrackScore a = scores.get(i);
                TrackScore b = scores.get(j);
                boolean aHome = homeIds.contains(a.unitId());
                boolean bHome = homeIds.contains(b.unitId());
                if (hasHome && !aHome && !bHome) {
                    continue;
                }
                boolean aFirst = aHome == bHome ? better.compare(a, b) <= 0 : aHome;
                TrackScore first = aFirst ? a : b;
                TrackScore second = aFirst ? b : a;
                if (second.score() == 0) {
                    continue;
                }
                result.add(new Combo((int) Math.round((a.score() + b.score()) / 2.0), first, second,
                        reason(List.of(first, second))));
            }
        }
        if (result.isEmpty()) {
            return scores.stream().filter(s -> !hasHome || homeIds.contains(s.unitId())).min(better)
                    .filter(s -> s.score() > 0)
                    .map(s -> List.of(new Combo(s.score(), s, null, reason(List.of(s))))).orElse(List.of());
        }
        return result.stream()
                .sorted(Comparator.comparingInt((Combo c) -> -c.score())
                        .thenComparingInt(c -> -union(tracksOf(c), TrackScore::matchedCourses).size())
                        .thenComparingInt(c -> sameDepartment(c) ? 0 : 1)
                        .thenComparing(Combo::track1, better)
                        .thenComparing(Combo::track2, better))
                .limit(MAX_COMBOS).toList();
    }

    /** 점수 → 들은 과목 많은 순 → 입학한 바로 그 트랙. 다 같으면 0 이라 원래 순서가 유지된다 */
    static Comparator<TrackScore> better(String admissionUnitId) {
        return Comparator.comparingInt((TrackScore s) -> -s.score())
                .thenComparingInt(s -> -s.matchedCourses().size())
                .thenComparingInt(s -> s.unitId().equals(admissionUnitId) ? 0 : 1);
    }

    private static boolean sameDepartment(Combo c) {
        return c.track1().department() != null
                && c.track1().department().equals(c.track2().department());
    }

    /** 화면에 그대로 띄울 추천 근거 한 줄 */
    private static String reason(List<TrackScore> tracks) {
        List<String> parts = new ArrayList<>();
        Set<String> interests = union(tracks, TrackScore::matchedInterests);
        if (!interests.isEmpty()) {
            parts.add("관심 분야 " + String.join("·", interests) + " 일치");
        }
        Set<String> types = union(tracks, TrackScore::matchedHolland);
        if (!types.isEmpty()) {
            parts.add("흥미유형 " + String.join("·", types) + " 일치");
        }
        if (tracks.stream().anyMatch(t -> t.seniorRate() > 0)) {
            parts.add("진로가 같거나 비슷한 선배가 고른 트랙");
        }
        List<String> courses = List.copyOf(union(tracks, TrackScore::matchedCourses));
        if (!courses.isEmpty()) {
            parts.add("들은 과목 " + courses.get(0) + (courses.size() > 1 ? " 등 " + courses.size() + "개" : "") + " 연결");
        }
        return String.join(", ", parts);
    }

    private static List<TrackScore> tracksOf(Combo c) {
        return List.of(c.track1(), c.track2());
    }

    private static Set<String> union(List<TrackScore> tracks, Function<TrackScore, Collection<String>> values) {
        Set<String> result = new LinkedHashSet<>();
        tracks.forEach(t -> result.addAll(values.apply(t)));
        return result;
    }
}
