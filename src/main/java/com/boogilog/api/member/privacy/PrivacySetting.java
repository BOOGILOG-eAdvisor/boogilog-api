package com.boogilog.api.member.privacy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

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

    /** v2: 다른 학생에게 보이는 이름 */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'REAL'")
    @Column(nullable = false, length = 10)
    private DisplayNameMode displayNameMode = DisplayNameMode.REAL;

    /** v2: 항목별 공개 범위 JSON. 읽을 때는 fieldScopes() */
    @Column(columnDefinition = "json")
    private String fieldVisibility;

    /** v2: 같은 학번·트랙이 5명 미만이면 학번을 "20학번대"로 */
    @ColumnDefault("true")
    @Column(nullable = false)
    private boolean smallGroupGuard = true;

    /** 아직 저장한 적 없는 사람의 기본값: 전부 비공개 */
    public static PrivacySetting defaultsFor(Long userId) {
        PrivacySetting s = new PrivacySetting();
        s.userId = userId;
        s.updatedAt = LocalDateTime.now();
        return s;
    }

    public Map<String, FieldScope> fieldScopes() {
        return PrivacyFields.read(fieldVisibility, this);
    }

    /** v2 칸 저장. null이면 그대로 둔다. 항목은 보낸 키만 바뀐다 */
    public void updateV2(DisplayNameMode displayNameMode, Map<String, FieldScope> scopes, Boolean smallGroupGuard) {
        if (displayNameMode != null) {
            this.displayNameMode = displayNameMode;
        }
        if (scopes != null && !scopes.isEmpty()) {
            Map<String, FieldScope> merged = fieldScopes();
            scopes.forEach((key, scope) -> {
                if (merged.containsKey(key) && scope != null) {
                    merged.put(key, scope);
                }
            });
            this.fieldVisibility = PrivacyFields.write(merged);
        }
        if (smallGroupGuard != null) {
            this.smallGroupGuard = smallGroupGuard;
        }
        this.updatedAt = LocalDateTime.now();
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
