package com.boogilog.api.roadmap.plan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * POST /me/roadmaps
 * mode: EMPTY = 들은 과목만 놓인 빈 로드맵 / RECOMMENDED(기본값) = 남은 학기까지 자동으로 채운 초기 로드맵
 * creditsPerSemester: 한 학기에 듣고 싶은 학점 (드롭다운, 예: 12·15·18·21). 비우면 학교 한도(18)까지.
 *   18 을 넘게 골라도 직전 학기 성적우수(평점 4.0 이상, 15학점 이상 취득, F 없음)인 첫 학기만 21 까지 들어가고 나머지는 18.
 * track1Id·track2Id 를 비우면 내가 고른 1·2트랙(student_tracks)을 쓴다. 트랙 추천 결과로 바로 만들어 볼 때 넣으면 됨.
 */
public record RoadmapCreateRequest(
        @NotBlank @Size(max = 120) String title,
        Mode mode,
        @Size(max = 16) String track1Id,
        @Size(max = 16) String track2Id,
        @Size(max = 2000) String postgradPlan,
        @jakarta.validation.constraints.Min(3) @jakarta.validation.constraints.Max(24) Integer creditsPerSemester) {

    public enum Mode { EMPTY, RECOMMENDED }
}
