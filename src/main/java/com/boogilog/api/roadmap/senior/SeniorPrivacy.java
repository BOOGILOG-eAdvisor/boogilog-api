package com.boogilog.api.roadmap.senior;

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
import org.hibernate.annotations.Immutable;

/** 선배의 공개 설정을 읽기만 한다 (ERD user_privacy_settings). 저장 API(/me/privacy)는 윤경 담당 */
@Entity
@Immutable
@Table(name = "user_privacy_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeniorPrivacy {

    /** 비공개 / 미니홈피만 공개 / 로드맵 Fork 까지 허용 */
    public enum Scope { PRIVATE, HOMEPAGE, FORK }

    @Id
    private Long userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Scope visibility;
    @Column(nullable = false)
    private boolean showStudentNumber;
    @Column(nullable = false)
    private boolean showCourseCompletions;
    @Column(nullable = false)
    private boolean showProgramPoints;
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
