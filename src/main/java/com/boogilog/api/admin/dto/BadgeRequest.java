package com.boogilog.api.admin.dto;

import com.boogilog.api.admin.RoadmapBadge;
import jakarta.validation.constraints.NotNull;

/** badge: NONE(표시 없음) / ALUMNI(우수 졸업생) / PROFESSOR(교수 추천) */
public record BadgeRequest(@NotNull RoadmapBadge badge) {
}
