package com.boogilog.api.admin;

import java.time.LocalDate;

/** 통계 기간. 학기 시작은 3월 1일·9월 1일 (1·2월은 2학기에 포함) */
public enum AdminRange {
    MONTH, SEMESTER, ALL;

    /** 기간 시작일. ALL 은 null */
    public LocalDate since(LocalDate today) {
        return switch (this) {
            case MONTH -> today.withDayOfMonth(1);
            case SEMESTER -> semesterStart(today);
            case ALL -> null;
        };
    }

    /** 바로 앞 기간 시작일 (비교용). ALL 은 null */
    public LocalDate previousSince(LocalDate today) {
        return switch (this) {
            case MONTH -> today.withDayOfMonth(1).minusMonths(1);
            case SEMESTER -> semesterStart(today).minusMonths(6);
            case ALL -> null;
        };
    }

    static LocalDate semesterStart(LocalDate d) {
        int m = d.getMonthValue();
        if (m >= 9) {
            return LocalDate.of(d.getYear(), 9, 1);
        }
        if (m >= 3) {
            return LocalDate.of(d.getYear(), 3, 1);
        }
        return LocalDate.of(d.getYear() - 1, 9, 1);
    }
}
