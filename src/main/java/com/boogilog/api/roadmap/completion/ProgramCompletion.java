package com.boogilog.api.roadmap.completion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 비교과 이수 한 줄 (ERD program_completions). 학업 현황의 비교과 포인트 계산에 쓴다. */
@Entity
@Table(name = "program_completions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProgramCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    private String programId;
    @Column(nullable = false)
    private String programNameSnapshot;
    @Column(nullable = false)
    private Integer academicYear;
    @Column(nullable = false)
    private Integer semester;
    @Column(nullable = false, precision = 9, scale = 2)
    private BigDecimal earnedPoints;
    private LocalDate completionDate;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Builder
    private ProgramCompletion(Long userId, String programId, String programNameSnapshot, Integer academicYear,
                              Integer semester, BigDecimal earnedPoints, LocalDate completionDate,
                              LocalDateTime createdAt) {
        this.userId = userId;
        this.programId = programId;
        this.programNameSnapshot = programNameSnapshot;
        this.academicYear = academicYear;
        this.semester = semester;
        this.earnedPoints = earnedPoints;
        this.completionDate = completionDate;
        this.createdAt = createdAt;
    }
}
