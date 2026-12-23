package com.boogilog.api.hompy.minihome;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 미니홈피 방문 기록 (ERD homepage_visits). 밖으로는 집계값(오늘·전체)만 보여 준다.
 * 같은 사람이 하루에 여러 번 와도 1번만 기록한다. 주인 본인 방문은 기록하지 않는다.
 */
@Entity
@Table(name = "homepage_visits")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HomepageVisit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ownerUserId;

    /** 로그인 안 한 방문자는 null */
    private Long visitorUserId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime visitedAt;

    public HomepageVisit(Long ownerUserId, Long visitorUserId) {
        this.ownerUserId = ownerUserId;
        this.visitorUserId = visitorUserId;
    }
}
