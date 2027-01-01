package com.boogilog.api.member.calendar;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicCalendarRepository extends JpaRepository<AcademicCalendar, Long> {

    List<AcademicCalendar> findByStartsOnBetweenOrderByStartsOnAsc(LocalDate from, LocalDate to);
}
