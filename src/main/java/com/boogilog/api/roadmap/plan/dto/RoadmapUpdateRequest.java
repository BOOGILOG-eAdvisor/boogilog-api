package com.boogilog.api.roadmap.plan.dto;

import jakarta.validation.constraints.Size;

/** PATCH /roadmaps/{id} : 보낸 칸만 바꾼다. isPrimary=true 면 내 다른 로드맵의 대표는 풀린다 */
public record RoadmapUpdateRequest(
        @Size(min = 1, max = 120) String title,
        Boolean isPrimary,
        @Size(max = 2000) String postgradPlan) {
}
