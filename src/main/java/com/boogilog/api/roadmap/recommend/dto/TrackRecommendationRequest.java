package com.boogilog.api.roadmap.recommend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * POST /recommendations/tracks 요청 (API 명세 v0.1 형식).
 * grades 는 명세에 없는 선택 칸: 아직 이수 내역을 저장하지 않은 신입생이 온보딩에서 성적을 바로 넣을 때 쓴다.
 * 비우면 저장된 내 이수 내역(/me/course-completions)으로 계산한다.
 */
public record TrackRecommendationRequest(
        @Size(max = 16) String admissionUnitId,
        @Size(max = 100) String careerCategory,
        @Size(max = 10) List<@Size(max = 30) String> interests,
        @Valid Assessment assessment,
        @Size(max = 80) List<@Valid GradeInput> grades) {

    public record Assessment(@Size(max = 100) String source, @Size(max = 5) List<@Size(max = 100) String> topJobs) {
    }

    public record GradeInput(@Size(max = 16) String courseCode, @Size(max = 10) String grade) {
    }
}
