package com.boogilog.api.roadmap.fork;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 원본과 달라진 점 하나 (ERD fork_changes). before·after 는 {title, courseCode, year, semester} JSON */
@Entity
@Table(name = "fork_changes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ForkChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long forkId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ForkPlanner.ChangeType changeType;
    @Column(columnDefinition = "TEXT")
    private String beforeData;
    @Column(columnDefinition = "TEXT")
    private String afterData;
    @Column(columnDefinition = "TEXT")
    private String reason;

    public ForkChange(Long forkId, ForkPlanner.ChangeType changeType, String beforeData, String afterData,
                      String reason) {
        this.forkId = forkId;
        this.changeType = changeType;
        this.beforeData = beforeData;
        this.afterData = afterData;
        this.reason = reason;
    }
}
