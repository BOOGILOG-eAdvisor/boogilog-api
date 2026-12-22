package com.boogilog.api.roadmap.senior.dto;

import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import java.util.List;

/**
 * GET /users/{userId}/roadmap : 선배 대표 로드맵. semesters 모양은 GET /roadmaps/{id} 와 같다.
 * 개인 메모(note)와 졸업요건 부족 내용은 뺀다. 이수 내역·비교과 포인트를 비공개로 한 선배면 status·points 가 null.
 */
public record SeniorRoadmapResponse(Long roadmapId, Long userId, String displayName, String title,
                                    String postgradPlan, List<RoadmapResponse.Semester> semesters) {
}
