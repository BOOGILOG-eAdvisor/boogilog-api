package com.boogilog.api.hompy.goal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 목표 만들기. dueDate(2027-03-08)와 progress(0~100)는 선택 */
public record GoalRequest(
        @NotBlank @Size(max = 100) String title,
        LocalDate dueDate,
        @Min(0) @Max(100) Integer progress
) {
}
