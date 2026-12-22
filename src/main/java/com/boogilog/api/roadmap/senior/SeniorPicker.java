package com.boogilog.api.roadmap.senior;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 선배 고르기 (순수 로직). 후보는 이미 나와 같은 트랙인 선배들이고, 그중 진로가 비슷한 순으로 3명.
 *
 * 진로 점수
 * - 내 희망 진로의 낱말이 선배의 희망 진로·졸업 후 계획에 있으면 3점. "개발자"처럼 여러 직업에 붙는 낱말은 1점
 * - 내 관심사의 낱말이 선배의 관심사·희망 진로·졸업 후 계획에 있으면 1점
 * 점수가 같으면 겹치는 트랙이 많은 순 → 좋아요 → 방문 순. 진로가 맞는 선배가 모자라면 같은 트랙 선배로 채운다.
 */
public final class SeniorPicker {

    public static final int COUNT = 3;
    private static final int CAREER_POINT = 3;
    /** 이것만 같아서는 진로가 비슷하다고 보기 어려운 낱말 */
    private static final Set<String> COMMON_WORDS = Set.of("개발자", "디자이너", "엔지니어", "전문가", "기획자", "기획",
            "개발", "디자인", "취업", "회사", "기업", "분야");

    private SeniorPicker() {
    }

    /** career = 희망 진로 + 졸업 후 계획 */
    public record Candidate(Long userId, int sharedTracks, String career, String interests, long likes, long visits) {
    }

    /** matchedWords = 나와 겹친 진로·관심사 낱말. 비어 있으면 트랙만 같은 선배 */
    public record Pick(Long userId, int score, List<String> matchedWords) {
    }

    public static List<Pick> pick(List<Candidate> candidates, String myCareer, String myInterests) {
        Set<String> careerWords = words(myCareer);
        Set<String> interestWords = words(myInterests);
        interestWords.removeAll(careerWords);
        record Scored(Candidate candidate, Pick pick) {
        }
        return candidates.stream().map(c -> new Scored(c, score(c, careerWords, interestWords)))
                .sorted(Comparator.comparingInt((Scored s) -> s.pick().score())
                        .thenComparingInt(s -> s.candidate().sharedTracks())
                        .thenComparingLong(s -> s.candidate().likes())
                        .thenComparingLong(s -> s.candidate().visits()).reversed()
                        .thenComparing(s -> s.candidate().userId()))
                .limit(COUNT).map(Scored::pick).toList();
    }

    private static Pick score(Candidate c, Set<String> careerWords, Set<String> interestWords) {
        String career = lower(c.career());
        String all = career + " " + lower(c.interests());
        int score = 0;
        List<String> matched = new ArrayList<>();
        for (String word : careerWords) {
            if (career.contains(word)) {
                score += COMMON_WORDS.contains(word) ? 1 : CAREER_POINT;
                matched.add(word);
            }
        }
        for (String word : interestWords) {
            if (all.contains(word) && !COMMON_WORDS.contains(word)) {
                score++;
                matched.add(word);
            }
        }
        return new Pick(c.userId(), score, matched);
    }

    /** 두 글자 이상 낱말만. 한 글자는 다른 말 속에 우연히 들어 있기 쉽다 */
    private static Set<String> words(String text) {
        Set<String> result = new LinkedHashSet<>();
        for (String word : lower(text).split("[\\s·,/&()]+")) {
            if (word.length() >= 2) {
                result.add(word);
            }
        }
        return result;
    }

    private static String lower(String text) {
        return text == null ? "" : text.toLowerCase();
    }
}
