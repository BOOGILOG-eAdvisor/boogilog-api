package com.boogilog.api.roadmap.completion.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 비교과 기록 추가 요청.
 * programId 를 넣으면 이름은 자동. 포인트도 하나로 정해진 프로그램이면 비워도 된다("10~50"처럼 범위면 필요).
 * 목록에 없는 활동은 programId 없이 name·points 를 적는다.
 */
public record ProgramCompletionRequest(
        @Size(max = 16) String programId,
        @Size(max = 255) String name,
        @NotNull @Min(2000) @Max(2100) Integer academicYear,
        @NotNull @Min(1) @Max(2) Integer semester,
        @PositiveOrZero @Digits(integer = 7, fraction = 2) BigDecimal points,
        LocalDate completionDate) {
}
