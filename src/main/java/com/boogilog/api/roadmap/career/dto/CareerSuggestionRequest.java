package com.boogilog.api.roadmap.career.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * POST /careers/suggestions 요청 (API 명세 v0.2).
 * keywords 와 topJobs 중 하나는 있어야 한다. topJobs(적성검사 추천 직업)는 선택.
 * unitIds 를 비우면 내 1·2트랙, 트랙이 없으면 모든 트랙에서 찾는다.
 */
public record CareerSuggestionRequest(
        @Size(max = 10) List<@Size(max = 30) String> keywords,
        @Size(max = 5) List<@Size(max = 16) String> unitIds,
        @Size(max = 5) List<@Size(max = 100) String> topJobs) {
}
