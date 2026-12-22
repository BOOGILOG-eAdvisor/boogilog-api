package com.boogilog.api.roadmap.plan;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapBlockRepository extends JpaRepository<RoadmapBlock, Long> {

    List<RoadmapBlock> findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(Long roadmapId);

    List<RoadmapBlock> findByRoadmapIdAndTargetYearAndTargetSemesterOrderBySortOrderAsc(Long roadmapId, int year,
                                                                                       int semester);

    void deleteByRoadmapId(Long roadmapId);
}
