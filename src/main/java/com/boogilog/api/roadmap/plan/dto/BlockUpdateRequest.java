package com.boogilog.api.roadmap.plan.dto;

import com.boogilog.api.roadmap.plan.BlockStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * PATCH /roadmap-blocks/{id} : 보낸 칸만 바꾼다.
 * 옮기기 = year·semester(·sortOrder). sortOrder 는 그 학기 안에서 1부터의 자리, 비우면 맨 뒤.
 */
public record BlockUpdateRequest(
        @Min(1) @Max(4) Integer year,
        @Min(1) @Max(2) Integer semester,
        @Min(1) Integer sortOrder,
        BlockStatus status,
        @Size(max = 2000) String note) {
}
