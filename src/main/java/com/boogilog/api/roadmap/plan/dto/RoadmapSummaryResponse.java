package com.boogilog.api.roadmap.plan.dto;

import java.time.LocalDateTime;

/** GET /me/roadmaps 목록 한 줄 */
public record RoadmapSummaryResponse(Long id, String title, boolean isPrimary, String postgradPlan,
                                     double plannedCredits, int blockCount, LocalDateTime updatedAt) {
}
