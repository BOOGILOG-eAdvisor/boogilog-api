package com.boogilog.api.member.calendar;

import com.boogilog.api.member.calendar.dto.CalendarResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학사일정", description = "학사일정 캘린더 (로그인 없이 볼 수 있음)")
@RestController
@RequiredArgsConstructor
public class AcademicCalendarController {

    private final AcademicCalendarRepository repository;

    @Operation(summary = "학사일정", description = "from~to 사이에 시작하는 일정 (기본: 오늘부터 90일). 날짜는 2027-01-05 형식")
    @GetMapping("/academic-calendar")
    public List<CalendarResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate start = from == null ? today : from;
        LocalDate end = to == null ? start.plusDays(90) : to;
        return repository.findByStartsOnBetweenOrderByStartsOnAsc(start, end).stream()
                .map(c -> CalendarResponse.from(c, today))
                .toList();
    }
}
