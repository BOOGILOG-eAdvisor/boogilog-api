package com.boogilog.api.roadmap.fork;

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

/**
 * Fork 한 번의 기록 (ERD roadmap_forks). 선배가 나중에 로드맵을 고치거나 지워도 비교할 수 있게
 * Fork 할 때의 원본(공개용 내용)을 JSON 글자로 같이 남긴다.
 */
@Entity
@Table(name = "roadmap_forks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoadmapFork {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long sourceRoadmapId;
    @Column(nullable = false, unique = true)
    private Long targetRoadmapId;
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String sourceSnapshot;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    public RoadmapFork(Long sourceRoadmapId, Long targetRoadmapId, String sourceSnapshot, LocalDateTime now) {
        this.sourceRoadmapId = sourceRoadmapId;
        this.targetRoadmapId = targetRoadmapId;
        this.sourceSnapshot = sourceSnapshot;
        this.createdAt = now;
    }
}
