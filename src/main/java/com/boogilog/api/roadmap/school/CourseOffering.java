package com.boogilog.api.roadmap.school;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 실제 개설 기록 (ERD course_offerings). "그 해 그 학기에 열렸다"일 뿐, 앞으로도 열린다는 보장은 아님 */
@Entity
@Table(name = "course_offerings")
@IdClass(CourseOffering.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseOffering {

    @Id
    private String courseCode;
    @Id
    private Integer academicYear;
    @Id
    private Integer semester;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private String courseCode;
        private Integer academicYear;
        private Integer semester;
    }
}
