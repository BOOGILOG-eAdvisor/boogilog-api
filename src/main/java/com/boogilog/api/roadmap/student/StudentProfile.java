package com.boogilog.api.roadmap.student;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학적 정보 (ERD student_profiles). 로드맵 엔진은 입학연도·입학 학과만 읽는다.
 * 수정 API(/me/profile)는 윤경 담당이라 여기서는 읽기만 함.
 */
@Entity
@Table(name = "student_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudentProfile {

    @Id
    private Long userId;
    private String studentNumber;
    private Integer admissionYear;
    private Integer currentGrade;
    private String admissionUnitId;
    private String admissionType;
    private String desiredCareer;
    private String interests;
    private String bio;
    private String avatarKey;
    private LocalDateTime updatedAt;
}
