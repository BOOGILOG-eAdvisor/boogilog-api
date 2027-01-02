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
 * myRole·resultUrl·learned는 선택 입력 칸 (포트폴리오로 이어짐). aiSummary·aiStatus는 AI 요약 단계에서 쓴다.
 */
@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** 수상·합격 체크. 사용자가 체크한 값만 쓴다 (AI가 추측해서 넣지 않음) */
    @Column(nullable = false)
    private boolean achieved;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PostVisibility visibility = PostVisibility.PUBLIC;

    /** 선택: 내 역할 */
    @Column(length = 100)
    private String myRole;

    /** 선택: 결과물 링크 (사진·깃허브·배포 주소 등) */
    @Column(length = 500)
    private String resultUrl;

    /** 선택: 배운 점 */
    @Column(columnDefinition = "TEXT")
    private String learned;

    /** '직접 정렬' 순서 (1부터). 정하지 않은 글은 null → 최신순으로 뒤에 */
    private Integer displayOrder;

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

    public Post(Long userId, Category category, String title, String content, boolean achieved,
                PostVisibility visibility, String myRole, String resultUrl, String learned) {
        this.userId = userId;
        this.category = category;
        this.title = title;
        this.content = content;
        this.achieved = achieved;
        this.visibility = (visibility == null) ? PostVisibility.PUBLIC : visibility;
        this.myRole = myRole;
        this.resultUrl = resultUrl;
        this.learned = learned;
    }

    public boolean isWrittenBy(Long userId) {
        return this.userId.equals(userId);
    }

    /** 이 사람이 볼 수 있는 글인지. 비공개 글은 글쓴이만 */
    public boolean isVisibleTo(Long viewerId) {
        return visibility == PostVisibility.PUBLIC || isWrittenBy(viewerId);
    }

    /**
     * null로 들어온 값은 바꾸지 않는다 (PATCH).
     * 선택 칸(myRole, resultUrl, learned)은 빈 문자열("")을 보내면 지운다.
     * 카테고리·수상 여부는 이미 받은 오브젝트와 묶여 있어서 바꾸지 않는다.
     */
    public void update(String title, String content, PostVisibility visibility,
                       String myRole, String resultUrl, String learned) {
        if (title != null) {
            this.title = title;
        }
        if (content != null) {
            this.content = content;
        }
        if (visibility != null) {
            this.visibility = visibility;
        }
        if (myRole != null) {
            this.myRole = blankToNull(myRole);
        }
        if (resultUrl != null) {
            this.resultUrl = blankToNull(resultUrl);
        }
        if (learned != null) {
            this.learned = blankToNull(learned);
        }
    }

    /** AI 요약 저장 (null 이면 요약 안 함으로 둠) */
    public void applyAiSummary(String summary) {
        if (summary != null && !summary.isBlank()) {
            this.aiSummary = summary;
            this.aiStatus = AiStatus.DONE;
        }
    }

    public void changeDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    private static String blankToNull(String value) {
        return value.isBlank() ? null : value;
    }

    public enum AiStatus {
        NONE,       // 아직 요약 안 함
        PENDING,    // 요약 중
        DONE,       // AI 요약 완료
        CONFIRMED   // 본인이 확인함
    }
}
