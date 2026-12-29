package com.boogilog.api.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 화면 사용 기록.
 * - eventType: TRACK_COMBO_VIEW(트랙 조합 둘러봄), TRACK_RECOMMENDATION_VIEW, ROADMAP_VIEW, MINIHOME_VISIT
 * - entityId: TRACK_COMBO_VIEW 는 "1트랙+2트랙", ID나 이름 (예: T038+T036, 웹공학+빅데이터)
 */
public record ActivityRequest(
        @NotBlank @Size(max = 60) String eventType,
        @Size(max = 50) String entityType,
        @Size(max = 64) String entityId) {
}
