package com.boogilog.api.member.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 학사일정 (data 07 academic_calendar). 읽기 전용. kind: GRADE / REGISTER / TRACK / PROGRAM */
@Entity
@Table(name = "academic_calendar")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AcademicCalendar {

    @Id
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private LocalDate startsOn;

    private LocalDate endsOn;

    @Column(nullable = false, length = 20)
    private String kind;

    @Column(length = 500)
    private String link;

    @Column(length = 200)
    private String note;
}
