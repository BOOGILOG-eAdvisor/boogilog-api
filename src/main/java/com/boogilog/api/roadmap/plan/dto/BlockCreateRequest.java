package com.boogilog.api.roadmap.plan.dto;

import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * POST /roadmaps/{id}/blocks : 그 학기 맨 뒤에 블록을 붙인다.
 * COURSE 는 courseCode 필수(과목명·학점 자동), 나머지는 title 필수.
 */
public record BlockCreateRequest(
        @NotNull BlockType blockType,
        @NotNull @Min(1) @Max(4) Integer year,
        @NotNull @Min(1) @Max(2) Integer semester,
        @Size(max = 16) String courseCode,
        @Size(max = 16) String programId,
        @Size(max = 255) String title,
        BigDecimal credits,
        BigDecimal points,
        BlockStatus status,
        @Size(max = 2000) String note) {
}
