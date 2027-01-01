package com.boogilog.api.member.calendar.dto;

import com.boogilog.api.member.calendar.AcademicCalendar;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** dDay: 시작일까지 남은 날 (오늘 0, 지났으면 음수) */
public record CalendarResponse(Long id, String title, LocalDate startsOn, LocalDate endsOn, String kind,
                               String link, String note, long dDay) {

    public static CalendarResponse from(AcademicCalendar c, LocalDate today) {
        return new CalendarResponse(c.getId(), c.getTitle(), c.getStartsOn(), c.getEndsOn(), c.getKind(),
                c.getLink(), c.getNote(), ChronoUnit.DAYS.between(today, c.getStartsOn()));
    }
}
