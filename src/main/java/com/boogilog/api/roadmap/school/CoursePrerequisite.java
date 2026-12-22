package com.boogilog.api.roadmap.school;

import jakarta.persistence.Column;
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

/**
 * 선수과목 (ERD course_prerequisites): courseCode 를 들으려면 prerequisiteCode 를 먼저 들어야 함.
 * verification_status 가 VERIFIED 인 것만 검사에 쓴다.
 */
@Entity
@Table(name = "course_prerequisites")
@IdClass(CoursePrerequisite.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CoursePrerequisite {

    @Id
    private String courseCode;
    @Id
    private String prerequisiteCode;
    @Column(nullable = false, length = 20)
    private String verificationStatus;
    private String sourceReference;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private String courseCode;
        private String prerequisiteCode;
    }
}
