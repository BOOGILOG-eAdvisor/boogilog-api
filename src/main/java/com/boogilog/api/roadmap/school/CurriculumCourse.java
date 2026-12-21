package com.boogilog.api.roadmap.school;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 트랙 교육과정 한 줄 (ERD curriculum_courses).
 * 같은 과목이라도 트랙마다 이수구분이 다를 수 있다. 예: 웹프로그래밍은 웹공학에선 전필, 빅데이터에선 전선.
 */
@Entity
@Table(name = "curriculum_courses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CurriculumCourse {

    @Id
    private Integer sourceRow;
    private String sourceUnitName;
    private String academicUnitId;
    private Integer recommendedYear;
    private Integer recommendedSemester;
    /** 전기 / 전필 / 전선 */
    private String completionCategory;
    private String reportedCourseCode;
    private String catalogCourseCode;
    private String reportedCourseName;
    @Column(precision = 4, scale = 1)
    private BigDecimal credits;
    private String sourceType;
    private String curriculumYearNote;
    private String sourceUrl;
    private String reviewStatus;

    /** 카탈로그에 연결된 코드가 있으면 그것, 없으면 원문 코드 */
    public String getCourseCode() {
        return catalogCourseCode != null ? catalogCourseCode : reportedCourseCode;
    }
}
