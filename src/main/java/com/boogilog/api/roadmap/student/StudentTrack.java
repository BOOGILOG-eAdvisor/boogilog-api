package com.boogilog.api.roadmap.student;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생이 고른 1·2트랙 (ERD student_tracks).
 * 선택 API(/me/tracks)는 윤경 담당: 생성자와 changeUnit()만 추가했고 필드는 그대로.
 */
@Entity
@Table(name = "student_tracks")
@IdClass(StudentTrack.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudentTrack {

    @Id
    private Long userId;
    @Id
    private Integer trackSlot;
    private String academicUnitId;

    /** 트랙을 새로 고를 때 (윤경 /me/tracks). trackSlot: 1 = 1트랙, 2 = 2트랙 */
    public StudentTrack(Long userId, Integer trackSlot, String academicUnitId) {
        this.userId = userId;
        this.trackSlot = trackSlot;
        this.academicUnitId = academicUnitId;
    }

    /** 이미 고른 칸의 트랙을 바꿀 때 (윤경 /me/tracks) */
    public void changeUnit(String academicUnitId) {
        this.academicUnitId = academicUnitId;
    }

    @Getter
    @NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.EqualsAndHashCode
    public static class Key implements Serializable {
        private Long userId;
        private Integer trackSlot;
    }
}
