package com.boogilog.api.roadmap.recommend;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 고용24 직업선호도검사 흥미유형 (R 현실 · I 탐구 · A 예술 · S 사회 · E 진취 · C 관습).
 *
 * 트랙별 유형은 학교 자료에 없어서 팀이 정한 값이다.
 * - 웹공학·빅데이터·모바일소프트웨어·UX/UI디자인: v2 시안(트랙 추천 화면)에 있던 값
 * - 나머지: 트랙가이드북의 목표양성인력을 보고 직접 정한 값. 바꾸려면 아래 표만 고치면 된다
 */
public final class HollandTypes {

    private static final String CODES = "RIASEC";

    private static final Map<String, String> BY_TRACK = Map.ofEntries(
            Map.entry("T003", "SA"),  // 한국어교육
            Map.entry("T004", "AI"),  // 역사문화큐레이션
            Map.entry("T012", "AS"),  // 발레전공
            Map.entry("T015", "CI"),  // 기업·경제분석
            Map.entry("T016", "EC"),  // 경제금융투자
            Map.entry("T017", "CS"),  // 공공행정
            Map.entry("T018", "SE"),  // 법&정책
            Map.entry("T025", "AR"),  // 패션디자인
            Map.entry("T026", "AE"),  // 패션크리에이티브디렉션
            Map.entry("T027", "AR"),  // 영상·애니메이션디자인
            Map.entry("T030", "AR"),  // 게임그래픽디자인
            Map.entry("T031", "AE"),  // UX/UI디자인 (시안)
            Map.entry("T035", "RI"),  // 모바일소프트웨어 (시안)
            Map.entry("T036", "IC"),  // 빅데이터 (시안)
            Map.entry("T038", "IR"),  // 웹공학 (시안)
            Map.entry("T046", "AS"),  // 문학문화콘텐츠학과
            Map.entry("T047", "IR"),  // AI응용학과
            Map.entry("T048", "RC"),  // 융합보안학과
            Map.entry("T051", "ES"),  // 호텔외식경영학과
            Map.entry("T059", "AE")); // 영상엔터테인먼트학과

    private HollandTypes() {
    }

    /** "ir" → [I, R]. 모르는 글자와 겹치는 글자는 뺀다 */
    static List<String> parse(String code) {
        List<String> result = new ArrayList<>();
        if (code != null) {
            for (char c : code.toUpperCase(Locale.ROOT).toCharArray()) {
                if (CODES.indexOf(c) >= 0 && !result.contains(String.valueOf(c))) {
                    result.add(String.valueOf(c));
                }
            }
        }
        return result;
    }

    static List<String> ofTrack(String unitId) {
        return parse(BY_TRACK.get(unitId));
    }
}
