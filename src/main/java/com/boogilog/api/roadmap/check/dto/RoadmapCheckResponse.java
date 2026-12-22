package com.boogilog.api.roadmap.check.dto;

import com.boogilog.api.roadmap.check.RoadmapChecker.Item;
import java.util.List;

/** GET /roadmaps/{id}/check : 오류 → 경고 → 안내 순, 같은 등급은 학기 순 */
public record RoadmapCheckResponse(Long roadmapId, int errorCount, int warningCount, int infoCount,
                                   List<Item> items) {
}
