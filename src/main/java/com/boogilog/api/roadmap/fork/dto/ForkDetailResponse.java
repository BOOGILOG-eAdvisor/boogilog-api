package com.boogilog.api.roadmap.fork.dto;

import com.boogilog.api.roadmap.fork.ForkPlanner.Change;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import com.boogilog.api.roadmap.senior.dto.SeniorRoadmapResponse;
import java.time.LocalDateTime;
import java.util.List;

/** GET /forks/{id} : source = Fork 할 때의 선배 로드맵, mine = 지금 내 로드맵, changes = Fork 할 때 바뀐 점 */
public record ForkDetailResponse(Long forkId, LocalDateTime createdAt, SeniorRoadmapResponse source,
                                 RoadmapResponse mine, List<Change> changes) {
}
