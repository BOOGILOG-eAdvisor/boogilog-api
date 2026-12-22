package com.boogilog.api.roadmap.senior;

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
import org.hibernate.annotations.Immutable;

/** 미니홈피 방문 기록을 세기만 한다 (ERD homepage_visits). 기록은 미니홈피 쪽(윤경)에서 남긴다 */
@Entity
@Immutable
@Table(name = "homepage_visits")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeniorVisit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long ownerUserId;
    private Long visitorUserId;
    @Column(nullable = false)
    private LocalDateTime visitedAt;
}
