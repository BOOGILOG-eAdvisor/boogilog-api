package com.boogilog.api.roadmap.completion;

import java.util.Map;
import java.util.Optional;

/** 성적 글자 → 평점 (4.5 만점). P/NP 등 평점이 없는 성적은 빈 값. */
public final class GradePoint {

    public static final double MAX = 4.5;

    private static final Map<String, Double> POINTS = Map.ofEntries(
            Map.entry("A+", 4.5), Map.entry("A0", 4.0), Map.entry("A", 4.0),
            Map.entry("B+", 3.5), Map.entry("B0", 3.0), Map.entry("B", 3.0),
            Map.entry("C+", 2.5), Map.entry("C0", 2.0), Map.entry("C", 2.0),
            Map.entry("D+", 1.5), Map.entry("D0", 1.0), Map.entry("D", 1.0),
            Map.entry("F", 0.0));

    private GradePoint() {
    }

    public static Optional<Double> of(String grade) {
        return grade == null ? Optional.empty() : Optional.ofNullable(POINTS.get(grade.trim().toUpperCase()));
    }

    public static boolean isValid(String grade) {
        return grade == null || of(grade).isPresent() || "P".equals(grade) || "NP".equals(grade);
    }

    /** 평균 평점을 가장 가까운 글자로 (근거 문장용) */
    public static String letterOf(double point) {
        if (point >= 4.25) return "A+";
        if (point >= 3.75) return "A0";
        if (point >= 3.25) return "B+";
        if (point >= 2.75) return "B0";
        if (point >= 2.25) return "C+";
        if (point >= 1.75) return "C0";
        if (point >= 1.25) return "D+";
        if (point >= 0.5) return "D0";
        return "F";
    }
}
