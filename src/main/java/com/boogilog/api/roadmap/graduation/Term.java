package com.boogilog.api.roadmap.graduation;

import java.time.LocalDate;

/** 실제 연도 + 학기 (2026년 2학기 = Term(2026, 2)) */
public record Term(int year, int semester) implements Comparable<Term> {

    /** 3~8월은 1학기, 9~12월은 2학기, 1~2월은 전년도 2학기(겨울방학)로 본다 */
    public static Term of(LocalDate date) {
        int m = date.getMonthValue();
        if (m >= 3 && m <= 8) {
            return new Term(date.getYear(), 1);
        }
        return m >= 9 ? new Term(date.getYear(), 2) : new Term(date.getYear() - 1, 2);
    }

    public Term next() {
        return semester == 1 ? new Term(year, 2) : new Term(year + 1, 1);
    }

    public Term previous() {
        return semester == 2 ? new Term(year, 1) : new Term(year - 1, 2);
    }

    @Override
    public int compareTo(Term o) {
        return year != o.year ? Integer.compare(year, o.year) : Integer.compare(semester, o.semester);
    }
}
