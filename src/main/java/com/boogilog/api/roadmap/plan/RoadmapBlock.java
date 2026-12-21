package com.boogilog.api.roadmap.plan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 로드맵 안의 블록 하나 (ERD roadmap_blocks). targetYear 는 학년(1~4), targetSemester 는 1·2.
 * ERD 의 (roadmap_id, target_year, target_semester, sort_order) 유일 조건은 블록을 옮길 때
 * 순서를 다시 매기는 중간에 잠깐 겹칠 수 있어서 DB 제약 대신 서비스에서 지킨다.
 */
@Entity
@Table(name = "roadmap_blocks", indexes = @Index(columnList = "roadmap_id, target_year, target_semester, sort_order"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoadmapBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long roadmapId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private BlockType blockType;
    private String courseCode;
    private String programId;
    private Long courseCompletionId;
    private Long programCompletionId;
    @Column(nullable = false)
    private Integer targetYear;
    @Column(nullable = false)
    private Integer targetSemester;
    @Column(nullable = false)
    private Integer sortOrder;
    @Column(nullable = false)
    private String title;
    @Column(precision = 4, scale = 1)
    private BigDecimal plannedCredits;
    @Column(precision = 9, scale = 2)
    private BigDecimal plannedPoints;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BlockStatus status;
    @Column(columnDefinition = "TEXT")
    private String note;
    @Column(columnDefinition = "TEXT")
    private String recommendationReason;

    @Builder
    private RoadmapBlock(Long roadmapId, BlockType blockType, String courseCode, String programId,
                         Long courseCompletionId, Long programCompletionId, Integer targetYear,
                         Integer targetSemester, Integer sortOrder, String title, BigDecimal plannedCredits,
                         BigDecimal plannedPoints, BlockStatus status, String note, String recommendationReason) {
        this.roadmapId = roadmapId;
        this.blockType = blockType;
        this.courseCode = courseCode;
        this.programId = programId;
        this.courseCompletionId = courseCompletionId;
        this.programCompletionId = programCompletionId;
        this.targetYear = targetYear;
        this.targetSemester = targetSemester;
        this.sortOrder = sortOrder;
        this.title = title;
        this.plannedCredits = plannedCredits;
        this.plannedPoints = plannedPoints;
        this.status = status == null ? BlockStatus.PLANNED : status;
        this.note = note;
        this.recommendationReason = recommendationReason;
    }

    public void moveTo(int year, int semester, int sortOrder) {
        this.targetYear = year;
        this.targetSemester = semester;
        this.sortOrder = sortOrder;
    }

    public void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public void changeStatus(BlockStatus status) {
        this.status = status;
    }

    public void changeNote(String note) {
        this.note = note;
    }

    public double credits() {
        return plannedCredits == null ? 0 : plannedCredits.doubleValue();
    }
}
