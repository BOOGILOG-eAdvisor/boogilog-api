package com.boogilog.api.roadmap.plan;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    List<Roadmap> findByUserIdOrderByIdAsc(Long userId);
}
