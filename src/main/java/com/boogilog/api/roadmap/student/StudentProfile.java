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
 * 수정 API(/me/profile)는 윤경 담당: 생성자와 update()만 추가했고 필드는 그대로.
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

    /** 프로필을 처음 저장할 때 (윤경 /me/profile) */
    public StudentProfile(Long userId) {
        this.userId = userId;
    }

    /** 프로필 전체 수정 (윤경 /me/profile) */
    public void update(String studentNumber, Integer admissionYear, Integer currentGrade,
                       String admissionUnitId, String admissionType, String desiredCareer,
                       String interests, String bio, String avatarKey) {
        this.studentNumber = studentNumber;
        this.admissionYear = admissionYear;
        this.currentGrade = currentGrade;
        this.admissionUnitId = admissionUnitId;
        this.admissionType = admissionType;
        this.desiredCareer = desiredCareer;
        this.interests = interests;
        this.bio = bio;
        this.avatarKey = avatarKey;
        this.updatedAt = LocalDateTime.now();
    }
}
