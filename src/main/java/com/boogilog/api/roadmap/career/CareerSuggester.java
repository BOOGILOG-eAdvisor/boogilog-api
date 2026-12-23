package com.boogilog.api.roadmap.career;

import com.boogilog.api.roadmap.career.dto.CareerSuggestionResponse.Suggestion;
import com.boogilog.api.roadmap.recommend.Josa;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 관심 키워드 → 진로 추천 (규칙 기반 순수 로직). 점수는 0~100.
 *
 * 키워드 하나가 진로 하나와 맞는 정도
 *   1.0 진로 이름에 키워드가 그대로 있음 / 0.8 비슷한 말(RelatedWords)이 있음 / 0.5 트랙 이름에만 있음
 * 키워드 점수 = 0.7 × 가장 잘 맞은 키워드 + 0.3 × 전체 키워드 평균
 *   평균만 쓰면 키워드를 많이 고를수록 점수가 떨어져서, 하나라도 잘 맞으면 높게 나오게 했다.
 * 적성검사 직업(선택)을 넣으면 키워드 70 : 적성검사 30 으로 합친다. 한쪽만 넣으면 그것만 본다.
 * 목표양성인력(1순위)은 그대로, 진출 분야(2순위)는 0.9 를 곱한다.
 */
public final class CareerSuggester {

    public static final int MAX_SUGGESTIONS = 10;

    static final double NAME_MATCH = 1.0;
    static final double RELATED_MATCH = 0.8;
    static final double TRACK_MATCH = 0.5;
    static final double BEST_WEIGHT = 0.7;
    static final double KEYWORD_WEIGHT = 0.7;
    static final double SECOND_PRIORITY_FACTOR = 0.9;
    /** 적성검사 직업과 이것만 같아서는 비슷한 진로로 보지 않는 낱말 */
    private static final Set<String> COMMON_WORDS = Set.of("개발자", "디자이너", "엔지니어", "전문가", "기획자", "관리자",
            "연구원", "사무원", "및", "등");

    private CareerSuggester() {
    }

    private record Scored(Suggestion suggestion, int priority) {
    }

    /** trackNames 에 없는 트랙의 진로는 보지 않는다 */
    public static List<Suggestion> suggest(List<TrackCareer> careers, Map<String, String> trackNames,
                                           List<String> keywords, List<String> topJobs) {
        // 같은 진로가 여러 트랙에 있으면 점수가 가장 높은 하나만
        Set<String> seen = new HashSet<>();
        return ranked(careers, trackNames, keywords, topJobs).stream().filter(s -> seen.add(compact(s.career())))
                .limit(MAX_SUGGESTIONS).toList();
    }

    /** 트랙마다 가장 잘 맞는 진로 하나씩, 점수순 */
    public static List<Suggestion> bestPerTrack(List<TrackCareer> careers, Map<String, String> trackNames,
                                                List<String> keywords, List<String> topJobs) {
        Set<String> seen = new HashSet<>();
        return ranked(careers, trackNames, keywords, topJobs).stream().filter(s -> seen.add(s.unitId())).toList();
    }

    private static List<Suggestion> ranked(List<TrackCareer> careers, Map<String, String> trackNames,
                                           List<String> keywords, List<String> topJobs) {
        List<String> words = clean(keywords);
        List<String> jobs = clean(topJobs);
        List<Scored> scored = new ArrayList<>();
        for (TrackCareer c : careers) {
            String trackName = trackNames.get(c.unitId());
            if (trackName != null && isJob(c)) {
                Scored s = score(c, trackName, words, jobs);
                if (s != null) {
                    scored.add(s);
                }
            }
        }
        scored.sort(Comparator.comparingInt((Scored s) -> s.suggestion().score()).reversed()
                .thenComparingInt(Scored::priority));
        return scored.stream().map(Scored::suggestion).toList();
    }

    /** 가이드북이 직업 대신 "…산업 분야", "…창업 인재"라고 적은 것은 진로로 추천하지 않는다 (목록에는 나옴) */
    private static boolean isJob(TrackCareer c) {
        return !c.career().endsWith("분야") && !c.career().endsWith("인재");
    }

    private static Scored score(TrackCareer c, String trackName, List<String> words, List<String> jobs) {
        double best = 0;
        double sum = 0;
        List<String> careerWords = new ArrayList<>();
        List<String> trackWords = new ArrayList<>();
        for (String word : words) {
            String key = compact(word);
            double match = 0;
            if (contains(c.career(), key)) {
                match = NAME_MATCH;
            } else if (RelatedWords.of(key).stream().anyMatch(r -> contains(c.career(), compact(r)))) {
                match = RELATED_MATCH;
            } else if (contains(trackName, key)) {
                match = TRACK_MATCH;
            }
            if (match > TRACK_MATCH) {
                careerWords.add(word);
            } else if (match > 0) {
                trackWords.add(word);
            }
            best = Math.max(best, match);
            sum += match;
        }
        double keywordScore = words.isEmpty() ? 0 : BEST_WEIGHT * best + (1 - BEST_WEIGHT) * sum / words.size();

        double jobScore = 0;
        String matchedJob = null;
        for (String job : jobs) {
            double s = similarity(job, c.career());
            if (s > jobScore) {
                jobScore = s;
                matchedJob = job;
            }
        }
        double total = jobs.isEmpty() ? keywordScore
                : words.isEmpty() ? jobScore : KEYWORD_WEIGHT * keywordScore + (1 - KEYWORD_WEIGHT) * jobScore;
        if (c.priority() != TrackCareer.TARGET_JOB) {
            total *= SECOND_PRIORITY_FACTOR;
        }
        int score = (int) Math.round(100 * total);
        return score == 0 ? null : new Scored(new Suggestion(c.career(), c.unitId(), trackName, score,
                reason(c, trackName, careerWords, trackWords, matchedJob)), c.priority());
    }

    /** 적성검사 직업과 진로 이름이 얼마나 비슷한지 (0~1). 띄어쓰기만 다르면 1, 아니면 뜻 있는 낱말이 겹치는 비율 */
    private static double similarity(String job, String career) {
        if (compact(job).equals(compact(career))) {
            return 1;
        }
        List<String> words = new ArrayList<>();
        for (String word : job.toLowerCase(Locale.ROOT).split("[\\s·,/&()]+")) {
            if (!word.isEmpty() && !COMMON_WORDS.contains(word)) {
                words.add(word);
            }
        }
        return words.isEmpty() ? 0 : (double) words.stream().filter(w -> contains(career, w)).count() / words.size();
    }

    /** 화면에 그대로 띄울 추천 이유. 예: "키워드 웹·서버와 웹공학트랙 목표양성인력 일치" */
    private static String reason(TrackCareer c, String trackName, List<String> careerWords, List<String> trackWords,
                                 String matchedJob) {
        List<String> parts = new ArrayList<>();
        if (!careerWords.isEmpty()) {
            parts.add("키워드 " + Josa.attach(String.join("·", careerWords), "과 ", "와 ") + trackName
                    + (c.priority() == TrackCareer.TARGET_JOB ? " 목표양성인력" : " 진출 분야") + " 일치");
        } else if (!trackWords.isEmpty()) {
            parts.add("키워드 " + Josa.attach(String.join("·", trackWords), "과 ", "와 ") + trackName + " 일치");
        }
        if (matchedJob != null) {
            parts.add("적성검사 추천 직업 " + Josa.attach(matchedJob, "과", "와") + " 비슷한 " + trackName + " 진로");
        }
        return String.join(", ", parts);
    }

    /**
     * 띄어쓰기는 무시하고 찾는다. 다만 다른 말 속에 우연히 들어 있는 것은 뺀다.
     * - 영어는 낱말 단위로만: "MD"가 "VMD"에 걸리지 않게
     * - 한 글자는 낱말 첫머리만: "책"이 "정책"에, "법"이 "비법"에 걸리지 않게
     */
    private static boolean contains(String text, String key) {
        if (key.length() == 1) {
            return Pattern.compile("(?<![가-힣a-z])" + Pattern.quote(key)).matcher(text.toLowerCase(Locale.ROOT)).find();
        }
        String regex = (isLatin(key.charAt(0)) ? "(?<![a-z])" : "") + Pattern.quote(key)
                + (isLatin(key.charAt(key.length() - 1)) ? "(?![a-z])" : "");
        return Pattern.compile(regex).matcher(compact(text)).find();
    }

    private static boolean isLatin(char c) {
        return c >= 'a' && c <= 'z';
    }

    private static List<String> clean(List<String> values) {
        Set<String> result = new LinkedHashSet<>();
        if (values != null) {
            values.stream().filter(v -> v != null && !v.isBlank()).forEach(v -> result.add(v.trim()));
        }
        return new ArrayList<>(result);
    }

    static String compact(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }
}
