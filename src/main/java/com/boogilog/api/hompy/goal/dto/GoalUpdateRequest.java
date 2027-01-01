package com.boogilog.api.hompy.goal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 목표 고치기. 바꿀 값만. clearDueDate=true면 마감일을 지움 */
public record GoalUpdateRequest(
        @Size(min = 1, max = 100) String title,
        LocalDate dueDate,
        Boolean clearDueDate,
        @Min(0) @Max(100) Integer progress
) {
}
