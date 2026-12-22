package com.boogilog.api.roadmap.fork.dto;

import com.boogilog.api.roadmap.fork.ForkPlanner.Change;
import java.util.List;

/** POST /roadmaps/{id}/fork 응답. roadmapId = 새로 생긴 내 로드맵 */
public record ForkResponse(Long forkId, Long roadmapId, Long sourceRoadmapId, List<Change> changes,
                           List<String> warnings) {
}
