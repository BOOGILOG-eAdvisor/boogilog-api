package com.boogilog.api.roadmap.gened;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 학번별 교양 졸업요건 (resources/gened/rules.json 을 코드로 옮김).
 * 출처: https://www.hansung.ac.kr/hansung/6219/subview.do , 2026-1 학사 및 수강신청 안내 15~17쪽.
 * 학교 졸업사정을 대신하지 않는 시연용 기준이다.
 */
public final class GeneralEducationRules {

    private GeneralEducationRules() {
    }

    /** 교필 그룹: codes 중 하나 이상 이수하면 충족 */
    public record Group(String id, String label, List<String> codes, Map<String, Double> credits,
                        List<String> reviewCodes) {
        Group(String id, String label, Map<String, Double> credits) {
            this(id, label, List.copyOf(credits.keySet()), credits, List.of());
        }
    }

    /**
     * @param areasMin        선필교 최소 영역 수
     * @param distributionMin 선필교 최소 학점 (없으면 null)
     * @param requiredMin     교필 최소 학점 (범위로만 공개되면 null)
     * @param legacyBefore    이 연도 이전 이수한 구과목은 선필교 영역으로 인정 (없으면 null)
     */
    public record Rule(String id, String label, List<Group> groups, Double requiredMin, int areasMin,
                       Double distributionMin, double totalMin, Integer legacyBefore, String exception) {
    }

    private static final Group ENGLISH_RW = new Group("ENGLISH_RW", "영어커뮤니케이션 독해·작문",
            ordered("REQ0311", 2, "REQ0312", 2, "REQ0313", 2));
    private static final Group ENGLISH_LS = new Group("ENGLISH_LS", "영어커뮤니케이션 청취·회화",
            ordered("REQ0421", 2, "REQ0422", 2, "REQ0423", 2));

    static final Rule Y2019_2023 = new Rule("HSU_2019_2023", "19~23학번", List.of(
            new Group("EXPRESSION", "사고와 표현", List.of("GEN0925", "REQ0021", "REQ0022"),
                    ordered("GEN0925", 3, "REQ0021", 2, "REQ0022", 2), List.of("REQ0020", "REQ0023")),
            ENGLISH_RW, ENGLISH_LS,
            new Group("AI_SW", "AI와 SW 기초 또는 코딩 첫걸음", ordered("GEN0926", 3, "REQ0018", 2))),
            null, 3, null, 28, 2024, null);

    static final Rule Y2024 = new Rule("HSU_2024_ONWARD", "24학번 이후", List.of(
            new Group("EXPRESSION", "사고와 표현", ordered("GEN0925", 3)),
            ENGLISH_RW, ENGLISH_LS,
            new Group("AI_SW", "AI와 SW 기초", ordered("GEN0926", 3)),
            new Group("IMAGINANS", "한성 이마기난스", ordered("GEN0924", 3))),
            13.0, 4, 15.0, 31, null, null);

    /** 2025 이후 상상력인재학부: 한성 이마기난스 대신 AI+X 전공탐색, 이마기난스는 일반교양 */
    static final String IMAGINATION_UNIT = "상상력인재학부";

    public static Rule select(Integer admissionYear, String admissionUnitName) {
        if (admissionYear == null || admissionYear < 2019) {
            return null;
        }
        if (admissionYear <= 2023) {
            return Y2019_2023;
        }
        if (admissionYear >= 2025 && admissionUnitName != null && admissionUnitName.contains(IMAGINATION_UNIT)) {
            List<Group> groups = new ArrayList<>();
            for (Group g : Y2024.groups()) {
                groups.add("IMAGINANS".equals(g.id())
                        ? new Group("MAJOR_EXPLORATION", "AI+X 전공탐색", ordered("GEN1041", 3)) : g);
            }
            return new Rule(Y2024.id(), Y2024.label() + " · 상상력인재학부", List.copyOf(groups), Y2024.requiredMin(),
                    Y2024.areasMin(), Y2024.distributionMin(), Y2024.totalMin(), null,
                    "상상력인재학부는 한성 이마기난스 대신 AI+X 전공탐색을 들어요 (이마기난스는 일반교양으로 인정)");
        }
        return Y2024;
    }

    private static Map<String, Double> ordered(Object... kv) {
        java.util.LinkedHashMap<String, Double> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        }
        return java.util.Collections.unmodifiableMap(m);
    }
}
