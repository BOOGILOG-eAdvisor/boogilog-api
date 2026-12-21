package com.boogilog.api.roadmap.completion.dto;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 이수 과목 추가 요청.
 * 과목코드가 교육과정에 있으면 courseName·category·credits 는 비워도 자동으로 채운다.
 */
public record CourseCompletionRequest(
        @NotBlank @Size(max = 16) String courseCode,
        @Size(max = 255) String courseName,
        @NotNull @Min(2000) @Max(2100) Integer academicYear,
        @NotNull @Min(1) @Max(2) Integer semester,
        @Size(max = 32) String category,
        BigDecimal credits,
        @Size(max = 10) String grade,
        CompletionStatus status) {
}
