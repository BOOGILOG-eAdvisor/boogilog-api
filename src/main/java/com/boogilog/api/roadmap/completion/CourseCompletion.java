package com.boogilog.api.roadmap.completion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생이 들은 과목 한 줄 (ERD course_completions).
 * grade_value(성적)는 본인 화면(/me/...)에서만 보여주고, 남에게는 절대 공개하지 않는다.
 */
@Entity
@Table(name = "course_completions", uniqueConstraints = @UniqueConstraint(
        columnNames = {"user_id", "reported_course_code", "academic_year", "semester", "attempt_no"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    /** 카탈로그에 있는 과목이면 코드, 없으면 null */
    private String courseCode;
    private String reportedCourseCode;
    @Column(nullable = false)
    private String courseNameSnapshot;
    /** 실제 연도 (2026) */
    @Column(nullable = false)
    private Integer academicYear;
    @Column(nullable = false)
    private Integer semester;
    /** 교양 / 전기 / 전필 / 전선 (학생이 들을 때 기준) */
    private String completionCategory;
    @Column(precision = 4, scale = 1)
    private BigDecimal earnedCredits;
    private String gradeValue;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CompletionStatus completionStatus;
    @Column(nullable = false)
    private Integer attemptNo;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Builder
    private CourseCompletion(Long userId, String courseCode, String reportedCourseCode, String courseNameSnapshot,
                             Integer academicYear, Integer semester, String completionCategory,
                             BigDecimal earnedCredits, String gradeValue, CompletionStatus completionStatus,
                             Integer attemptNo, LocalDateTime createdAt) {
        this.userId = userId;
        this.courseCode = courseCode;
        this.reportedCourseCode = reportedCourseCode;
        this.courseNameSnapshot = courseNameSnapshot;
        this.academicYear = academicYear;
        this.semester = semester;
        this.completionCategory = completionCategory;
        this.earnedCredits = earnedCredits;
        this.gradeValue = gradeValue;
        this.completionStatus = completionStatus;
        this.attemptNo = attemptNo == null ? 1 : attemptNo;
        this.createdAt = createdAt;
    }

    /** 교육과정·카탈로그와 맞춰 볼 때 쓰는 코드 */
    public String getMatchCode() {
        return courseCode != null ? courseCode : reportedCourseCode;
    }

    public double credits() {
        return earnedCredits == null ? 0 : earnedCredits.doubleValue();
    }

    public boolean isGeneral() {
        return completionCategory != null && completionCategory.startsWith("교");
    }
}
