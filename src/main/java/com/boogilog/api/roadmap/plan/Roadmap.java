package com.boogilog.api.roadmap.plan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 학생 한 명의 로드맵 (ERD roadmaps). 한 학생이 여러 개 가질 수 있고, 대표(is_primary)는 최대 1개. */
@Entity
@Table(name = "roadmaps", indexes = @Index(columnList = "user_id, is_primary"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Roadmap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, length = 120)
    private String title;
    @Column(nullable = false)
    private boolean isPrimary;
    @Column(columnDefinition = "TEXT")
    private String postgradPlan;
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Roadmap(Long userId, String title, boolean isPrimary, String postgradPlan, LocalDateTime now) {
        this.userId = userId;
        this.title = title;
        this.isPrimary = isPrimary;
        this.postgradPlan = postgradPlan;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void rename(String title, LocalDateTime now) {
        this.title = title;
        this.updatedAt = now;
    }

    public void changePostgradPlan(String plan, LocalDateTime now) {
        this.postgradPlan = plan;
        this.updatedAt = now;
    }

    public void markPrimary(boolean primary, LocalDateTime now) {
        this.isPrimary = primary;
        this.updatedAt = now;
    }

    public void touch(LocalDateTime now) {
        this.updatedAt = now;
    }

    public boolean isOwnedBy(Long userId) {
        return this.userId.equals(userId);
    }
}
