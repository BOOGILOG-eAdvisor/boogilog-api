package com.boogilog.api.roadmap.fork.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * POST /roadmaps/{id}/fork
 * title: 비우면 "(선배 이름) 로드맵 Fork"
 * fromYear: 선배 로드맵의 몇 학년부터 가져올지. 비우면 내가 앞으로 채울 학년부터
 * creditsPerSemester: 한 학기에 듣고 싶은 학점. 비우면 학교 한도(18)까지
 */
public record ForkRequest(
        @Size(max = 120) String title,
        @Min(1) @Max(4) Integer fromYear,
        @Min(3) @Max(24) Integer creditsPerSemester) {
}
