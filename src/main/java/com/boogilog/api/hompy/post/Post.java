package com.boogilog.api.hompy.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 블로그 게시글.
 * aiSummary, aiStatus는 3주차 AI 요약 단계에서 쓴다. 지금은 컬럼만 만들어 둔다.
 */
@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 글쓴이. 로그인 기능이 붙기 전까지는 요청 헤더(X-User-Id)로 받는다. */
    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String aiSummary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiStatus aiStatus = AiStatus.NONE;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Post(Long userId, Category category, String title, String content) {
        this.userId = userId;
        this.category = category;
        this.title = title;
        this.content = content;
    }

    public boolean isWrittenBy(Long userId) {
        return this.userId.equals(userId);
    }

    public enum AiStatus {
        NONE,       // 아직 요약 안 함
        PENDING,    // 요약 중
        DONE,       // AI 요약 완료
        CONFIRMED   // 본인이 확인함
    }
}
