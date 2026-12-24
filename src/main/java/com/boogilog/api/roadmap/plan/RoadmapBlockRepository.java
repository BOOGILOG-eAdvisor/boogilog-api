package com.boogilog.api.roadmap.plan;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RoadmapBlockRepository extends JpaRepository<RoadmapBlock, Long> {

    List<RoadmapBlock> findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(Long roadmapId);

    List<RoadmapBlock> findByRoadmapIdAndTargetYearAndTargetSemesterOrderBySortOrderAsc(Long roadmapId, int year,
                                                                                       int semester);

    void deleteByRoadmapId(Long roadmapId);

    /** 비교과 기록을 지우기 전에 로드맵 블록과의 연결만 끊는다 (블록은 그대로 남음) */
    @Modifying(flushAutomatically = true)
    @Query("update RoadmapBlock b set b.programCompletionId = null where b.programCompletionId = :completionId")
    void unlinkProgramCompletion(Long completionId);
}
