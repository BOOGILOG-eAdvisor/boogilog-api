package com.boogilog.api.roadmap.recommend.dto;

import com.boogilog.api.roadmap.recommend.RecommendScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * POST /recommendations/tracks 요청 (API 명세 v0.1 형식).
 * grades 는 명세에 없는 선택 칸: 아직 이수 내역을 저장하지 않은 신입생이 온보딩에서 성적을 바로 넣을 때 쓴다.
 * 비우면 저장된 내 이수 내역(/me/course-completions)으로 계산한다.
 * scope: DEPARTMENT(우리 학부) / SCHOOL(학교 전체, 비우면 이것)
 * assessment.hollandCode: 고용24 직업선호도검사 흥미유형 1~2글자. 예: "IR"
 */
public record TrackRecommendationRequest(
        @Size(max = 16) String admissionUnitId,
        @Size(max = 100) String careerCategory,
        @Size(max = 10) List<@Size(max = 30) String> interests,
        @Valid Assessment assessment,
        @Size(max = 80) List<@Valid GradeInput> grades,
        RecommendScope scope) {

    public record Assessment(@Size(max = 100) String source, @Size(max = 5) List<@Size(max = 100) String> topJobs,
                             @Pattern(regexp = "[RIASECriasec]{0,2}", message = "흥미유형은 R·I·A·S·E·C 중 2개까지 골라 주세요")
                             String hollandCode) {
    }

    public record GradeInput(@Size(max = 16) String courseCode, @Size(max = 10) String grade) {
    }
}
