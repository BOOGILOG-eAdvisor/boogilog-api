package com.boogilog.api.roadmap.recommend;

import com.boogilog.api.roadmap.completion.GradePoint;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Combination;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Item;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackRef;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 트랙 추천 점수 계산 (규칙 기반, DB 없이 테스트 가능). 점수는 모두 0~100.
 *
 * [성적 기반 = 잘하는 트랙]
 *   그 트랙 교육과정에 있는 과목 중 성적이 있는 과목만 본다.
 *   점수 = 80 × (가중 평균 평점 / 4.5) + 20 × min(1, 관련 과목 학점 / 12)
 *   - 가중치: 과목 학점 × (그 트랙의 전기·전필이면 1.5, 전선이면 1)
 *   - 뒤의 20점은 "관련 과목을 얼마나 많이 들었나" (12학점 = 4과목이면 만점)
 *   관련 과목이 하나도 없는 트랙은 목록에서 뺀다.
 *
 * [진로 기반 = 되고 싶은 트랙]
 *   입력한 항목만 가지고 비율을 낸다 (빈 항목은 계산에서 빠짐).
 *   - 희망 진로(careerCategory) 40점: "게임·그래픽"을 낱말로 나눠 트랙 진로·키워드와 맞는 비율
 *   - 외부 검사 추천 직업(topJobs) 30점: 트랙과 맞는 직업 비율
 *   - 관심사(interests) 30점: 트랙 키워드나 교육과정 과목명에 들어 있는 관심사 비율
 *   점수 = 100 × (받은 점수 합 / 입력한 항목 배점 합). 0점 트랙은 뺀다.
 *
 * [조합]
 *   잘하는 1등과 되고 싶은 1등이 다르면 "되고 싶은 트랙 = 1트랙, 잘하는 트랙 = 2트랙" 조합을 제안.
 *   성적 공동 1등 안에 되고 싶은 1등이 있으면 같은 것으로 본다. 같으면 그 트랙을 1트랙으로, 두 점수 평균이 가장 높은 다른 트랙을 2트랙으로 제안.
 */
public final class TrackScorer {

    static final double CAREER_WEIGHT = 40;
    static final double JOB_WEIGHT = 30;
    static final double INTEREST_WEIGHT = 30;
    static final double COVERAGE_FULL_CREDITS = 12;
    public static final int MAX_ITEMS = 3;

    private TrackScorer() {
    }

    public record GradedCourse(String courseCode, String name, String grade, double credits) {
    }

    // ───────────────────────── 성적 기반 ─────────────────────────

    public static List<Item> byGrades(List<GradedCourse> graded, List<TrackCurriculum> tracks) {
        List<Item> items = new ArrayList<>();
        for (TrackCurriculum t : tracks) {
            double weightedPoints = 0;
            double weights = 0;
            double credits = 0;
            int count = 0;
            GradedCourse best = null;
            double bestPoint = -1;
            for (GradedCourse g : graded) {
                Optional<Double> gp = GradePoint.of(g.grade());
                if (gp.isEmpty() || !t.contains(g.courseCode())) {
                    continue;
                }
                boolean core = !"전선".equals(t.categoryOf(g.courseCode()));
                double w = g.credits() * (core ? 1.5 : 1.0);
                weightedPoints += w * gp.get();
                weights += w;
                credits += g.credits();
                count++;
                double rank = gp.get() + (core ? 0.01 : 0);
                if (rank > bestPoint) {
                    bestPoint = rank;
                    best = g;
                }
            }
            if (count == 0) {
                continue;
            }
            double avg = weightedPoints / weights;
            int score = (int) Math.round(80 * avg / GradePoint.MAX
                    + 20 * Math.min(1, credits / COVERAGE_FULL_CREDITS));
            String reason = count == 1
                    ? best.name() + " " + best.grade()
                    : best.name() + " " + best.grade() + " 등 관련 과목 " + count + "개 평균 " + GradePoint.letterOf(avg);
            items.add(new Item(t.unitId(), t.name(), score, reason));
        }
        return top(items);
    }

    // ───────────────────────── 진로 기반 ─────────────────────────

    public static List<Item> byCareer(String careerCategory, List<String> interests, List<String> topJobs,
                                      List<TrackCurriculum> tracks, Map<String, TrackProfile> profiles) {
        List<String> careerTokens = tokens(careerCategory);
        List<String> interestList = clean(interests);
        List<String> jobList = clean(topJobs);
        double possible = (careerTokens.isEmpty() ? 0 : CAREER_WEIGHT)
                + (jobList.isEmpty() ? 0 : JOB_WEIGHT)
                + (interestList.isEmpty() ? 0 : INTEREST_WEIGHT);
        if (possible == 0) {
            return List.of();
        }
        List<Item> items = new ArrayList<>();
        for (TrackCurriculum t : tracks) {
            TrackProfile p = profiles.get(t.unitId());
            List<String> words = wordsOf(p);
            List<String> careerHits = careerTokens.stream().filter(tok -> matchesAny(tok, words)).toList();
            List<String> jobHits = jobList.stream().filter(job -> jobMatches(job, p)).toList();
            List<String> interestHits = new ArrayList<>();
            String courseHit = null;
            String interestOfCourse = null;
            for (String interest : interestList) {
                String course = courseMatching(interest, t);
                if (course != null && courseHit == null) {
                    courseHit = course;
                    interestOfCourse = interest;
                }
                if (course != null || tokens(interest).stream().anyMatch(tok -> matchesAny(tok, words))) {
                    interestHits.add(interest);
                }
            }
            double got = ratio(careerHits.size(), careerTokens.size()) * CAREER_WEIGHT
                    + ratio(jobHits.size(), jobList.size()) * JOB_WEIGHT
                    + ratio(interestHits.size(), interestList.size()) * INTEREST_WEIGHT;
            int score = (int) Math.round(100 * got / possible);
            if (score == 0) {
                continue;
            }
            List<String> reasons = new ArrayList<>();
            if (courseHit != null) {
                List<String> shown = new ArrayList<>(interestHits);
                shown.remove(interestOfCourse);
                shown.add(0, interestOfCourse);
                reasons.add("관심사 " + Josa.attach(String.join("·", shown.subList(0, Math.min(2, shown.size()))), "과", "와")
                        + " 교육과정(" + courseHit + ") 일치");
            }
            if (!careerHits.isEmpty()) {
                reasons.add("희망 진로 " + Josa.attach(careerCategory.trim(), "과", "와") + " 맞는 트랙");
            }
            if (!jobHits.isEmpty()) {
                reasons.add("검사 추천 직업 " + Josa.attach(jobHits.get(0), "과", "와") + " 연결");
            }
            if (courseHit == null && !interestHits.isEmpty()) {
                reasons.add("관심사 " + Josa.attach(String.join("·", interestHits.subList(0, Math.min(2, interestHits.size()))), "과", "와")
                        + " 트랙 분야 일치");
            }
            items.add(new Item(t.unitId(), t.name(), score, String.join(", ", reasons.subList(0, Math.min(2, reasons.size())))));
        }
        return top(items);
    }

    // ───────────────────────── 조합 ─────────────────────────

    public static Combination combine(List<Item> byGrades, List<Item> byCareer) {
        Item g = byGrades.isEmpty() ? null : byGrades.get(0);
        Item c = byCareer.isEmpty() ? null : byCareer.get(0);
        if (g == null && c == null) {
            return new Combination("NONE", null, null, "성적이나 희망 진로·관심사를 입력하면 트랙을 추천해 드릴게요");
        }
        if (g == null) {
            TrackRef second = byCareer.size() > 1 ? ref(byCareer.get(1)) : null;
            return new Combination("CAREER_ONLY", ref(c), second,
                    "아직 성적이 없어서 희망 진로·관심사로만 추천했어요");
        }
        if (c == null) {
            TrackRef second = byGrades.size() > 1 ? ref(byGrades.get(1)) : null;
            return new Combination("GRADES_ONLY", ref(g), second,
                    "희망 진로를 입력하면 '되고 싶은 트랙'도 같이 볼 수 있어요");
        }
        // 여러 트랙이 성적 공동 1등이면(예: 컴퓨터공학부 공통 과목만 들었을 때) 되고 싶은 트랙을 1등으로 본다
        g = byGrades.stream().filter(i -> i.score() == byGrades.get(0).score() && i.unitId().equals(c.unitId()))
                .findFirst().orElse(g);
        if (g.unitId().equals(c.unitId())) {
            TrackRef second = bestOther(byGrades, byCareer, g.unitId());
            String msg = "잘하는 트랙과 되고 싶은 트랙이 모두 " + Josa.attach(g.name(), "이에요", "예요");
            if (second != null) {
                msg += ". 2트랙은 " + Josa.attach(second.name(), "을", "를") + " 추천해요";
            }
            return new Combination("SAME", ref(g), second, msg);
        }
        return new Combination("COMBINE", ref(c), ref(g),
                "되고 싶은 " + Josa.attach(c.name(), "을", "를") + " 1트랙, 잘하는 "
                        + Josa.attach(g.name(), "을", "를") + " 2트랙으로 조합해 보세요");
    }

    /**
     * 1트랙은 입학 학과 우선 (이슈 #2). 제안한 1트랙이 입학 학과(학부) 트랙이 아니면,
     * 2트랙이 입학 학과 트랙일 때는 둘을 바꾸고, 아니면 bestHome 을 1트랙으로 넣고 원래 1트랙을 2트랙으로 민다.
     */
    public static Combination homeFirst(Combination c, Set<String> homeIds, TrackRef bestHome) {
        if (c.track1() == null || bestHome == null || homeIds.contains(c.track1().unitId())) {
            return c;
        }
        TrackRef first = c.track2() != null && homeIds.contains(c.track2().unitId()) ? c.track2() : bestHome;
        return new Combination(c.type(), first, c.track1(), "1트랙은 입학한 학과를 먼저 추천해요. "
                + Josa.attach(first.name(), "을", "를") + " 1트랙, " + Josa.attach(c.track1().name(), "을", "를")
                + " 2트랙으로 조합해 보세요");
    }

    private static TrackRef bestOther(List<Item> byGrades, List<Item> byCareer, String exclude) {
        Map<String, Double> sum = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        for (Item i : byGrades) {
            sum.merge(i.unitId(), i.score() / 2.0, Double::sum);
            names.put(i.unitId(), i.name());
        }
        for (Item i : byCareer) {
            sum.merge(i.unitId(), i.score() / 2.0, Double::sum);
            names.put(i.unitId(), i.name());
        }
        return sum.entrySet().stream()
                .filter(e -> !e.getKey().equals(exclude))
                .max(Map.Entry.<String, Double>comparingByValue().thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                .map(e -> new TrackRef(e.getKey(), names.get(e.getKey())))
                .orElse(null);
    }

    // ───────────────────────── 글자 맞추기 ─────────────────────────

    /** "게임·그래픽", "그림 그리기" → 두 글자 이상 낱말들 */
    static List<String> tokens(String text) {
        if (text == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String t : text.split("[·・,/\\s]+")) {
            String n = norm(t);
            if (!n.isEmpty()) {
                result.add(n);
            }
        }
        return result;
    }

    /**
     * 낱말이 키워드와 같거나, 두 글자 이상 키워드를 품고 있으면 일치.
     * 예: "프론트엔드" ⊃ "프론트" 일치 / "웹툰" 은 한 글자 키워드 "웹"과 불일치 / "데이터" 는 "데이터베이스"와 불일치
     */
    static boolean matchesAny(String token, List<String> words) {
        for (String w : words) {
            String k = norm(w);
            if (token.equals(k) || (k.length() >= 2 && token.contains(k))) {
                return true;
            }
        }
        return false;
    }

    private static boolean jobMatches(String job, TrackProfile p) {
        if (p == null) {
            return false;
        }
        String j = norm(job);
        if (p.careers().stream().map(TrackScorer::norm).anyMatch(c -> c.contains(j) || j.contains(c))) {
            return true;
        }
        return p.keywords().stream().map(TrackScorer::norm).anyMatch(k -> k.length() >= 2 && j.contains(k));
    }

    /** 관심 분야 하나가 트랙 키워드·진로나 교육과정 과목명과 맞는지 */
    static boolean interestMatches(String interest, TrackCurriculum t, TrackProfile p) {
        return courseMatching(interest, t) != null
                || tokens(interest).stream().anyMatch(tok -> matchesAny(tok, wordsOf(p)));
    }

    /** 희망 진로 낱말 중 트랙 키워드·진로와 맞는 개수 */
    static long careerHits(String career, TrackProfile p) {
        return tokens(career).stream().filter(tok -> matchesAny(tok, wordsOf(p))).count();
    }

    private static List<String> wordsOf(TrackProfile p) {
        List<String> words = new ArrayList<>();
        if (p != null) {
            words.addAll(p.keywords());
            words.addAll(p.careers());
        }
        return words;
    }

    private static String courseMatching(String interest, TrackCurriculum t) {
        for (String tok : tokens(interest)) {
            if (tok.length() < 2) {
                continue;
            }
            for (var c : t.byCode().values()) {
                // 캡스톤디자인은 거의 모든 트랙에 있어서 관심 분야 "디자인"과 맞는 것으로 보지 않는다
                if (norm(c.getReportedCourseName()).replace("캡스톤디자인", "").contains(tok)) {
                    return c.getReportedCourseName();
                }
            }
        }
        return null;
    }

    private static String norm(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    static List<String> clean(List<String> list) {
        return list == null ? List.of()
                : list.stream().filter(Objects::nonNull).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    static double ratio(int hit, int total) {
        return total == 0 ? 0 : (double) hit / total;
    }

    private static List<Item> top(List<Item> items) {
        return items.stream()
                .sorted(Comparator.comparingInt(Item::score).reversed().thenComparing(Item::unitId))
                .limit(MAX_ITEMS)
                .toList();
    }

    private static TrackRef ref(Item i) {
        return new TrackRef(i.unitId(), i.name());
    }
}
