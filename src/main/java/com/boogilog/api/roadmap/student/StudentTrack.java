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
 * 학생이 고른 1·2트랙 (ERD student_tracks). 선택 API(/me/tracks)는 윤경 담당이라 여기서는 읽기만 함.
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

    @Getter
    @NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.EqualsAndHashCode
    public static class Key implements Serializable {
        private Long userId;
        private Integer trackSlot;
    }
}
