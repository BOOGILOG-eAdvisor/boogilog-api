package com.boogilog.api.roadmap.fork;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapForkRepository extends JpaRepository<RoadmapFork, Long> {

    Optional<RoadmapFork> findByTargetRoadmapId(Long targetRoadmapId);
}
