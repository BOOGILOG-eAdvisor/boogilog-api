package com.boogilog.api.member.privacy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 공개 설정 (ERD user_privacy_settings). 성적·비밀번호는 여기 설정과 상관없이 항상 비공개.
 */
@Entity
@Table(name = "user_privacy_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PrivacySetting {

    @Id
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility = Visibility.PRIVATE;

    @Column(nullable = false)
    private boolean showStudentNumber;

    @Column(nullable = false)
    private boolean showCourseCompletions;

    @Column(nullable = false)
    private boolean showProgramPoints;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** 아직 저장한 적 없는 사람의 기본값: 전부 비공개 */
    public static PrivacySetting defaultsFor(Long userId) {
        PrivacySetting s = new PrivacySetting();
        s.userId = userId;
        s.updatedAt = LocalDateTime.now();
        return s;
    }

    public void update(Visibility visibility, boolean showStudentNumber,
                       boolean showCourseCompletions, boolean showProgramPoints) {
        this.visibility = visibility;
        this.showStudentNumber = showStudentNumber;
        this.showCourseCompletions = showCourseCompletions;
        this.showProgramPoints = showProgramPoints;
        this.updatedAt = LocalDateTime.now();
    }
}
